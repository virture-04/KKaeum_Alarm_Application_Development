package com.example.myalarm.ui

import androidx.compose.ui.draw.alpha
import com.example.myalarm.data.Question
import com.example.myalarm.uploadBlockReason
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import com.example.myalarm.AlarmItem
import com.example.myalarm.AlarmScheduler
import com.example.myalarm.Difficulty
import com.example.myalarm.ocr.QuestionImporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

// ============================================================
// 공통: 아래에서 올라오는 시트, 큰 버튼
// ============================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WakeSheet(
    eyebrow: String,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = WakeColors.Ivory
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 24.dp)
        ) {
            WText(eyebrow, 11, color = WakeColors.Green, weight = FontWeight.Bold, letterSpacing = 1.2.sp)
            WText(
                title, 22, weight = FontWeight.ExtraBold,
                letterSpacing = (-0.8).sp, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp)
            )
            content()
        }
    }
}

@Composable
private fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = WakeColors.Green
) {
    Box(
        modifier
            .bouncyClickable(enabled = enabled, onClick = onClick)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) color else Color(0xFFCFD8D3))
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        WText(text, 14, color = Color.White, weight = FontWeight.ExtraBold)
    }
}

@Composable
private fun SmallButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .bouncyClickable(onClick = onClick)
            .clip(RoundedCornerShape(12.dp))
            .background(WakeColors.Mint)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        WText(text, 12, color = WakeColors.GreenDark, weight = FontWeight.Bold)
    }
}

// ============================================================
// 알림창 (종 아이콘)
// ============================================================

