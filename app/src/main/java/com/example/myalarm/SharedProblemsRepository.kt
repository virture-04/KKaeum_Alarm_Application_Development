package com.example.myalarm

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import com.example.myalarm.data.Question
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 파이어베이스 Firestore 연결 설정 (REST API 사용, SDK 없이 HTTP 로 직접 통신한다).
 * 값은 Firebase 콘솔에서 받은 google-services.json 의 project_id / current_key 이다.
 */
object AppConfig {
    const val FIREBASE_PROJECT_ID = "kkaeum-8ba14"
    const val FIREBASE_API_KEY = "AIzaSyCoE3j-NuTSOLkPgDXY6PI3ajtdsh1qVoA"

    /** 공유 문제가 저장되는 Firestore 컬렉션 이름 (보안 규칙의 match /questions/{docId} 와 같아야 한다) */
    const val SHARED_COLLECTION = "questions"

    val FIRESTORE_DOCUMENTS_URL: String
        get() = "https://firestore.googleapis.com/v1/projects/$FIREBASE_PROJECT_ID/databases/(default)/documents"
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
    val correctAnswer: String = "",
    val createdAtMillis: Long = 0L
)

/**
 * Firebase 익명 로그인 (REST).
 * 보안 규칙이 request.auth != null 을 요구하므로, 요청마다 여기서 받은 ID 토큰을 붙인다.
 * 토큰은 1시간 동안 유효하고, 만료되면 refreshToken 으로 다시 받는다.
 *
 * refreshToken 을 기기(SharedPreferences)에 저장해 두어서, 앱을 껐다 켜도 같은 익명 사용자를 계속 쓴다.
 * (refreshToken 만 있으면 같은 사용자의 새 ID 토큰을 받을 수 있다)
 * 백그라운드 스레드에서만 호출해야 한다.
 */
private object AnonymousAuth {
    private const val PREFS_NAME = "firebase_auth"
    private const val KEY_REFRESH_TOKEN = "refresh_token"

    private var prefs: SharedPreferences? = null
    private var idToken: String? = null
    private var refreshToken: String? = null
    private var expiresAtMillis: Long = 0

    /** 서버가 요청을 거절했을 때 (4xx/5xx). 네트워크 오류와 구분하려고 쓴다. */
    class HttpError(val code: Int) : Exception("HTTP $code")

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        refreshToken = p.getString(KEY_REFRESH_TOKEN, null)
    }

    @Synchronized
    fun token(): String {
        val current = idToken
        // 만료 1분 전이면 미리 새로 받는다
        if (current != null && System.currentTimeMillis() < expiresAtMillis - 60_000) return current

        val refresh = refreshToken
        if (refresh != null) {
            try {
                val res = postForm(
                    "https://securetoken.googleapis.com/v1/token?key=${AppConfig.FIREBASE_API_KEY}",
                    "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(refresh, "UTF-8")
                )
                return save(res.getString("id_token"), res.getString("refresh_token"), res.getString("expires_in"))
            } catch (e: HttpError) {
                // 400번대 = 저장된 토큰이 더 이상 유효하지 않음(콘솔에서 사용자 삭제 등) → 아래에서 새 익명 계정을 만든다.
                // 그 밖의 오류(인터넷 끊김, 서버 오류)는 그대로 실패시켜서, 멀쩡한 계정을 버리지 않게 한다.
                if (e.code !in 400..499) throw e
            }
        }

        val res = postJson(
            "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${AppConfig.FIREBASE_API_KEY}",
            JSONObject().put("returnSecureToken", true)
        )
        return save(res.getString("idToken"), res.getString("refreshToken"), res.getString("expiresIn"))
    }

    /** 서버가 토큰을 거절했을 때(401/403) 부른다. 다음 token() 에서 새로 받는다. */
    @Synchronized
    fun invalidate() {
        idToken = null
        expiresAtMillis = 0
    }

    private fun save(id: String, refresh: String, expiresInSeconds: String): String {
        idToken = id
        refreshToken = refresh
        expiresAtMillis = System.currentTimeMillis() + (expiresInSeconds.toLongOrNull() ?: 3600) * 1000
        prefs?.edit()?.putString(KEY_REFRESH_TOKEN, refresh)?.apply()
        return id
    }

    private fun postJson(url: String, body: JSONObject): JSONObject =
        post(url, body.toString(), "application/json; charset=UTF-8")

    private fun postForm(url: String, body: String): JSONObject =
        post(url, body, "application/x-www-form-urlencoded")

    private fun post(url: String, body: String, contentType: String): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", contentType)
        }
        try {
            OutputStreamWriter(connection.outputStream, "UTF-8").use { it.write(body) }
            if (connection.responseCode !in 200..299) throw HttpError(connection.responseCode)
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }
}

