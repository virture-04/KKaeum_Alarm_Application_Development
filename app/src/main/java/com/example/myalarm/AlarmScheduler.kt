package com.example.myalarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** 알람을 끌 때 풀어야 하는 문제의 난이도 */
enum class Difficulty(val label: String, val count: Int) {
    EASY("쉬움", 2),
    NORMAL("보통", 3),
    HARD("어려움", 5);

    val summary: String get() = "$label · ${count}문제"

    companion object {
        fun from(name: String?): Difficulty =
            entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

/** 알람 한 개. 화면(Compose)에서 안전하게 쓰도록 값이 바뀌지 않는(immutable) 형태로 둔다. */
data class AlarmItem(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
    val days: Set<Int> = AlarmScheduler.DAY_ORDER.toSet(),
    val label: String = "알람",
    val difficulty: Difficulty = Difficulty.NORMAL,
    val volume: Int = 70
)

object AlarmScheduler {
    private const val PREFS = "MyAlarmPrefs"
    private const val KEY = "alarms"
    val koreaTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Seoul")

    /** 월 ~ 일 순서 */
    val DAY_ORDER = listOf(
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY,
        Calendar.SATURDAY,
        Calendar.SUNDAY
    )
    val DAY_LABELS = listOf("월", "화", "수", "목", "금", "토", "일")

    // 24시간(0~23)을 "오전/오후 hh:mm" 문자열로 변환하는 도우미 함수
    fun formatAmPm(hour: Int, minute: Int): String =
        "${periodText(hour)} ${timeText(hour, minute)}"

    /** "06:30" 형태 (12시간제) */
    fun timeText(hour: Int, minute: Int): String {
        val displayHour = if (hour % 12 == 0) 12 else hour % 12
        return String.format(Locale.US, "%02d:%02d", displayHour, minute)
    }

    /**
     * 화면·알림에 쓰는 알람 이름. 이름 끝에 이미 "알람"이 있으면 그대로 쓰고, 없으면 " 알람"을 붙인다.
     * 예) "" / "알람" → "알람",  "아침 알람" → "아침 알람",  "기상" → "기상 알람"
     */
    fun displayName(label: String?): String {
        val name = label?.trim().orEmpty()
        return when {
            name.isEmpty() -> "알람"
            name.endsWith("알람") -> name
            else -> "$name 알람"
        }
    }

    /** "오전" / "오후" */
    fun periodText(hour: Int): String = if (hour < 12) "오전" else "오후"

    /** "월 · 화 · 수" 또는 "매일" */
    fun formatDays(days: Set<Int>): String = when {
        days.size == DAY_ORDER.size -> "매일"
        days.isEmpty() -> "요일 없음"
        else -> DAY_ORDER.indices
            .filter { DAY_ORDER[it] in days }
            .joinToString(" · ") { DAY_LABELS[it] }
    }

    fun load(context: Context): MutableList<AlarmItem> {
        val result = mutableListOf<AlarmItem>()
        val json = context.getSharedPreferences(
            PREFS, Context.MODE_PRIVATE
        ).getString(KEY, null) ?: return result

        try {
            val array = JSONArray(json)

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val days = mutableSetOf<Int>()

                if (item.has("days")) {
                    val savedDays = item.getJSONArray("days")
                    for (j in 0 until savedDays.length()) {
                        days.add(savedDays.getInt(j))
                    }
                } else {
                    days.addAll(DAY_ORDER)
                }

                result.add(
                    AlarmItem(
                        id = item.getInt("id"),
                        hour = item.getInt("hour"),
                        minute = item.getInt("minute"),
                        enabled = item.optBoolean("enabled", true),
                        days = days,
                        // 예전 버전에서 저장된 알람에는 아래 값이 없어서 기본값을 쓴다
                        label = item.optString("label", "알람"),
                        difficulty = Difficulty.from(item.optString("difficulty", null)),
                        volume = item.optInt("volume", 70)
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return result
    }

    fun save(context: Context, alarms: List<AlarmItem>) {
        val array = JSONArray()

        for (alarm in alarms) {
            val daysArray = JSONArray()
            alarm.days.sorted().forEach { daysArray.put(it) }

            array.put(
                JSONObject().apply {
                    put("id", alarm.id)
                    put("hour", alarm.hour)
                    put("minute", alarm.minute)
                    put("enabled", alarm.enabled)
                    put("days", daysArray)
                    put("label", alarm.label)
                    put("difficulty", alarm.difficulty.name)
                    put("volume", alarm.volume)
                }
            )
        }

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, array.toString())
            .apply()
    }

    fun cancel(context: Context, alarm: AlarmItem) {
        val intent = Intent(context, AlarmReceiver::class.java)

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            alarm.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val manager = context.getSystemService(
            Context.ALARM_SERVICE
        ) as AlarmManager

        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    /** 이 알람이 다음에 울릴 시각. 켜져 있는지는 보지 않고, 선택한 요일 기준으로만 계산한다. */
    fun nextTrigger(
        alarm: AlarmItem,
        nowMillis: Long = System.currentTimeMillis()
    ): Calendar? {
        if (alarm.days.isEmpty()) return null

        for (offset in 0..7) {
            val candidate = Calendar.getInstance(koreaTimeZone).apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, alarm.hour)
                set(Calendar.MINUTE, alarm.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (candidate.get(Calendar.DAY_OF_WEEK) in alarm.days &&
                candidate.timeInMillis > nowMillis
            ) {
                return candidate
            }
        }
        return null
    }

    fun scheduleNext(context: Context, alarm: AlarmItem) {
        cancel(context, alarm)

        if (!alarm.enabled || alarm.days.isEmpty()) return

        val manager = context.getSystemService(
            Context.ALARM_SERVICE
        ) as AlarmManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !manager.canScheduleExactAlarms()
        ) return

        val time = nextTrigger(alarm) ?: return

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("alarmId", alarm.id)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            alarm.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        // setAlarmClock = "알람 시계" 전용 예약.
        // setExactAndAllowWhileIdle 로 예약하면 최신 안드로이드(AudioHardening)가 알람 소리를
        // "백그라운드 재생"으로 보고 음소거해 버린다. (폰을 쓰는 중이라 상단 팝업만 뜨면 소리가 안 났던 이유)
        // setAlarmClock 으로 예약하면 알람 앱으로 인정되어 소리 서비스가 정상적으로 소리를 낼 수 있다.
        // 상단 상태바에 알람 아이콘도 표시되고, 누르면 앱이 열린다.
        val showIntent = PendingIntent.getActivity(
            context,
            alarm.id + 50000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.setAlarmClock(
            AlarmManager.AlarmClockInfo(time.timeInMillis, showIntent),
            pendingIntent
        )
    }

    fun scheduleAll(context: Context) {
        load(context).forEach { scheduleNext(context, it) }
    }
}