@Composable
fun NotificationDialog(state: AppState, onDismiss: () -> Unit) {
    val upcoming = state.alarms
        .filter { it.enabled }
        .mapNotNull { alarm ->
            AlarmScheduler.nextTrigger(alarm, state.now)?.let { alarm to it.timeInMillis }
        }
        .filter { it.second - state.now <= 24L * 60 * 60 * 1000 }
        .sortedBy { it.second }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier
                .padding(20.dp)
                .popIn()
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WText("알림", 18, weight = FontWeight.ExtraBold)
                Box(Modifier.bouncyClickable(onClick = onDismiss)) {
                    WIcon(IconName.Close, 20.dp, Color(0xFF7E7987))
                }
            }

            WText(
                "24시간 안에 울릴 알람", 12, color = WakeColors.Muted,
                weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 20.dp, bottom = 10.dp)
            )
            if (upcoming.isEmpty()) {
                WText("24시간 안에 울릴 알람이 없어요", 13, color = WakeColors.Subtle)
            }
            upcoming.forEach { (alarm, millis) ->
                val minutes = ((millis - state.now) / 60000).toInt().coerceAtLeast(1)
                val remain = if (minutes >= 60) "${minutes / 60}시간 ${minutes % 60}분 후" else "${minutes}분 후"
                Row(
                    Modifier
                        .padding(bottom = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(WakeColors.MintSoft)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconBadge(IconName.Alarm, WakeColors.Mint, WakeColors.Green, size = 40.dp, iconSize = 19.dp, radius = 12.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 12.dp)
                    ) {
                        WText(
                            "${AlarmScheduler.formatAmPm(alarm.hour, alarm.minute)} · ${alarm.label}", 13,
                            weight = FontWeight.ExtraBold
                        )
                        WText(remain, 11, color = WakeColors.Subtle, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }

            WText(
                "공유된 문제", 12, color = WakeColors.Muted,
                weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 10.dp)
            )
            if (state.sharedProblems.isEmpty()) {
                WText("아직 공유된 문제가 없어요", 13, color = WakeColors.Subtle)
            }
            state.sharedProblems.forEach { shared ->
                Column(
                    Modifier
                        .padding(bottom = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(WakeColors.IvoryMuted)
                        .padding(14.dp)
                ) {
                    WText(
                        "${shared.authorName} · ${shared.category} · ${shared.difficulty}", 10,
                        color = WakeColors.Green, weight = FontWeight.Bold
                    )
                    WText(
                        shared.problem, 14, weight = FontWeight.ExtraBold,
                        lineHeight = 22.sp, modifier = Modifier.padding(top = 6.dp)
                    )
                    if (shared.sharedAt.isNotEmpty()) {
                        WText(shared.sharedAt, 10, color = WakeColors.Muted, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

// ============================================================
// 알람 추가 / 삭제 확인
// ============================================================

@Composable
fun AddAlarmDialog(
    nextId: Int,
    onDismiss: () -> Unit,
    onSave: (AlarmItem) -> Unit
) {
    val context = LocalContext.current
    var hour by remember { mutableStateOf(7) }
    var minute by remember { mutableStateOf(0) }
    var label by remember { mutableStateOf("") }
    var days by remember { mutableStateOf(AlarmScheduler.DAY_ORDER.toSet()) }
    var difficulty by remember { mutableStateOf(Difficulty.NORMAL) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier
                .padding(20.dp)
                .popIn()
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White)
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            WText("새 알람", 20, weight = FontWeight.ExtraBold)

            var pickingTime by remember { mutableStateOf(false) }
            if (pickingTime) {
                WakeTimePickerDialog(hour, minute, onDismiss = { pickingTime = false }) { h, m ->
                    hour = h; minute = m
                }
            }

            Box(
                Modifier
                    .padding(top = 20.dp)
                    .bouncyClickable { pickingTime = true }
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(WakeColors.Ivory)
                    .border(1.dp, Color(0xFFE2DDD3), RoundedCornerShape(16.dp))
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                WText(
                    AlarmScheduler.formatAmPm(hour, minute), 28,
                    color = WakeColors.Deep, weight = FontWeight.ExtraBold, letterSpacing = (-1.5).sp
                )
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(20) },
                modifier = Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth(),
                singleLine = true,
                placeholder = { WText("알람 이름 (예: 상쾌한 아침)", 13, color = WakeColors.Muted) },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors()
            )

            Row(
                Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AlarmScheduler.DAY_ORDER.forEachIndexed { index, day ->
                    val on = day in days
                    Box(
                        Modifier
                            .bouncyClickable {
                                val updated = if (on) days - day else days + day
                                if (updated.isNotEmpty()) days = updated
                            }
                            .boing(on, peak = 1.1f)
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) WakeColors.Mint else WakeColors.Ivory)
                            .border(1.dp, if (on) WakeColors.Green else WakeColors.Border, RoundedCornerShape(12.dp))
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        WText(
                            AlarmScheduler.DAY_LABELS[index], 12, weight = FontWeight.ExtraBold,
                            color = if (on) Color(0xFF117C59) else WakeColors.Subtle
                        )
                    }
                }
            }

            Row(
                Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Difficulty.entries.forEach { level ->
                    val on = difficulty == level
                    Box(
                        Modifier
                            .bouncyClickable { difficulty = level }
                            .boing(on, peak = 1.08f)
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) WakeColors.Mint else WakeColors.Ivory)
                            .border(1.dp, if (on) WakeColors.Green else WakeColors.Border, RoundedCornerShape(12.dp))
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        WText(
                            level.summary, 11, weight = FontWeight.ExtraBold,
                            color = if (on) Color(0xFF117C59) else WakeColors.Subtle
                        )
                    }
                }
            }

            Row(
                Modifier
                    .padding(top = 24.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier
                        .bouncyClickable(onClick = onDismiss)
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFF1F0F4))
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center
                ) {
                    WText("취소", 14, color = Color(0xFF6F6A78), weight = FontWeight.ExtraBold)
                }
                BigButton(
                    text = "저장",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onSave(
                            AlarmItem(
                                id = nextId,
                                hour = hour,
                                minute = minute,
                                enabled = true,
                                days = days,
                                label = label.trim().ifBlank { "알람" },
                                difficulty = difficulty,
                                volume = 70
                            )
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun DeleteAlarmDialog(alarm: AlarmItem, onCancel: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier
                .popIn()
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White)
                .padding(24.dp)
        ) {
            WText("알람을 삭제할까요?", 18, weight = FontWeight.ExtraBold)
            WText(
                "${AlarmScheduler.formatAmPm(alarm.hour, alarm.minute)} · ${AlarmScheduler.displayName(alarm.label)}이 사라져요.", 13,
                color = WakeColors.Subtle, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp)
            )
            Row(
                Modifier
                    .padding(top = 24.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier
                        .bouncyClickable(onClick = onCancel)
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFF1F0F4))
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    WText("취소", 14, color = Color(0xFF6F6A78), weight = FontWeight.ExtraBold)
                }
                BigButton("삭제", onConfirm, Modifier.weight(1f), color = WakeColors.Red)
            }
        }
    }
}

