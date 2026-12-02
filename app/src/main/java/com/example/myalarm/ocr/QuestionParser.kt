package com.example.myalarm.ocr

import android.util.Log
import com.example.myalarm.data.Question

// 문제 번호와 문제를 한 쌍으로 묶은 상자. 번호는 해설을 붙일 때만 쓴다.
data class NumberedQuestion(
    val number: Int,
    val question: Question
)

// 변환 결과를 담는 상자.
data class ParseResult(
    val questions: List<NumberedQuestion>,
    val skipped: List<String>
)

/*
 * 개선된 영어 문제 파서
 *
 * 주요 규칙:
 * 1. 숫자가 인식된 위치(아래 및 오른쪽)의 문장을 문제 텍스트로 사용하며, 상단의 잘린 문장은 완전 무시합니다.
 * 2. 마침기호 (. ?) 가 나타날 때까지 문장을 수집합니다.
 * 3. 인식된 문제는 사진 상단에서 하단 순서(Y 좌표)대로 정렬하여 출력합니다.
 */
object QuestionParser {

    private const val TAG = "QuestionParser"

    // 문제 번호 줄: "1.", "2)", "Q1.", "19." 등 숫자로 시작하는 번호
    private val numberRegex = Regex("""^\s*(Q|NO|No)?\s*(\d{1,2})\s*[.)]?(.*)$""", RegexOption.IGNORE_CASE)
    private val standaloneNumberRegex = Regex("""^\s*(Q|NO|No)?\s*\d{1,2}\s*[.)]?\s*$""", RegexOption.IGNORE_CASE)

    // 화자 표시: "M-Cn", "W-Br", "M-Au" 처럼 줄 맨 앞에 붙는 것 (지운다)
    private val speakerRegex = Regex("""^[MW]-[A-Za-z]{2,3}\s*""")

    private fun isQuestionNumber(text: String): Boolean = standaloneNumberRegex.matches(text.trim())

    private fun numberOf(text: String): Int? {
        val digits = text.filter { it.isDigit() }
        return digits.toIntOrNull()
    }

    private fun findNumberLines(lines: List<OcrLine>): List<Int> {
        val starts = mutableListOf<Int>()
        for (i in lines.indices) {
            if (isQuestionNumber(lines[i].text)) {
                starts.add(i)
            }
        }
        return starts
    }

    private fun removeSpeaker(text: String): String =
        text.trim().replaceFirst(speakerRegex, "").trim()

    private fun extractNumberInfo(text: String): Pair<Int, String>? {
        val match = numberRegex.find(text.trim()) ?: return null
        val num = match.groupValues[2].toIntOrNull() ?: return null
        val rest = match.groupValues[3].trim()
        return num to rest
    }

    private fun parseChoice(text: String): Pair<String, String>? {
        var s = removeSpeaker(text)

        if (s.startsWith("(") || s.startsWith("[")) {
            s = s.substring(1).trim()
        }

        if (s.length < 2) return null

        val first = s[0]
        val second = s[1]

        val letter = when (first.uppercaseChar()) {
            'A', '1' -> "A"
            'B', '2' -> "B"
            'C', '3' -> "C"
            else -> null
        } ?: return null

        if (second != ')' && second != '.' && second != ']' && second != ' ') {
            return null
        }

        val content = s.substring(if (second in ")] .") 2 else 1).trim()
        if (content.isEmpty()) return null

        return letter to content
    }

    private fun cleanEnglish(text: String): String {
        val replaced = text
            .replace("|", "I")
            .replace('’', '\'')
            .replace('`', '\'')

        val pieces = replaced.split(' ', '\t', '\n', '\r')
        return pieces.filter { it.isNotEmpty() }.joinToString(" ")
    }

