package com.example.myalarm.ocr

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.myalarm.data.AppDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * 사진 여러 장 → OCR → 문제 분리 → 해설 붙이기 → DB 저장을 한 번에 해 주는 클래스.
 * 화면(MainActivity)은 이 클래스의 importFromUris()만 부르면 된다.
 *
 * 이 파일에 나오는 Kotlin 표기
 *  - suspend = 오래 걸리는 작업이라 코루틴(백그라운드 작업) 안에서만 부를 수 있는 함수
 *  - withContext(Dispatchers.IO) = 파일 읽기 같은 일을 전용 백그라운드에서 한다
 *  - ?: = 왼쪽이 null이면 오른쪽 실행
 */
import android.util.Log

class QuestionImporter(private val context: Context) {

    private val TAG = "QuestionImporter"
    private val dao = AppDatabase.getInstance(context).questionDao() // DB에 문제를 넣고 빼는 도구
    private val ocr = QuestionOcr()                                  // 사진에서 글자를 읽는 도구

    // 처리 결과를 담는 상자
    data class Result(
        val saved: Int,
        val failed: List<String>,
        val skipped: List<String> = emptyList(),
        val rawLineCount: Int = 0
    )

    // ===== 사진 여러 장 처리 =====
    suspend fun importFromUris(
        uris: List<Uri>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result {
        var saved = 0
        var totalRawLines = 0
        val failed = mutableListOf<String>()
        val skipped = mutableListOf<String>()

        for ((index, uri) in uris.withIndex()) {
            onProgress(index, uris.size)

            try {
                Log.d(TAG, "importFromUris: Processing URI [${index + 1}/${uris.size}]: $uri")
                val bitmap = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)
                        ?.use { BitmapLoader.decodeUpright(it) }
                        ?: throw IllegalStateException("이미지를 읽을 수 없습니다.")
                }

                Log.d(TAG, "Bitmap decoded: width=${bitmap.width}, height=${bitmap.height}")
                val result = importFromBitmap(bitmap)
                saved += result.saved
                skipped.addAll(result.skipped)
                totalRawLines += result.rawLineCount

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed processing image $index", e)
                failed.add("${index + 1}번째 이미지: ${e.message ?: "알 수 없는 오류"}")
            }

            onProgress(index + 1, uris.size)
        }

        return Result(saved, failed, skipped, totalRawLines)
    }

    // ===== 사진 한 장 처리 =====
    private suspend fun importFromBitmap(bitmap: Bitmap): Result {
        var koreanLines = emptyList<OcrLine>()
        try {
            koreanLines = ocr.recognizeKoreanLines(bitmap)
            Log.d(TAG, "Korean OCR recognized ${koreanLines.size} lines")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Korean OCR failed or empty", e)
        }

        val allLines = ocr.recognizeLines(bitmap)
        Log.d(TAG, "Latin OCR recognized ${allLines.size} lines")

        val lines = removeHangulAreas(allLines, koreanLines)
        Log.d(TAG, "After removeHangulAreas: ${lines.size} lines remaining")

        val parsed = QuestionParser.parse(lines)
        Log.d(TAG, "QuestionParser produced ${parsed.questions.size} questions, ${parsed.skipped.size} skipped")

        var explanations = emptyMap<Int, String>()
        if (parsed.questions.isNotEmpty()) {
            explanations = QuestionParser.parseExplanations(koreanLines)
        }

        val questions = QuestionParser.attachExplanations(parsed.questions, explanations)

        val newQuestions = questions.filter {
            val exists = dao.countByQuestionText(it.questionText) > 0
            if (exists) Log.d(TAG, "Question already exists in DB: ${it.questionText}")
            !exists
        }

        for (question in newQuestions) {
            dao.insert(question)
            Log.d(TAG, "Saved new Question ID=${question.id}: '${question.questionText}'")
        }

        return Result(newQuestions.size, emptyList(), parsed.skipped, allLines.size)
    }

    // 영어 OCR이 한글을 인식한 쓰레기값 삭제
    private fun removeHangulAreas(latin: List<OcrLine>, korean: List<OcrLine>): List<OcrLine> {
        // 한글이 2글자 이상 있는 줄만 "한글 줄"
        // count { 조건 } = 조건을 만족하는 글자 수
        val hangulLines = korean.filter { line -> line.text.count { it in '가'..'힣' } >= 2 }

        // none { 조건 } = 조건을 만족하는 것이 하나도 없으면 true
        // box.contains(x, y) = 점 (x, y)가 사각형 안에 있는가
        return latin.filter { l ->
            hangulLines.none { it.box.contains(l.box.centerX(), l.box.centerY()) }
        }
    }

    // 다 쓰면 OCR 도구를 닫는다 (화면이 닫힐 때 부른다)
    fun close() {
        ocr.close()
    }
}