// ============================================================
// 설정 탭의 시트들
// ============================================================

@Composable
fun SettingsSheet(panel: SettingsPanel, state: AppState, onDismiss: () -> Unit) {
    when (panel) {
        SettingsPanel.Permissions -> WakeSheet("PERMISSIONS", "알람 권한 점검", onDismiss) {
            PermissionsPanel(state)
        }

        SettingsPanel.Groups -> WakeSheet("ALARM GROUP", "알람 그룹으로 묶기", onDismiss) {
            GroupsPanel(state, onDismiss)
        }

        SettingsPanel.Problems -> WakeSheet("SAVED PROBLEMS", "저장된 문제 모아보기", onDismiss) {
            SavedProblemsPanel(state)
        }

        SettingsPanel.Upload -> WakeSheet("SHARE TO SERVER", "서버에 올릴 문제 고르기", onDismiss) {
            UploadPanel(state, onDismiss)
        }

        SettingsPanel.Shared -> WakeSheet("SHARED PROBLEMS", "공유된 문제 모두 보기", onDismiss) {
            SharedProblemsPanel(state)
        }
    }
}

/** 서버(공유 문제)의 문제를 전부 보여 주는 화면. 여기서도 "내 문제로 저장"할 수 있다. */
@Composable
private fun SharedProblemsPanel(state: AppState) {
    if (state.sharedProblems.isEmpty()) {
        WText(
            if (state.sharedLoadFailed) "공유 문제를 불러오지 못했어요. 인터넷 연결을 확인해 주세요."
            else "아직 공유된 문제가 없어요.",
            13, color = WakeColors.Subtle, lineHeight = 22.sp
        )
        return
    }
    WText(
        "최신순 · 전체 ${state.sharedProblems.size}개", 12, color = WakeColors.Muted,
        weight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 12.dp)
    )
    state.sharedProblems.forEach { shared ->
        SharedProblemCard(
            shared = shared,
            isAlreadySaved = state.questions.any { it.questionText == shared.problem },
            onImport = { state.importSharedProblem(shared) },
            modifier = Modifier.padding(bottom = 12.dp)
        )
    }
}

/**
 * 내가 저장한 문제를 골라 서버(공유 문제)에 한꺼번에 올리는 화면.
 * 정상 등록된 문제(문제 + 보기 + 정답 + 해설)만 고를 수 있고, 이미 서버에 있는 문제는 표시해 준다.
 */