    fun parse(lines: List<OcrLine>): ParseResult {
        Log.d(TAG, "parse: total input lines = ${lines.size}")

        if (lines.isEmpty()) {
            return ParseResult(emptyList(), listOf("사진에서 인식된 글자가 없습니다."))
        }

        // 사진 상단(top Y)에서 하단 순서대로 엄격히 정렬
        val sortedLines = lines.sortedWith(compareBy({ it.leftY }, { it.box.left }))

        val questionIndices = mutableListOf<Triple<Int, Int, String>>() // (lineIndex, questionNumber, textAfterNumber)

        for (i in sortedLines.indices) {
            val numInfo = extractNumberInfo(sortedLines[i].text)
            if (numInfo != null) {
                questionIndices.add(Triple(i, numInfo.first, numInfo.second))
            }
        }

        Log.d(TAG, "Found question numbers at indices: $questionIndices")

        if (questionIndices.isEmpty()) {
            return fallbackParse(sortedLines)
        }

        val questions = mutableListOf<NumberedQuestion>()
        val skipped = mutableListOf<String>()

        for (k in questionIndices.indices) {
            val (lineIdx, qNum, initialText) = questionIndices[k]
            val nextLineIdx = if (k + 1 < questionIndices.size) questionIndices[k + 1].first else sortedLines.size

            // 번호 줄 아래 및 오른쪽 텍스트만 처리 (상단의 잘린 문장은 완전 제외)
            val subLines = sortedLines.subList(lineIdx, nextLineIdx)

            val question = parseQuestionBlock(subLines, initialText)
            if (question != null) {
                questions.add(NumberedQuestion(qNum, question))
            } else {
                skipped.add("${qNum}번 문제를 파싱하지 못했습니다.")
            }
        }

        // Y 좌표(위->아래) 순서대로 최종 문제 정렬
        val sortedQuestions = questions.sortedBy { it.number }

        return ParseResult(sortedQuestions, skipped)
    }

    private fun parseQuestionBlock(lines: List<OcrLine>, initialText: String): Question? {
        if (lines.isEmpty()) return null

        val qBuilder = StringBuilder()

        // 1. 번호 바로 옆 텍스트가 있으면 추가
        val cleanInit = cleanEnglish(removeSpeaker(initialText))
        if (cleanInit.isNotBlank()) {
            qBuilder.append(cleanInit)
        }

        var textComplete = qBuilder.contains("?") || (qBuilder.isNotEmpty() && qBuilder.endsWith("."))

        val choices = mutableMapOf<String, String>()
        var i = 1 // 0번 줄은 번호가 있는 줄

        // 2. 질문 문장 채우기 (마침기호 ? 또는 . 가 오거나 보기가 등장할 때까지)
        while (i < lines.size && !textComplete) {
            val lineText = lines[i].text
            val choice = parseChoice(lineText)

            if (choice != null) {
                break
            }

            val cleaned = cleanEnglish(removeSpeaker(lineText))
            if (cleaned.isNotBlank()) {
                if (qBuilder.isNotEmpty()) qBuilder.append(" ")
                qBuilder.append(cleaned)
                if (cleaned.endsWith("?") || cleaned.endsWith(".")) {
                    textComplete = true
                }
            }
            i++
        }

        // 3. 보기(A, B, C) 수집
        while (i < lines.size) {
            val choice = parseChoice(lines[i].text)
            if (choice != null) {
                val letter = choice.first
                var content = choice.second

                if (i + 1 < lines.size && parseChoice(lines[i + 1].text) == null) {
                    val nextClean = cleanEnglish(removeSpeaker(lines[i + 1].text))
                    if (nextClean.isNotBlank() && !nextClean.endsWith("?") && !nextClean.startsWith("(")) {
                        content = "$content $nextClean"
                        i++
                    }
                }
                if (!choices.containsKey(letter)) {
                    choices[letter] = cleanEnglish(content)
                }
            }
            i++
        }

        val questionText = cleanEnglish(qBuilder.toString().replace(Regex("""^\d+\.\s*"""), ""))
        if (questionText.isBlank() && choices.isEmpty()) return null

        return Question(
            questionText = questionText.ifBlank { "English Question" },
            choiceA = choices["A"] ?: "",
            choiceB = choices["B"] ?: "",
            choiceC = choices["C"] ?: "",
            correctAnswer = "",
            explanation = ""
        )
    }

