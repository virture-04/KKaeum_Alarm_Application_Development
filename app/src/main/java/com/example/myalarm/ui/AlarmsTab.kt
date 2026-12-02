package com.example.myalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myalarm.AlarmItem
import com.example.myalarm.AlarmScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlarmsTab(
    state: AppState,
    onOpen: (Int) -> Unit,
    onAdd: () -> Unit,
    onToggle: (Int) -> Unit,
    onTest: (AlarmItem) -> Unit
) {
    // 켜져 있는 알람 중 가장 먼저 울릴 알람
    val next = state.alarms
        .filter { it.enabled }
        .mapNotNull { alarm ->
            AlarmScheduler.nextTrigger(alarm, state.now)?.let { alarm to it.timeInMillis }
        }
        .minByOrNull { it.second }

    Spacer(Modifier.height(12.dp))

    HeroCard(color = WakeColors.Green, radius = 30.dp) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Pill("다음 알람", Color.White.copy(alpha = 0.15f), Color(0xFFDCF6EB), size = 11)
            if (next != null) {
                WakeToggle(active = true, onToggle = { onToggle(next.first.id) })
            }
        }

        if (next != null) {
            val (alarm, millis) = next
            Row(
                Modifier.padding(top = 32.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WText(
                    AlarmScheduler.timeText(alarm.hour, alarm.minute), 58,
                    color = Color.White, weight = FontWeight.ExtraBold, letterSpacing = (-3).sp
                )
                WText(
                    AlarmScheduler.periodText(alarm.hour), 16,
                    color = Color(0xFFC8EFDF), weight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            val weekday = SimpleDateFormat("EEEE", Locale.KOREAN).apply {
                timeZone = AlarmScheduler.koreaTimeZone
            }.format(Date(millis))
            WText(
                "$weekday · ${alarm.label}", 14,
                color = Color(0xFFD8F5E9), weight = FontWeight.Medium,
                modifier = Modifier.padding(top = 12.dp)
            )

            Row(
                Modifier
                    .padding(top = 28.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xA6087C56))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        IconName.Book, Color.White.copy(alpha = 0.15f), Color.White,
                        size = 40.dp, iconSize = 19.dp, radius = 12.dp
                    )
                    Column(Modifier.padding(start = 12.dp)) {
                        WText("기상 미션", 12, color = Color(0xFFBFE8D8))
                        WText(
                            "수학 문제 ${alarm.difficulty.count}개", 14,
                            color = Color.White, weight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .clickable { onTest(alarm) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    WText("알람 테스트", 12, color = Color(0xFF0F7F59), weight = FontWeight.Bold)
                }
            }
        } else {
            WText(
                "켜져 있는 알람이 없어요", 24,
                color = Color.White, weight = FontWeight.ExtraBold,
                modifier = Modifier.padding(top = 32.dp)
            )
            WText(
                "아래에서 알람을 켜거나 새로 추가해 보세요.", 13,
                color = Color(0xFFD8F5E9),
                modifier = Modifier.padding(top = 10.dp, bottom = 8.dp)
            )
        }
    }

    Spacer(Modifier.height(28.dp))

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        SectionTitle(
            "나의 알람",
            "${state.alarms.count { it.enabled }}개가 켜져 있어요",
            Modifier.weight(1f)
        )
        Box(Modifier.clickable(onClick = onAdd)) {
            WText("+ 알람 추가", 12, color = WakeColors.Green, weight = FontWeight.Bold)
        }
    }

    Spacer(Modifier.height(16.dp))

    if (state.alarms.isEmpty()) {
        Box(
            Modifier
                .fillMaxWidth()
                .wakeCard()
                .padding(vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            WText("아직 알람이 없어요. 알람을 추가해 보세요.", 13, color = WakeColors.Muted, align = TextAlign.Center)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.alarms.sortedWith(compareBy({ it.hour }, { it.minute })).forEach { alarm ->
            AlarmRow(alarm, onOpen = { onOpen(alarm.id) }, onToggle = { onToggle(alarm.id) })
        }
    }
}

@Composable
private fun AlarmRow(alarm: AlarmItem, onOpen: () -> Unit, onToggle: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .alpha(if (alarm.enabled) 1f else 0.55f)
            .wakeCard(border = if (alarm.enabled) Color(0xFFE2EBE6) else Color(0xFFEDF0EE))
            .clickable(onClick = onOpen)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WText(
                        AlarmScheduler.timeText(alarm.hour, alarm.minute), 27,
                        weight = FontWeight.ExtraBold, letterSpacing = (-1.2).sp
                    )
                    WText(
                        AlarmScheduler.periodText(alarm.hour), 11,
                        color = Color(0xFF829089), weight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                WText(
                    alarm.label, 12, color = WakeColors.Subtle,
                    weight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp)
                )
            }
            WakeToggle(active = alarm.enabled, onToggle = onToggle)
        }

        HorizontalDividerSoft()

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Chip(AlarmScheduler.formatDays(alarm.days))
            Row(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(WakeColors.MintSoft)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WIcon(IconName.Book, 12.dp, Color(0xFF8B9892))
                WText(alarm.difficulty.summary, 10, color = Color(0xFF8B9892), weight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun HorizontalDividerSoft() {
    Box(
        Modifier
            .padding(vertical = 12.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(WakeColors.Divider)
    )
}

@Composable
private fun Chip(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(WakeColors.MintSoft)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        WText(text, 10, color = Color(0xFF8B9892), weight = FontWeight.SemiBold)
    }
}