@Composable
private fun UploadPanel(state: AppState, onDismiss: () -> Unit) {
    // 고를 수 있는 문제: 올릴 수 없는 이유가 없는 것
    val ready = state.questions.filter { it.uploadBlockReason() == null }
    val notReady = state.questions.filter { it.uploadBlockReason() != null }
    // 처음에는 아직 서버에 없는 문제만 골라 둔다
    var selected by remember { mutableStateOf(ready.filter { !state.isOnServer(it) }.map { it.id }.toSet()) }
    var uploading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }

    if (state.questions.isEmpty()) {
        WText("아직 저장된 문제가 없어요. 카메라로 문제를 먼저 등록해 주세요.", 13, color = WakeColors.Subtle, lineHeight = 22.sp)
        return
    }

    WText(
        "정답과 해설까지 등록된 문제만 올릴 수 있어요.\n이미 서버에 있는 문제를 다시 올리면 최신 내용으로 바뀌어요.",
        12, color = WakeColors.Subtle, lineHeight = 19.sp
    )

    // 올리기 버튼은 목록 위에 둔다 (문제가 많아도 바로 누를 수 있게)
    result?.let {
        WText(
            it, 13, color = if (it.contains("실패")) WakeColors.RedDark else WakeColors.GreenDark,
            weight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp)
        )
    }

    BigButton(
        text = when {
            uploading -> "올리는 중..."
            selected.isEmpty() -> "올릴 문제를 골라 주세요"
            else -> "${selected.size}개 서버에 올리기"
        },
        onClick = {
            uploading = true
            result = null
            val targets = ready.filter { it.id in selected }
            state.uploadQuestions(targets) { ok, failed ->
                uploading = false
                result = if (failed == 0) "${ok}개를 서버에 올렸어요!"
                else "${ok}개 성공, ${failed}개 실패했어요. 인터넷 연결을 확인하고 다시 시도해 주세요."
                if (failed == 0) selected = emptySet()
            }
        },
        enabled = !uploading && selected.isNotEmpty(),
        modifier = Modifier.padding(top = 16.dp)
    )

    if (ready.isNotEmpty()) {
        Row(
            Modifier
                .padding(top = 16.dp, bottom = 10.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WText("올릴 수 있는 문제 ${ready.size}개", 12, color = WakeColors.Muted, weight = FontWeight.SemiBold)
            val allOn = selected.size == ready.size
            WText(
                if (allOn) "모두 해제" else "모두 선택", 12, color = WakeColors.GreenDark, weight = FontWeight.Bold,
                modifier = Modifier.bouncyClickable(enabled = !uploading) {
                    selected = if (allOn) emptySet() else ready.map { it.id }.toSet()
                }
            )
        }
        ready.forEach { q ->
            UploadRow(
                question = q,
                checked = q.id in selected,
                enabled = !uploading,
                badge = if (state.isOnServer(q)) "서버에 있음" else null,
                onToggle = {
                    selected = if (q.id in selected) selected - q.id else selected + q.id
                }
            )
        }
    }

    if (notReady.isNotEmpty()) {
        WText(
            "아직 올릴 수 없는 문제 ${notReady.size}개", 12, color = WakeColors.Muted,
            weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 10.dp)
        )
        notReady.forEach { q ->
            UploadRow(question = q, checked = false, enabled = false, badge = q.uploadBlockReason(), onToggle = {})
        }
    }

}

@Composable
private fun UploadRow(
    question: Question,
    checked: Boolean,
    enabled: Boolean,
    badge: String?,
    onToggle: () -> Unit
) {
    Row(
        Modifier
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (checked) WakeColors.Mint else Color.White)
            .border(1.dp, if (checked) WakeColors.Green else WakeColors.Border, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onToggle)
            .alpha(if (enabled || checked) 1f else 0.6f)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 체크 상자
        Box(
            Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (checked) WakeColors.Green else Color.White)
                .border(1.5.dp, if (checked) WakeColors.Green else WakeColors.Border, RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) WIcon(IconName.Check, 14.dp, Color.White)
        }
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            WText(question.questionText, 13, weight = FontWeight.Bold, lineHeight = 19.sp)
            Row(
                Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (question.correctAnswer.isNotBlank()) {
                    WText("정답 ${question.correctAnswer}", 11, color = WakeColors.GreenDark, weight = FontWeight.SemiBold)
                }
                if (badge != null) {
                    Pill(badge, WakeColors.IvoryMuted, WakeColors.Amber)
                }
            }
        }
    }
}

private fun openSettings(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        // 기기에서 해당 설정 화면을 못 열면 앱 정보 화면으로 대신 보낸다
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        )
    }
}

@Composable
private fun PermissionsPanel(state: AppState) {
    val context = LocalContext.current
    val tick = state.resumeTick // 설정에서 돌아오면 값이 바뀌어 아래를 다시 확인한다

    val exactOk = remember(tick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
    }
    val notificationOk = remember(tick) {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val fullScreenOk = remember(tick) {
        Build.VERSION.SDK_INT < 34 ||
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .canUseFullScreenIntent()
    }

    WText(
        "알람이 제시간에 울리고, 잠금 화면에서도 문제 화면이 뜨려면 아래 세 가지가 모두 켜져 있어야 해요.", 12,
        color = WakeColors.Subtle, lineHeight = 20.sp
    )
    Spacer(Modifier.height(16.dp))

    PermissionRow("정확한 알람", "정해진 시각에 정확히 울려요", exactOk) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            openSettings(
                context,
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
            )
        }
    }
    PermissionRow("알림 표시", "알람 알림과 소리를 보여줘요", notificationOk) {
        openSettings(
            context,
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    }
    PermissionRow("잠금 화면에 표시", "잠금 화면 위에 문제 화면을 바로 띄워요", fullScreenOk) {
        if (Build.VERSION.SDK_INT >= 34) {
            openSettings(
                context,
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
            )
        }
    }
}

