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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsTab(
    state: AppState,
    onOpenPanel: (SettingsPanel) -> Unit
) {
    Spacer(Modifier.height(12.dp))

    HeroCard(color = WakeColors.Deep) {
        IconBadge(IconName.Settings, Color.White.copy(alpha = 0.1f), Color(0xFF7CE0B7), size = 44.dp, iconSize = 22.dp)
        WText(
            "깨움을 내 생활에\n더 잘 맞춰보세요", 24,
            color = Color.White, weight = FontWeight.ExtraBold,
            letterSpacing = (-1).sp, modifier = Modifier.padding(top = 24.dp)
        )
        WText(
            "알람과 문제를 한곳에서 연결하고 정리할 수 있어요.", 12,
            color = WakeColors.LightMint, lineHeight = 20.sp,
            modifier = Modifier.padding(top = 12.dp)
        )
    }

    Spacer(Modifier.height(28.dp))
    SectionTitle("연결 및 관리", "필요한 설정을 선택해 주세요")
    Spacer(Modifier.height(16.dp))

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingRow(
            IconName.Clock, WakeColors.Mint, WakeColors.Green,
            "알람 권한 점검",
            "정확한 알람 · 알림 · 잠금 화면 표시 상태를 확인해요"
        ) { onOpenPanel(SettingsPanel.Permissions) }

        SettingRow(
            IconName.Alarm, WakeColors.IvoryMuted, WakeColors.Amber,
            "알람 그룹으로 묶기",
            if (state.groups.isNotEmpty()) "${state.groups.size}개 그룹을 사용 중이에요"
            else "평일·주말 알람을 함께 관리해요"
        ) { onOpenPanel(SettingsPanel.Groups) }

        SettingRow(
            IconName.Book, WakeColors.BlueBg, WakeColors.Blue,
            "저장된 문제 모아보기",
            "사진으로 등록한 문제 ${state.questions.size}개 · 틀렸던 문제 ${state.wrongProblems().size}개"
        ) { onOpenPanel(SettingsPanel.Problems) }
    }

    if (state.groups.isNotEmpty()) {
        Spacer(Modifier.height(28.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            SectionTitle("나의 알람 그룹", "켜고 끄면 묶인 알람이 함께 바뀌어요", Modifier.weight(1f))
            Box(Modifier.bouncyClickable { onOpenPanel(SettingsPanel.Groups) }) {
                WText("+ 그룹 추가", 12, color = WakeColors.Green, weight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            state.groups.forEach { group ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .wakeCard(radius = 22.dp, border = WakeColors.Border)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        WText(group.name, 14, weight = FontWeight.ExtraBold)
                        WText(
                            "${group.alarmIds.size}개 알람", 10,
                            color = WakeColors.Muted, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    WakeToggle(
                        active = state.isGroupEnabled(group),
                        onToggle = { state.setGroupEnabled(group, !state.isGroupEnabled(group)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingRow(
    icon: IconName,
    bg: Color,
    tint: Color,
    title: String,
    detail: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .bouncyClickable(pressedScale = 0.97f, onClick = onClick)
            .fillMaxWidth()
            .wakeCard(radius = 22.dp, border = WakeColors.Border)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, bg, tint, size = 48.dp, iconSize = 21.dp)
        Column(
            Modifier
                .weight(1f)
                .padding(start = 16.dp)
        ) {
            WText(title, 14, weight = FontWeight.ExtraBold)
            WText(detail, 10, color = WakeColors.Muted, modifier = Modifier.padding(top = 4.dp))
        }
        WIcon(IconName.Chevron, 17.dp, Color(0xFF9AA6A0))
    }
}