object SharedProblemsRepository {

    private val mainHandler = Handler(Looper.getMainLooper())

    /** 앱 시작 시 한 번 호출한다. 저장해 둔 익명 사용자 정보를 불러온다. */
    fun init(context: Context) {
        AnonymousAuth.init(context)
    }

    /**
     * Firestore 의 questions 컬렉션에서 공유된 문제를 전부 가져와 최신순으로 돌려준다.
     * 실패하면 null 을 돌려준다. (빈 목록 = "공유된 문제가 없음" 과 구분하려는 것이다)
     *
     * - 서버에서 orderBy 로 정렬하면 createdAt 필드가 없는 문서는 아예 빠져 버리므로, 받은 뒤 앱에서 정렬한다.
     * - 한 번에 최대 300개씩 받고, nextPageToken 이 있으면 다음 쪽을 이어서 받는다.
     * - 토큰이 거절되면(401/403) 새 토큰으로 한 번 더 시도한다.
     * - 같은 질문이 문서 이름만 다르게 여러 개 있으면(예전 버전 앱이 올린 것) 하나만 남긴다.
     */
    fun fetch(onResult: (List<SharedProblem>?) -> Unit) {
        Thread {
            val result = try {
                val docs = mutableListOf<JSONObject>()
                var pageToken: String? = null
                var pages = 0
                do {
                    val page = getJsonWithRetry(listUrl(pageToken))
                    page.optJSONArray("documents")?.let { arr ->
                        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { docs.add(it) }
                    }
                    pageToken = page.optString("nextPageToken").ifEmpty { null }
                    pages++
                } while (pageToken != null && pages < 20)

                docs.mapNotNull { parseDocument(it) }
                    .sortedByDescending { it.createdAtMillis }
                    .distinctBy { questionKey(it.problem) }
            } catch (e: Exception) {
                null
            }

            mainHandler.post { onResult(result) }
        }.start()
    }

    private fun listUrl(pageToken: String?): String {
        val base = "${AppConfig.FIRESTORE_DOCUMENTS_URL}/${AppConfig.SHARED_COLLECTION}?pageSize=300"
        return if (pageToken == null) base else "$base&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}"
    }

