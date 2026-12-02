package com.example.myalarm.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import com.example.myalarm.Problem
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myalarm.AlarmItem
import com.example.myalarm.AlarmRing
import com.example.myalarm.AppStore
import com.example.myalarm.Difficulty
import com.example.myalarm.ProblemGenerator
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SettingsPanel { Permissions, Groups, Problems, Upload, Shared }

/** 문제 연습 설정 (문제 탭에서 시작) */
data class PracticeConfig(
    val title: String,
    val difficulty: Difficulty,
    val count: Int,
    val customProblems: List<Problem>? = null,
    /** true 면 알람처럼 소리로 읽어 주는 듣기 연습 화면으로 푼다 (랜덤 문제) */
    val listening: Boolean = false
)

/** 정확한 알람 권한이 없으면 설정 화면으로 보내고 false 를 돌려준다. */
fun ensureExactAlarmPermission(context: Context): Boolean {
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
        Toast.makeText(context, "정확한 알람 권한을 허용해 주세요.", Toast.LENGTH_LONG).show()
        context.startActivity(
            Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${context.packageName}")
            )
        )
        return false
    }
    return true
}

@Composable
fun WakeApp(state: AppState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pagerState = rememberPagerState(initialPage = 0) { 4 }
    val currentTab = pagerState.currentPage

    var selectedId by rememberSaveable { mutableStateOf<Int?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf<SettingsPanel?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var practice by remember { mutableStateOf<PracticeConfig?>(null) }

    val selected = state.alarms.firstOrNull { it.id == selectedId }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            state.tick()
        }
    }

    BackHandler(enabled = practice != null) { practice = null }
    BackHandler(enabled = practice == null && selected != null) { selectedId = null }
    BackHandler(enabled = practice == null && selected == null && currentTab != 0) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }

    /** 시간·이름·요일 같은 설정 변경 (저장 + 알람 다시 예약) */
    fun change(alarm: AlarmItem) {
        state.update(alarm)
    }

    /** 알람 켜기/끄기. 켤 때만 알람 권한을 확인한다 */
    fun toggleAlarm(id: Int) {
        state.toggle(id)
        if (state.alarms.firstOrNull { it.id == id }?.enabled == true) {
            ensureExactAlarmPermission(context)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(WakeColors.Ivory)
    ) {
        Column(Modifier.fillMaxSize()) {
            Header(
                tab = currentTab,
                selected = selected,
                hasNotice = state.alarms.any { it.enabled } || state.sharedProblems.isNotEmpty(),
                now = state.now,
                onBack = { selectedId = null },
                onToggleSelected = { selected?.let { toggleAlarm(it.id) } },
                onBell = { showNotifications = true }
            )

            Box(Modifier.weight(1f)) {
                if (selected != null) {
                    val scroll = rememberScrollState()
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .padding(horizontal = 20.dp)
                            .navigationBarsPadding()
                            .padding(bottom = 24.dp)
                    ) {
                        AlarmDetail(
                            alarm = selected,
                            onChange = { change(it) },
                            onAskDelete = { showDelete = true }
                        )
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val scroll = rememberScrollState()
                        Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(scroll)
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 24.dp)
                        ) {
                            when (page) {
                                0 -> AlarmsTab(
                                    state = state,
                                    onOpen = { selectedId = it },
                                    onAdd = { showAdd = true },
                                    onToggle = { toggleAlarm(it) },
                                    onToggleAll = { on ->
                                        state.setAllEnabled(on)
                                        if (on) ensureExactAlarmPermission(context)
                                    }
                                )

                                1 -> ProblemsTab(
                                    state = state,
                                    onOpenSaved = { panel = SettingsPanel.Problems },
                                    onOpenUpload = { panel = SettingsPanel.Upload },
                                    onOpenShared = { panel = SettingsPanel.Shared },
                                    onPractice = { practice = it }
                                )

                                2 -> HistoryTab(state)

                                3 -> SettingsTab(
                                    state = state,
                                    onOpenPanel = { panel = it }
                                )
                            }
                        }
                    }
                }
            }

            if (selected == null) {
                BottomNav(
                    tab = currentTab,
                    onTab = { target ->
                        scope.launch { pagerState.animateScrollToPage(target) }
                    },
                    onCamera = { showScanner = true }
                )
            }
        }

        // ---------- 팝업들 ----------
        if (showNotifications) {
            NotificationDialog(state = state, onDismiss = { showNotifications = false })
        }

        if (showAdd) {
            AddAlarmDialog(
                nextId = state.nextId(),
                onDismiss = { showAdd = false },
                onSave = { alarm ->
                    state.add(alarm)
                    ensureExactAlarmPermission(context)
                    showAdd = false
                }
            )
        }

        if (showDelete && selected != null) {
            DeleteAlarmDialog(
                alarm = selected,
                onCancel = { showDelete = false },
                onConfirm = {
                    state.delete(selected.id)
                    showDelete = false
                    selectedId = null
                }
            )
        }

        panel?.let { current ->
            SettingsSheet(panel = current, state = state, onDismiss = { panel = null })
        }

        if (showScanner) {
            ScannerSheet(
                state = state,
                onDismiss = { showScanner = false },
                onOpenProblems = {
                    showScanner = false
                    scope.launch { pagerState.animateScrollToPage(1) }
                }
            )
        }

        practice?.takeIf { it.listening }?.let { config ->
            ListeningPracticeScreen(
                problems = config.customProblems.orEmpty(),
                onClose = {
                    practice = null
                    state.reload()
                }
            )
        }

        practice?.takeIf { !it.listening }?.let { config ->
            val problems = remember(config, state.questions.size) {
                config.customProblems
                    ?: ProblemGenerator.savedProblems(state.questions, config.count)
            }
            ChallengeScreen(
                ringing = false,
                heading = "WARM UP",
                title = config.title,
                subtitle = null,
                problems = problems,
                onClose = { practice = null },
                onProblemDone = { problem, firstWrong ->
                    AppStore.recordProblemResult(context.applicationContext, problem, firstWrong)
                },
                onFinished = {
                    practice = null
                    state.reload()
                }
            )
        }

        // ---------- 알람 문제 창 (메인 화면 위에 가장 위로 뜬다) ----------
        state.ringingAlarmId?.let { alarmId ->
            AlarmRingOverlay(
                alarmId = alarmId,
                onDone = {
                    state.ringingAlarmId = null
                    (context as? android.app.Activity)?.let { activity ->
                        // 화면이 다시 만들어져도 문제 창이 또 뜨지 않게 표시를 지운다
                        activity.intent?.removeExtra(AlarmRing.EXTRA_ALARM_ID)
                        // 평소에는 잠금 화면 위에 뜨지 않게 되돌린다
                        AlarmRing.showOverLockScreen(activity, false)
                    }
                    state.reload()
                }
            )
        }
    }
}

