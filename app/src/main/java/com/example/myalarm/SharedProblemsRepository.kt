package com.example.myalarm

import android.os.Handler
import android.os.Looper
import com.example.myalarm.data.Question
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 파이어베이스(Firebase Realtime Database) REST API 연결 설정.
 * 예) "https://my-alarm-app-default-rtdb.firebaseio.com" 또는 "https://my-wake-app.example.com"
 * 주소를 적으면 파이어베이스 Realtime Database 와 실시간으로 연동하여 공유 문제를 가져오고 업로드합니다.
 */
object AppConfig {
    var FIREBASE_DATABASE_URL: String = ""
        get() = field.ifBlank { SERVER_URL }
        set(value) { field = value }

    var SERVER_URL: String = ""
}

data class SharedProblem(
    val id: String,
    val authorName: String,
    val problem: String,
    val category: String,
    val difficulty: String,
    val sharedAt: String,
    val choiceA: String = "",
    val choiceB: String = "",
    val choiceC: String = "",
    val correctAnswer: String = ""
)

object SharedProblemsRepository {

    private val categoryLabels = mapOf(
        "focus" to "집중력",
        "mixed" to "영어 종합 문제",
        "quick" to "빠른 영어 문제"
    )
    private val difficultyLabels = mapOf(
        "easy" to "쉬움",
        "hard" to "어려움",
        "normal" to "보통"
    )

    /**
     * 파이어베이스 Database에서 공유된 문제 목록을 가져온다 (GET /shared_problems.json).
     * 파이어베이스 Realtime DB JSON 형식(Map 및 Array)과 일반 REST API 형식을 모두 자동 파싱합니다.
     */
    fun fetch(onResult: (List<SharedProblem>) -> Unit) {
        val targetUrl = AppConfig.FIREBASE_DATABASE_URL.trimEnd('/')
        if (targetUrl.isBlank()) {
            onResult(emptyList())
            return
        }

        val mainHandler = Handler(Looper.getMainLooper())

        Thread {
            val result = try {
                val fullUrl = if (targetUrl.endsWith(".json")) targetUrl else "$targetUrl/shared_problems.json"
                val connection = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    requestMethod = "GET"
                }

                val body = try {
                    connection.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    connection.disconnect()
                }

                parseFirebaseOrServerJson(body)
            } catch (e: Exception) {
                emptyList()
            }

            mainHandler.post { onResult(result) }
        }.start()
    }

    /**
     * 내가 등록한 영어 문제를 파이어베이스 Database에 업로드/공유한다 (POST /shared_problems.json).
     */
    fun uploadToFirebase(
        question: Question,
        authorName: String = "사용자",
        onResult: (Boolean) -> Unit
    ) {
        val targetUrl = AppConfig.FIREBASE_DATABASE_URL.trimEnd('/')
        if (targetUrl.isBlank()) {
            onResult(false)
            return
        }

        val mainHandler = Handler(Looper.getMainLooper())

        Thread {
            val success = try {
                val fullUrl = if (targetUrl.endsWith(".json")) targetUrl else "$targetUrl/shared_problems.json"
                val connection = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }

                val isoDate = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).format(Date())
                val jsonPayload = JSONObject().apply {
                    put("authorName", authorName.ifBlank { "익명" })
                    put("problem", question.questionText)
                    put("choiceA", question.choiceA)
                    put("choiceB", question.choiceB)
                    put("choiceC", question.choiceC)
                    put("correctAnswer", question.correctAnswer)
                    put("category", "TOEIC Part 2")
                    put("difficulty", "보통")
                    put("sharedAt", isoDate)
                }.toString()

                OutputStreamWriter(connection.outputStream, "UTF-8").use { it.write(jsonPayload) }

                val responseCode = connection.responseCode
                connection.disconnect()
                responseCode in 200..299
            } catch (e: Exception) {
                false
            }

            mainHandler.post { onResult(success) }
        }.start()
    }

    private fun parseFirebaseOrServerJson(jsonText: String): List<SharedProblem> {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty() || trimmed == "null") return emptyList()

        val list = mutableListOf<SharedProblem>()

        if (trimmed.startsWith("{")) {
            val jsonObj = JSONObject(trimmed)
            if (jsonObj.has("docs")) {
                // Payload CMS / Custom Server REST
                val docs = jsonObj.getJSONArray("docs")
                for (i in 0 until docs.length()) {
                    parseSingleObject(docs.getJSONObject(i), "doc_$i")?.let { list.add(it) }
                }
            } else {
                // Firebase Realtime DB JSON Map: { "-N12345": { ... }, "-N67890": { ... } }
                val keys = jsonObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val childObj = jsonObj.optJSONObject(key)
                    if (childObj != null) {
                        parseSingleObject(childObj, key)?.let { list.add(it) }
                    }
                }
            }
        } else if (trimmed.startsWith("[")) {
            // Firebase / REST JSON Array: [ { ... }, { ... } ]
            val jsonArray = JSONArray(trimmed)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.optJSONObject(i)
                if (obj != null) {
                    parseSingleObject(obj, "arr_$i")?.let { list.add(it) }
                }
            }
        }

        return list.reversed() // 최신 업로드 문제 순으로 정렬
    }

    private fun parseSingleObject(doc: JSONObject, defaultId: String): SharedProblem? {
        val problem = doc.optString("problem")
        if (problem.isBlank()) return null

        val category = doc.optString("category")
        val difficulty = doc.optString("difficulty")

        return SharedProblem(
            id = doc.optString("id", defaultId),
            authorName = doc.optString("authorName", "익명"),
            problem = problem,
            category = categoryLabels[category] ?: category.ifBlank { "TOEIC Part 2" },
            difficulty = difficultyLabels[difficulty] ?: difficulty.ifBlank { "보통" },
            sharedAt = formatDate(doc.optString("sharedAt")),
            choiceA = doc.optString("choiceA"),
            choiceB = doc.optString("choiceB"),
            choiceC = doc.optString("choiceC"),
            correctAnswer = doc.optString("correctAnswer")
        )
    }

    private fun formatDate(iso: String): String {
        if (iso.isBlank()) return ""
        val parts = iso.take(10).split("-")
        if (parts.size != 3) return iso
        val month = parts[1].toIntOrNull() ?: return iso
        val day = parts[2].toIntOrNull() ?: return iso
        return "${month}월 ${day}일"
    }
}