    private fun fallbackParse(lines: List<OcrLine>): ParseResult {
        val questions = mutableListOf<NumberedQuestion>()

        var currentQuestionText = StringBuilder()
        val currentChoices = mutableMapOf<String, String>()
        var questionCount = 0

        for (line in lines) {
            val choice = parseChoice(line.text)
            if (choice != null) {
                currentChoices[choice.first] = cleanEnglish(choice.second)
            } else {
                val cleaned = cleanEnglish(removeSpeaker(line.text))
                if (cleaned.isNotBlank()) {
                    if (currentQuestionText.isNotEmpty()) currentQuestionText.append(" ")
                    currentQuestionText.append(cleaned)
                }
            }

            if (currentChoices.containsKey("A") && currentChoices.containsKey("B")) {
                questionCount++
                val qText = currentQuestionText.toString()
                    .replace("(A", "").replace("(B", "").replace("(C", "").replace(")", "").trim()

                questions.add(
                    NumberedQuestion(
                        number = questionCount,
                        question = Question(
                            questionText = qText.ifBlank { "Question $questionCount" },
                            choiceA = currentChoices["A"] ?: "",
                            choiceB = currentChoices["B"] ?: "",
                            choiceC = currentChoices["C"] ?: "",
                            correctAnswer = "",
                            explanation = ""
                        )
                    )
                )

                currentQuestionText = StringBuilder()
                currentChoices.clear()
            }
        }

        if (questions.isEmpty() && currentQuestionText.isNotBlank()) {
            val qText = currentQuestionText.toString().trim()
            questions.add(
                NumberedQuestion(
                    number = 1,
                    question = Question(
                        questionText = qText,
                        choiceA = currentChoices["A"] ?: "Option A",
                        choiceB = currentChoices["B"] ?: "Option B",
                        choiceC = currentChoices["C"] ?: "Option C",
                        correctAnswer = "",
                        explanation = ""
                    )
                )
            )
        }

        Log.d(TAG, "fallbackParse: produced ${questions.size} questions")
        return ParseResult(questions, emptyList())
    }

    fun parseExplanations(lines: List<OcrLine>): Map<Int, String> {
        val starts = findNumberLines(lines)
        val result = mutableMapOf<Int, String>()
        val seen = mutableSetOf<Int>()

        for ((index, start) in starts.withIndex()) {
            val number = numberOf(lines[start].text) ?: continue

            var end = lines.size
            if (index + 1 < starts.size) {
                end = starts[index + 1]
            }

            if (!seen.add(number)) {
                result.remove(number)
                continue
            }

            var explanationStart = -1
            for (i in start + 1 until end) {
                if (lines[i].text.contains("해설") || lines[i].text.contains("풀이")) {
                    explanationStart = i
                    break
                }
            }

            if (explanationStart == -1) continue

            val builder = StringBuilder()
            for (i in explanationStart until end) {
                if (builder.isNotEmpty()) builder.append(" ")
                builder.append(lines[i].text.trim())
            }
            result[number] = builder.toString().removePrefix("해설").removePrefix("풀이").trim()
        }

        return result
    }

    private fun answerFromExplanation(explanation: String): String {
        val found = mutableListOf<String>()

        for (letter in listOf("A", "B", "C")) {
            for (mark in listOf("정답", "정담", "정단", "정딥", "정당", "답")) {
                if (explanation.contains("($letter) $mark") || explanation.contains("($letter)$mark") || explanation.contains("정답 $letter")) {
                    found.add(letter)
                    break
                }
            }
        }

        return if (found.size == 1) found[0] else ""
    }

    fun attachExplanations(
        questions: List<NumberedQuestion>,
        explanations: Map<Int, String>
    ): List<Question> {
        val result = mutableListOf<Question>()

        for (item in questions) {
            var count = 0
            for (other in questions) {
                if (other.number == item.number) count++
            }

            val explanation = explanations[item.number]
            if (count == 1 && explanation != null) {
                result.add(
                    item.question.copy(
                        explanation = explanation,
                        correctAnswer = answerFromExplanation(explanation)
                    )
                )
            } else {
                result.add(item.question)
            }
        }
        return result
    }
}