@Composable
private fun Header(
    tab: Int,
    selected: AlarmItem?,
    hasNotice: Boolean,
    now: Long,
    onBack: () -> Unit,
    onToggleSelected: () -> Unit,
    onBell: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected != null) {
            RoundIconButton(IconName.ArrowLeft, onBack)
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            ) {
                WText("변경사항 자동 저장", 12, color = Color(0xFF77847E), weight = FontWeight.SemiBold)
                WText(
                    "알람 설정", 20, weight = FontWeight.ExtraBold,
                    letterSpacing = (-0.8).sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
            WakeToggle(active = selected.enabled, onToggle = onToggleSelected)
        } else {
            Column(Modifier.weight(1f)) {
                val dateText = SimpleDateFormat("M월 d일 EEEE", Locale.KOREAN).apply {
                    timeZone = com.example.myalarm.AlarmScheduler.koreaTimeZone
                }.format(Date(now))
                val hour = java.util.Calendar.getInstance(
                    com.example.myalarm.AlarmScheduler.koreaTimeZone
                ).apply { timeInMillis = now }.get(java.util.Calendar.HOUR_OF_DAY)
                val greeting = when {
                    hour < 12 -> "좋은 아침이에요"
                    hour < 18 -> "좋은 오후예요"
                    else -> "좋은 저녁이에요"
                }

                WText(
                    when (tab) {
                        1 -> "두뇌 깨우기"
                        2 -> "나의 기상 리포트"
                        3 -> "나에게 맞는 깨움"
                        else -> dateText
                    },
                    12, color = Color(0xFF77847E), weight = FontWeight.SemiBold
                )
                WText(
                    when (tab) {
                        1 -> "문제 연습"
                        2 -> "기록"
                        3 -> "설정"
                        else -> greeting
                    },
                    24, weight = FontWeight.ExtraBold,
                    letterSpacing = (-1).sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
            Box {
                RoundIconButton(IconName.Bell, onBell)
                if (hasNotice) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 10.dp, end = 10.dp)
                            .size(9.dp)
                            .background(Color.White, CircleShape)
                            .padding(1.5.dp)
                            .background(Color(0xFFF06A5D), CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun RoundIconButton(icon: IconName, onClick: () -> Unit) {
    Box(
        Modifier
            .bouncyClickable(onClick = onClick)
            .size(44.dp)
            .shadow(2.dp, CircleShape)
            .background(Color.White, CircleShape)
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        WIcon(icon, 20.dp, Color(0xFF506159))
    }
}

@Composable
private fun BottomNav(tab: Int, onTab: (Int) -> Unit, onCamera: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier
            .fillMaxWidth()
            .height(91.dp)) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(72.dp)
                    .background(Color.White)
            ) {
                HorizontalDivider(color = Color(0xFFE5ECE8))
                Row(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    NavItem(IconName.Home, "알람", tab == 0) { onTab(0) }
                    NavItem(IconName.Book, "문제", tab == 1) { onTab(1) }
                    Spacer(Modifier.width(56.dp))
                    NavItem(IconName.Chart, "기록", tab == 2) { onTab(2) }
                    NavItem(IconName.Settings, "설정", tab == 3) { onTab(3) }
                }
            }

            Box(
                Modifier
                    .bouncyClickable(onClick = onCamera)
                    .align(Alignment.TopCenter)
                    .size(56.dp)
                    .shadow(8.dp, CircleShape)
                    .background(WakeColors.Green, CircleShape)
                    .border(5.dp, WakeColors.Ivory, CircleShape)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                WIcon(IconName.Camera, 23.dp, Color.White)
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsBottomHeight(WindowInsets.navigationBars)
                .background(Color.White)
        )
    }
}

@Composable
private fun NavItem(icon: IconName, label: String, active: Boolean, onClick: () -> Unit) {
    val color = if (active) WakeColors.Green else Color(0xFF9AA6A0)
    Column(
        Modifier
            .bouncyClickable(onClick = onClick)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.boing(active, peak = 1.25f)) { WIcon(icon, 20.dp, color) }
        WText(label, 10, color = color, weight = FontWeight.Bold)
    }
}
