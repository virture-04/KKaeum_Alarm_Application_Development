package com.example.myalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myalarm.AlarmScheduler
import com.example.myalarm.AppStore
import java.util.Calendar
import java.util.Locale

@Composable
fun HistoryTab(state: AppState) {
    val tz = AlarmScheduler.koreaTimeZone
    val cal = Calendar.getInstance(tz).apply { timeInMillis = state.now }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    val today = cal.get(Calendar.DAY_OF_MONTH)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val monthPrefix = String.format(Locale.US, "%04d-%02d-", year, month)

    // 이번 달 1일이 무슨 요일인지 (일요일 시작 달력)
    val firstWeekday = Calendar.getInstance(tz).apply {
        timeInMillis = state.now
        set(Calendar.DAY_OF_MONTH, 1)
    }.get(Calendar.DAY_OF_WEEK) - 1

    val successDaysInMonth = state.successDays
        .filter { it.startsWith(monthPrefix) }
        .mapNotNull { it.takeLast(2).toIntOrNull() }
        .toSet()

    // 연속 성공: 오늘(또는 오늘 아직 안 끝났으면 어제)부터 거꾸로 센다
    var streak = 0
    val streakCal = Calendar.getInstance(tz).apply { timeInMillis = state.now }
    if (AppStore.dateKey(streakCal.timeInMillis) !in state.successDays) {
        streakCal.add(Calendar.DAY_OF_YEAR, -1)
    }
    while (AppStore.dateKey(streakCal.timeInMillis) in state.successDays) {
        streak++
        streakCal.add(Calendar.DAY_OF_YEAR, -1)
    }

    // 성공률 = 한 번에 끈 날 ÷ 이번 달에 앱을 쓰기 시작한 날부터 오늘까지의 날 수
    // (1일부터 세면, 이번 달 중간에 처음 쓴 사람은 첫날 성공해도 성공률이 낮게 나온다)
    val firstActiveDay = (
        successDaysInMonth +
            state.records.map { it.dateKey }
                .filter { it.startsWith(monthPrefix) }
                .mapNotNull { it.takeLast(2).toIntOrNull() }
        ).minOrNull()
    val activeDays = if (firstActiveDay == null) 0 else today - firstActiveDay + 1
    val successRate = if (activeDays <= 0) 0 else (successDaysInMonth.size * 100 / activeDays).coerceAtMost(100)

    val thirtyDaysAgo = state.now - 30L * 24 * 60 * 60 * 1000
    val recent = state.records.filter { it.timestamp >= thirtyDaysAgo }
    val wrongRecent = recent.filter { it.wrong }
    val wrongRate = if (recent.isEmpty()) 0 else wrongRecent.size * 100 / recent.size

    Spacer(Modifier.height(12.dp))

    // ---- 이번 달 한 번에 성공 ----
    HeroCard(color = WakeColors.Deep) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                IconBadge(IconName.Flame, Color.White.copy(alpha = 0.1f), Color(0xFF7CE0B7), size = 44.dp, iconSize = 22.dp)
                WText(
                    "이번 달 한 번에 성공", 12, color = Color(0xFFAFD0C3),
                    weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 24.dp)
                )
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
                    WText(
                        "${successDaysInMonth.size}", 36,
                        color = Color.White, weight = FontWeight.ExtraBold, letterSpacing = (-2).sp
                    )
                    WText(
                        "일", 18, color = WakeColors.LightMint,
                        modifier = Modifier.padding(start = 4.dp, bottom = 5.dp)
                    )
                }
            }
            Column(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.1f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.End
            ) {
                WText("연속 성공", 10, color = Color(0xFFAFD0C3), weight = FontWeight.SemiBold)
                WText(
                    "${streak}일째", 18, color = Color.White,
                    weight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }

    // ---- 달력 ----
    Spacer(Modifier.height(20.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .wakeCard(radius = 24.dp)
            .padding(20.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                WText("한 번에 끈 날", 16, weight = FontWeight.ExtraBold)
                WText(
                    "문제를 틀리지 않고 알람을 해제한 날짜예요", 11,
                    color = WakeColors.Muted, modifier = Modifier.padding(top = 4.dp)
                )
            }
            IconBadge(IconName.Calendar, WakeColors.Mint, WakeColors.Green, size = 40.dp, iconSize = 19.dp)
        }

        Row(
            Modifier
                .padding(top = 20.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WText("${year}년 ${month}월", 14, weight = FontWeight.ExtraBold)
            Pill("성공률 ${successRate}%", Color(0xFFEDF8F3), WakeColors.Green)
        }

        Row(Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()) {
            listOf("일", "월", "화", "수", "목", "금", "토").forEach { day ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    WText(day, 10, color = Color(0xFF9AA6A0), weight = FontWeight.SemiBold)
                }
            }
        }

        // 날짜 칸: 앞쪽 빈칸 + 1일부터 말일까지
        val cells: List<Int?> = List(firstWeekday) { null } + (1..daysInMonth).map { it }
        Column(
            Modifier.padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    for (i in 0 until 7) {
                        val day = week.getOrNull(i)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (day != null) {
                                val isToday = day == today
                                val isSuccess = day in successDaysInMonth
                                Box(
                                    Modifier
                                        .size(32.dp)
                                        .then(
                                            when {
                                                isToday -> Modifier
                                                    .border(4.dp, Color(0xFFE4F3EC), CircleShape)
                                                    .background(WakeColors.Deep, CircleShape)
                                                isSuccess -> Modifier.background(Color(0xFFDFF4EA), CircleShape)
                                                else -> Modifier
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    WText(
                                        "$day", 12,
                                        color = when {
                                            isToday -> Color.White
                                            isSuccess -> Color(0xFF11815A)
                                            else -> Color(0xFF6F7D76)
                                        },
                                        weight = FontWeight.SemiBold,
                                        align = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier
                .padding(top = 16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .background(Color(0xFFBCE8D3), CircleShape)
            )
            WText(
                "  초록색 날짜는 한 번에 알람을 끈 날이에요", 10,
                color = Color(0xFF74837C), weight = FontWeight.Medium
            )
        }
    }

    // ---- 오답률 ----
    Spacer(Modifier.height(28.dp))
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        SectionTitle("문제 오답률", "최근 30일 풀이 기준", Modifier.weight(1f))
        WText("${wrongRate}%", 24, color = WakeColors.Red, weight = FontWeight.ExtraBold)
    }
    Spacer(Modifier.height(16.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .wakeCard(radius = 22.dp)
            .padding(20.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFFE5F3EC))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(wrongRate / 100f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFEF7666))
            )
        }
        Row(Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                WText("전체 문제", 10, color = WakeColors.Muted, weight = FontWeight.SemiBold)
                WText("${recent.size}개", 18, weight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp))
            }
            Column(Modifier.weight(1f)) {
                WText("틀린 문제", 10, color = WakeColors.Muted, weight = FontWeight.SemiBold)
                WText(
                    "${wrongRecent.size}개", 18, color = WakeColors.Red,
                    weight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }

    // ---- 틀린 문제 모아보기 ----
    Spacer(Modifier.height(28.dp))
    SectionTitle("틀린 문제 모아보기", "헷갈렸던 문제를 다시 확인해 보세요")
    Spacer(Modifier.height(16.dp))

    val wrongList = state.records.filter { it.wrong }.sortedByDescending { it.timestamp }.take(20)
    if (wrongList.isEmpty()) {
        Box(
            Modifier
                .fillMaxWidth()
                .wakeCard(radius = 22.dp)
                .padding(vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            WText("아직 틀린 문제가 없어요", 12, color = WakeColors.Muted)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        wrongList.forEach { record ->
            val date = record.dateKey.split("-").let {
                if (it.size == 3) "${it[1].toIntOrNull() ?: 0}월 ${it[2].toIntOrNull() ?: 0}일" else ""
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .wakeCard(radius = 22.dp)
                    .padding(16.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(WakeColors.RedBg)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            WText("오답", 10, color = Color(0xFFD65A49), weight = FontWeight.Bold)
                        }
                        WText(record.category, 10, color = WakeColors.Muted, weight = FontWeight.Medium)
                    }
                    WText(date, 10, color = Color(0xFF9AA6A0))
                }
                WText(
                    record.problem, 18, weight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp, modifier = Modifier.padding(top = 16.dp)
                )
                Row(
                    Modifier
                        .padding(top = 16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WText("내 답 ", 12, color = WakeColors.Muted)
                    Text2(record.submitted, WakeColors.Red, struck = true)
                    WText("   정답 ", 12, color = WakeColors.Muted)
                    Text2(record.answer, WakeColors.Green, struck = false)
                }
            }
        }
    }
}

@Composable
private fun Text2(text: String, color: Color, struck: Boolean) {
    androidx.compose.material3.Text(
        text = text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold,
        textDecoration = if (struck) TextDecoration.LineThrough else null
    )
}
