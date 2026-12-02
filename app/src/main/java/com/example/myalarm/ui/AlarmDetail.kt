package com.example.myalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myalarm.AlarmItem
import com.example.myalarm.AlarmScheduler
import com.example.myalarm.Difficulty
import kotlin.math.roundToInt

/** 알람 한 개의 상세 설정 화면. 값을 바꿀 때마다 onChange 로 바로 저장된다. */
@Composable
fun AlarmDetail(
    alarm: AlarmItem,
    onChange: (AlarmItem) -> Unit,
    onAskDelete: () -> Unit
) {
    val context = LocalContext.current
    var label by remember(alarm.id) { mutableStateOf(alarm.label) }

    Spacer(Modifier.height(12.dp))

    HeroCard(color = WakeColors.Deep) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Pill(
                AlarmScheduler.formatDays(alarm.days),
                Color.White.copy(alpha = 0.1f), WakeColors.LightMint
            )
            IconBadge(
                IconName.Alarm, Color.White.copy(alpha = 0.1f), Color(0xFF7CE0B7),
                size = 40.dp, iconSize = 20.dp
            )
        }
        Row(
            Modifier.padding(top = 28.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WText(
                AlarmScheduler.timeText(alarm.hour, alarm.minute), 52,
                color = Color.White, weight = FontWeight.ExtraBold, letterSpacing = (-3).sp
            )
            WText(
                AlarmScheduler.periodText(alarm.hour), 14,
                color = WakeColors.LightMint, weight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        WText(
            alarm.label, 14, color = Color(0xFFD8EEE5), weight = FontWeight.Bold,
            modifier = Modifier.padding(top = 12.dp)
        )
    }

    // ---- 시간 ----
    var pickingTime by remember { mutableStateOf(false) }
    if (pickingTime) {
        WakeTimePickerDialog(alarm.hour, alarm.minute, onDismiss = { pickingTime = false }) { h, m ->
            onChange(alarm.copy(hour = h, minute = m))
        }
    }
    DetailCard {
        CardHeader(IconName.Clock, WakeColors.Mint, WakeColors.Green, "알람 울릴 시간", "시간을 누르면 바로 변경할 수 있어요")
        Box(
            Modifier
                .padding(top = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(WakeColors.Ivory)
                .border(1.dp, Color(0xFFE2DDD3), RoundedCornerShape(16.dp))
                .clickable { pickingTime = true }
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            WText(
                AlarmScheduler.formatAmPm(alarm.hour, alarm.minute), 30,
                color = WakeColors.Deep, weight = FontWeight.ExtraBold,
                letterSpacing = (-1.5).sp, align = TextAlign.Center
            )
        }

        WText("알람 이름", 12, weight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 20.dp))
        OutlinedTextField(
            value = label,
            onValueChange = {
                label = it.take(20)
                onChange(alarm.copy(label = label.ifBlank { "알람" }))
            },
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = fieldColors()
        )
    }

    // ---- 반복 요일 ----
    DetailCard {
        CardHeader(IconName.Calendar, WakeColors.IvoryMuted, WakeColors.Amber, "반복 요일", "울릴 요일을 골라주세요")
        Row(
            Modifier
                .padding(top = 20.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AlarmScheduler.DAY_ORDER.forEachIndexed { index, day ->
                val on = day in alarm.days
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (on) WakeColors.Mint else WakeColors.Ivory)
                        .border(
                            1.dp,
                            if (on) WakeColors.Green else WakeColors.Border,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            val days = if (on) alarm.days - day else alarm.days + day
                            // 요일이 하나도 없으면 알람이 울릴 수 없으니 최소 1개는 남긴다
                            if (days.isNotEmpty()) onChange(alarm.copy(days = days))
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    WText(
                        AlarmScheduler.DAY_LABELS[index], 13,
                        color = if (on) Color(0xFF117C59) else WakeColors.Subtle,
                        weight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }

    // ---- 볼륨 ----
    DetailCard {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CardHeader(IconName.Volume, WakeColors.IvoryMuted, WakeColors.Amber, "알람 볼륨", "기상하기 좋은 크기로 맞춰보세요")
            WText("${alarm.volume}%", 18, color = WakeColors.Green, weight = FontWeight.ExtraBold)
        }
        Slider(
            value = alarm.volume.toFloat(),
            onValueChange = { onChange(alarm.copy(volume = ((it / 5f).roundToInt() * 5).coerceIn(0, 100))) },
            valueRange = 0f..100f,
            steps = 19,
            modifier = Modifier.padding(top = 12.dp),
            colors = SliderDefaults.colors(
                thumbColor = WakeColors.Green,
                activeTrackColor = WakeColors.Green,
                inactiveTrackColor = Color(0xFFDCE5E0)
            )
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            WText("작게", 10, color = Color(0xFF9AA6A0), weight = FontWeight.SemiBold)
            WText("크게", 10, color = Color(0xFF9AA6A0), weight = FontWeight.SemiBold)
        }
    }

    // ---- 난이도 ----
    DetailCard {
        CardHeader(IconName.Target, WakeColors.Mint, WakeColors.Green, "문제 난이도", "알람을 끄기 위해 풀 문제를 선택해요")
        Row(
            Modifier
                .padding(top = 20.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Difficulty.entries.forEach { level ->
                val on = alarm.difficulty == level
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (on) WakeColors.Mint else WakeColors.Ivory)
                        .border(
                            1.dp,
                            if (on) WakeColors.Green else WakeColors.Border,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onChange(alarm.copy(difficulty = level)) }
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    WText(
                        level.label, 12, weight = FontWeight.ExtraBold,
                        color = if (on) Color(0xFF117C59) else WakeColors.Subtle
                    )
                    WText(
                        "${level.count}문제", 9, weight = FontWeight.SemiBold,
                        color = if (on) Color(0xFF117C59) else WakeColors.Subtle,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }

    // ---- 삭제 ----
    Column(
        Modifier
            .padding(top = 24.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFFFFF6F4))
            .border(1.dp, Color(0xFFF2D5D0), RoundedCornerShape(24.dp))
            .padding(20.dp)
    ) {
        WText("알람 삭제", 14, color = Color(0xFFB84E40), weight = FontWeight.ExtraBold)
        WText(
            "삭제하면 이 알람의 시간과 문제 설정을 되돌릴 수 없어요.", 11,
            color = Color(0xFF9D746E), lineHeight = 20.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
        Row(
            Modifier
                .padding(top = 16.dp)
                .bouncyClickable(onClick = onAskDelete)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.dp, Color(0xFFEDC7C0), RoundedCornerShape(16.dp))
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WIcon(IconName.Trash, 16.dp, WakeColors.RedDark)
            WText(
                "  이 알람 삭제하기", 12, color = WakeColors.RedDark, weight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun DetailCard(content: @Composable () -> Unit) {
    Spacer(Modifier.height(16.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .wakeCard(radius = 24.dp, border = WakeColors.Border)
            .padding(20.dp)
    ) {
        content()
    }
}

@Composable
private fun CardHeader(
    icon: IconName,
    badgeBg: Color,
    badgeTint: Color,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, badgeBg, badgeTint, size = 40.dp, iconSize = 19.dp)
        Column(Modifier.padding(start = 12.dp)) {
            WText(title, 14, weight = FontWeight.ExtraBold)
            WText(subtitle, 10, color = WakeColors.Muted, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = WakeColors.Green,
    unfocusedBorderColor = Color(0xFFDDD5C5),
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White
)
