package com.example.myalarm

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 알람을 같이 관리하기 위한 묶음 */
data class AlarmGroup(
    val id: Long,
    val name: String,
    val alarmIds: List<Int>
)

/** 문제를 푼 기록 한 건 */
data class ProblemRecord(
    val dateKey: String,      // yyyy-MM-dd
    val problem: String,
    val submitted: String,    // 처음 낸 오답 (맞혔으면 빈 문자열)
    val answer: String,
    val category: String,
    val wrong: Boolean,
    val timestamp: Long
)

/** 알람 외에 앱이 저장하는 값들(풀이 기록, 한 번에 성공한 날, 알람 그룹). 사진으로 등록한 문제는 Room DB(data/)에 저장한다 */
object AppStore {
    private const val PREFS = "WakeStore"
    private const val KEY_RECORDS = "records"
    private const val KEY_SUCCESS = "successDays"
    private const val KEY_GROUPS = "groups"
    private const val KEY_MASTER_RESTORE = "masterRestoreIds"
    private const val MAX_RECORDS = 300

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun dateKey(millis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = AlarmScheduler.koreaTimeZone
        }.format(Date(millis))

    // ---------- 풀이 기록 ----------

    fun recordProblemResult(context: Context, problem: Problem, firstWrong: String?) {
        val records = loadRecords(context).toMutableList()
        val now = System.currentTimeMillis()
        records.add(
            ProblemRecord(
                dateKey = dateKey(now),
                problem = problem.text,
                submitted = firstWrong ?: "",
                answer = problem.answer.toString(),
                category = problem.category,
                wrong = firstWrong != null,
                timestamp = now
            )
        )

        val array = JSONArray()
        records.takeLast(MAX_RECORDS).forEach { r ->
            array.put(
                JSONObject().apply {
                    put("d", r.dateKey)
                    put("p", r.problem)
                    put("s", r.submitted)
                    put("a", r.answer)
                    put("c", r.category)
                    put("w", r.wrong)
                    put("t", r.timestamp)
                }
            )
        }
        prefs(context).edit().putString(KEY_RECORDS, array.toString()).apply()
    }

    fun loadRecords(context: Context): List<ProblemRecord> {
        val json = prefs(context).getString(KEY_RECORDS, null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                ProblemRecord(
                    dateKey = o.getString("d"),
                    problem = o.getString("p"),
                    submitted = o.optString("s", ""),
                    answer = o.optString("a", ""),
                    category = o.optString("c", ""),
                    wrong = o.optBoolean("w", false),
                    timestamp = o.optLong("t", 0L)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ---------- 한 번에 알람을 끈 날 ----------

    fun markSuccessDay(context: Context) {
        val days = loadSuccessDays(context).toMutableSet()
        days.add(dateKey())
        prefs(context).edit().putStringSet(KEY_SUCCESS, days).apply()
    }

    fun loadSuccessDays(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_SUCCESS, emptySet())?.toSet() ?: emptySet()

    // ---------- 마스터 스위치 ----------

    /** 마스터 스위치로 모두 끄기 직전에 켜져 있던 알람 id 들 (다시 켤 때 이 알람들만 켠다) */
    fun saveMasterRestoreIds(context: Context, ids: Set<Int>) {
        prefs(context).edit().putStringSet(KEY_MASTER_RESTORE, ids.map { it.toString() }.toSet()).apply()
    }

    fun loadMasterRestoreIds(context: Context): Set<Int> =
        prefs(context).getStringSet(KEY_MASTER_RESTORE, emptySet())
            ?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()

    // ---------- 알람 그룹 ----------

    fun loadGroups(context: Context): List<AlarmGroup> {
        val json = prefs(context).getString(KEY_GROUPS, null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                val ids = o.getJSONArray("ids")
                AlarmGroup(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    alarmIds = (0 until ids.length()).map { ids.getInt(it) }
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveGroups(context: Context, groups: List<AlarmGroup>) {
        val array = JSONArray()
        groups.forEach { g ->
            array.put(
                JSONObject().apply {
                    put("id", g.id)
                    put("name", g.name)
                    put("ids", JSONArray(g.alarmIds))
                }
            )
        }
        prefs(context).edit().putString(KEY_GROUPS, array.toString()).apply()
    }
}