    /** GET 요청. 401/403 이면 토큰을 새로 받아 한 번만 더 시도한다. 그래도 실패하면 예외. */
    private fun getJsonWithRetry(url: String): JSONObject {
        for (attempt in 0..1) {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer ${AnonymousAuth.token()}")
            }
            try {
                val code = connection.responseCode
                if (code in 200..299) {
                    return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                }
                if ((code == 401 || code == 403) && attempt == 0) {
                    AnonymousAuth.invalidate()
                    continue
                }
                throw AnonymousAuth.HttpError(code)
            } finally {
                connection.disconnect()
            }
        }
        throw IllegalStateException("unreachable")
    }

    /**
     * 내가 등록한 영어 문제를 Firestore 에 업로드/공유한다.
     * 문서 ID 를 질문 문장으로 만들기 때문에, 같은 질문을 다시 올리면 새로 생기지 않고 덮어쓴다.
     * (PATCH 는 문서가 없으면 만들고(create), 있으면 바꾼다(update). 규칙에서 둘 다 허용한다.)
     *
     * 보안 규칙이 받는 필드는 정확히 questionText, choiceA~C, correctAnswer, explanation, createdAt 뿐이다.
     * 정답이 A/B/C 중 하나가 아니면 규칙에서 거절되므로 보내지 않고 바로 실패로 돌려준다.
     */
    @Suppress("UNUSED_PARAMETER")
    fun uploadToFirebase(
        question: Question,
        authorName: String = "사용자", // 규칙이 작성자 필드를 허용하지 않아 저장하지 않는다
        onResult: (Boolean) -> Unit
    ) {
        val answer = question.correctAnswer.trim().uppercase()
        if (answer !in listOf("A", "B", "C") || question.questionText.isBlank()) {
            onResult(false)
            return
        }

        Thread {
            val success = try {
                val token = AnonymousAuth.token()
                val docId = URLEncoder.encode(documentIdFor(question.questionText), "UTF-8").replace("+", "%20")
                val url = "${AppConfig.FIRESTORE_DOCUMENTS_URL}/${AppConfig.SHARED_COLLECTION}/$docId"
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    // HttpURLConnection 은 PATCH 를 지원하지 않아서 POST + 헤더로 보낸다
                    requestMethod = "POST"
                    setRequestProperty("X-HTTP-Method-Override", "PATCH")
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Authorization", "Bearer $token")
                }

                // Firestore 는 값마다 타입을 적어야 한다: { "필드": { "stringValue": "..." } }
                val fields = JSONObject().apply {
                    put("questionText", stringValue(question.questionText.trim()))
                    put("choiceA", stringValue(question.choiceA))
                    put("choiceB", stringValue(question.choiceB))
                    put("choiceC", stringValue(question.choiceC))
                    put("correctAnswer", stringValue(answer))
                    put("explanation", stringValue(question.explanation))
                    // 규칙: createdAt is number → 밀리초 정수로 보낸다 (integerValue 는 문자열로 적는다)
                    put("createdAt", JSONObject().put("integerValue", System.currentTimeMillis().toString()))
                }
                val payload = JSONObject().put("fields", fields).toString()

                try {
                    OutputStreamWriter(connection.outputStream, "UTF-8").use { it.write(payload) }
                    connection.responseCode in 200..299
                } finally {
                    connection.disconnect()
                }
            } catch (e: Exception) {
                false
            }

            mainHandler.post { onResult(success) }
        }.start()
    }

    private fun stringValue(value: String) = JSONObject().put("stringValue", value)

    /** 같은 질문인지 비교할 때 쓰는 열쇠: 공백 정리 + 소문자 */
    private fun questionKey(questionText: String): String =
        questionText.trim().replace(Regex("\\s+"), " ").lowercase()

    /**
     * 질문 문장 → 항상 같은 문서 이름.
     * 서버에 이미 있는 문서들(다른 버전 앱의 QuestionSync 가 올린 것)과 같은 규칙이다:
     * "/" 를 공백으로 바꾸고, 공백을 하나로 줄이고, 소문자로 만든다.
     * Firestore 문서 이름 제한(1500바이트, "." / ".." / __이름__ 금지)에 걸리면 SHA-256 으로 대신한다.
     */
    private fun documentIdFor(questionText: String): String {
        val key = questionKey(questionText.replace("/", " "))
        val invalid = key.isEmpty() || key == "." || key == ".." ||
            (key.startsWith("__") && key.endsWith("__")) ||
            key.toByteArray(Charsets.UTF_8).size > 1500
        if (!invalid) return key
        return MessageDigest.getInstance("SHA-256")
            .digest(questionText.trim().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(40)
    }

    /** Firestore 문서 { "name": ..., "fields": {...} } 하나를 읽는다 */
    private fun parseDocument(doc: JSONObject): SharedProblem? {
        val id = doc.optString("name").substringAfterLast('/')
        val fields = doc.optJSONObject("fields") ?: return null
        return parseFields(fields, id)
    }

    private fun parseFields(fields: JSONObject, id: String): SharedProblem? {
        fun str(name: String): String = fields.optJSONObject(name)?.optString("stringValue").orEmpty()

        val problem = str("questionText")
        if (problem.isBlank()) return null

        val createdAt = fields.optJSONObject("createdAt")?.let {
            it.optString("integerValue").toLongOrNull() ?: it.optDouble("doubleValue").takeIf { d -> !d.isNaN() }?.toLong()
        }

        return SharedProblem(
            id = id,
            authorName = "익명",
            problem = problem,
            category = "TOEIC Part 2",
            difficulty = "보통",
            sharedAt = createdAt?.let { formatDate(it) } ?: "",
            createdAtMillis = createdAt ?: 0L,
            choiceA = str("choiceA"),
            choiceB = str("choiceB"),
            choiceC = str("choiceC"),
            correctAnswer = str("correctAnswer")
        )
    }

    private fun formatDate(millis: Long): String =
        SimpleDateFormat("M월 d일", Locale.KOREA).format(Date(millis))
}