@Composable
private fun PermissionRow(title: String, detail: String, ok: Boolean, onFix: () -> Unit) {
    Row(
        Modifier
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .wakeCard(radius = 18.dp, border = WakeColors.Border)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(
            if (ok) IconName.Check else IconName.Close,
            if (ok) WakeColors.Mint else WakeColors.RedBg,
            if (ok) WakeColors.Green else WakeColors.RedDark,
            size = 40.dp, iconSize = 19.dp, radius = 12.dp
        )
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            WText(title, 14, weight = FontWeight.ExtraBold)
            WText(detail, 10, color = WakeColors.Muted, modifier = Modifier.padding(top = 3.dp))
        }
        if (ok) {
            WText("허용됨", 11, color = WakeColors.Green, weight = FontWeight.Bold)
        } else {
            SmallButton("설정 열기", onFix)
        }
    }
}

@Composable
private fun GroupsPanel(state: AppState, onDone: () -> Unit) {
    var name by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<Int>() }

    WText(
        "함께 켜고 끌 알람을 골라 그룹을 만들어요. 예) 평일 출근, 주말 늦잠", 12,
        color = WakeColors.Subtle, lineHeight = 20.sp
    )

    OutlinedTextField(
        value = name,
        onValueChange = { name = it.take(20) },
        modifier = Modifier
            .padding(top = 16.dp)
            .fillMaxWidth(),
        singleLine = true,
        placeholder = { WText("그룹 이름", 13, color = WakeColors.Muted) },
        shape = RoundedCornerShape(16.dp),
        colors = fieldColors()
    )

    Column(Modifier.padding(top = 12.dp)) {
        if (state.alarms.isEmpty()) {
            WText("먼저 알람을 추가해 주세요", 13, color = WakeColors.Subtle)
        }
        state.alarms.sortedWith(compareBy({ it.hour }, { it.minute })).forEach { alarm ->
            val checked = alarm.id in selected
            Row(
                Modifier
                    .bouncyClickable { if (checked) selected.remove(alarm.id) else selected.add(alarm.id) }
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { if (checked) selected.remove(alarm.id) else selected.add(alarm.id) },
                    colors = CheckboxDefaults.colors(checkedColor = WakeColors.Green)
                )
                WText(
                    "${AlarmScheduler.formatAmPm(alarm.hour, alarm.minute)} · ${alarm.label}", 13,
                    weight = FontWeight.SemiBold
                )
            }
        }
    }

    BigButton(
        text = "그룹 만들기",
        enabled = name.isNotBlank() && selected.isNotEmpty(),
        modifier = Modifier.padding(top = 16.dp),
        onClick = {
            state.addGroup(name.trim(), selected.toList())
            onDone()
        }
    )

    if (state.groups.isNotEmpty()) {
        WText(
            "만들어 둔 그룹", 12, color = WakeColors.Muted,
            weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
        )
        state.groups.forEach { group ->
            WText(
                "${group.name} · ${group.alarmIds.size}개 알람", 13,
                weight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun SavedProblemsPanel(state: AppState) {
    val wrong = state.wrongProblems()

    if (state.questions.isEmpty() && wrong.isEmpty()) {
        WText(
            "아직 저장된 문제가 없어요. 카메라로 문제를 등록하거나, 연습 중 틀린 문제가 여기에 모여요.", 13,
            color = WakeColors.Subtle, lineHeight = 22.sp
        )
    }

    if (state.questions.isNotEmpty()) {
        WText(
            "내가 저장한 문제 ${state.questions.size}개", 12, color = WakeColors.Muted,
            weight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 10.dp)
        )
        state.questions.forEach { question ->
            QuestionCard(
                question = question,
                onSetAnswer = { state.setQuestionAnswer(question.id, it) },
                onDelete = { state.deleteQuestion(question.id) },
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }
    }

    if (wrong.isNotEmpty()) {
        WText(
            "틀렸던 영어 문제", 12, color = WakeColors.Muted,
            weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 10.dp)
        )
        wrong.forEach { problem ->
            Column(
                Modifier
                    .padding(bottom = 10.dp)
                    .fillMaxWidth()
                    .wakeCard(radius = 18.dp, border = WakeColors.Border)
                    .padding(16.dp)
            ) {
                WText("틀렸던 문제", 10, color = WakeColors.RedDark, weight = FontWeight.Bold)
                WText(
                    problem, 15, weight = FontWeight.ExtraBold,
                    lineHeight = 24.sp, modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

// ============================================================
// 카메라(사진)로 문제 등록: 사진 -> 글자 인식(OCR) -> 문제/보기 분리 -> DB 저장
// ============================================================

@Composable
fun ScannerSheet(state: AppState, onDismiss: () -> Unit, onOpenProblems: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // OCR + 파서 + DB 저장을 한 번에 해 주는 도구. 시트가 닫히면 정리한다.
    val importer = remember { QuestionImporter(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { importer.close() } }

    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<QuestionImporter.Result?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    fun runImport(uris: List<Uri>) {
        if (uris.isEmpty() || running) return
        running = true
        result = null
        progress = "문제 등록 중..."

        scope.launch {
            try {
                val imported = importer.importFromUris(uris) { done, total ->
                    progress = "문제 등록 중... $done / $total"
                }
                result = imported
                state.reloadQuestions()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                result = QuestionImporter.Result(0, listOf(e.message ?: "알 수 없는 오류"))
            } finally {
                running = false
            }
        }
    }

    val pickImages = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> runImport(uris) }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri
        if (success && uri != null) runImport(listOf(uri))
    }

    fun launchCamera() {
        // 찍은 사진은 캐시 폴더의 임시 파일에 저장된다 (file_paths.xml 의 camera 폴더)
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File.createTempFile("capture_", ".jpg", dir)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraUri = uri
        takePicture.launch(uri)
    }

    WakeSheet("CAMERA", "카메라로 문제 등록", onDismiss) {
        WText(
            "영어 듣기(Part 2) 문제집 페이지를 찍으면 문제와 보기(A/B/C)를 나눠서 저장해요. " +
                    "해설이 함께 찍혀 있으면 정답도 자동으로 채워져요.", 12,
            color = WakeColors.Subtle, lineHeight = 20.sp
        )

        Row(
            Modifier
                .padding(top = 16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BigButton("사진 찍기", { launchCamera() }, Modifier.weight(1f), enabled = !running)
            BigButton(
                "앨범에서 선택", { pickImages.launch(arrayOf("image/*")) },
                Modifier.weight(1f), enabled = !running, color = WakeColors.Deep
            )
        }

        if (running) {
            Row(
                Modifier
                    .padding(top = 20.dp)
                    .riseIn()
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(WakeColors.MintSoft)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = WakeColors.Green,
                    strokeWidth = 3.dp
                )
                WText(progress, 13, weight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
            }
        }

        result?.let { done ->
            Column(
                Modifier
                    .padding(top = 20.dp)
                    .popIn()
                    .fillMaxWidth()
                    .wakeCard(radius = 18.dp, border = WakeColors.Border)
                    .padding(16.dp)
            ) {
                WText("등록 결과", 14, weight = FontWeight.ExtraBold)
                WText(
                    "새로 저장된 문제 ${done.saved}개", 13, color = WakeColors.GreenDark,
                    weight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .riseIn(delayMillis = 150)
                        .boing(done.saved > 0, peak = 1.12f, skipInitial = false)
                )
                if (done.rawLineCount > 0) {
                    WText(
                        "OCR 글자 인식 결과: ${done.rawLineCount}줄 텍스트 감지 완료", 11,
                        color = WakeColors.Green, weight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                WText(
                    "읽지 못한 사진 ${done.failed.size}장 · 문제로 만들지 못한 것 ${done.skipped.size}개", 11,
                    color = WakeColors.Subtle, modifier = Modifier.padding(top = 4.dp)
                )
                if (done.saved == 0) {
                    WText(
                        "팁: 글자가 어둡거나 흐릿하게 촬영되면 인식이 어려울 수 있습니다. 문제 번호(예: 1.)와 글자가 잘 보이도록 수평으로 밝게 촬영해 주세요.", 11,
                        color = WakeColors.Subtle, lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                (done.failed + done.skipped).take(5).forEach { reason ->
                    WText(
                        "· $reason", 10, color = WakeColors.RedDark,
                        lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (done.saved > 0) {
                    BigButton(
                        "저장된 문제 보기", { onOpenProblems() },
                        Modifier.padding(top = 14.dp)
                    )
                }
            }
        }
    }
}
