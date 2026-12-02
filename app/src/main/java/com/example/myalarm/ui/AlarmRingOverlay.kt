package com.example.myalarm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myalarm.AlarmRing
import com.example.myalarm.AlarmScheduler
import com.example.myalarm.AppStore
import com.example.myalarm.Difficulty
import com.example.myalarm.Problem
import com.example.myalarm.ProblemGenerator
import com.example.myalarm.data.AppDatabase
import kotlinx.coroutines.delay

/** 알람 문제 창의 단계 */
private enum class RingStep {
    /** DB 에서 문제를 불러오는 중 */
    Loading,

    /** 풀 문제가 없음 → "알람 끄기" 버튼만 */
    Empty,

    /** "준비됐나요?" — 알람 소리가 계속 울리고, 버튼을 눌러야 다음으로 넘어간다 */
    Ready,

    /** 3 · 2 · 1 카운트다운 (소리는 멈춘 상태) */
    Countdown,

    /** 문제 풀이 + TTS (소리는 멈춘 상태) */
    Solve,

    /** 다 풀었음 → "수고하셨어요!" 카드 (알람은 이미 꺼짐) */
    Finished
}

/**
 * 알람이 울릴 때 메인 화면 위에 뜨는 문제 창.
 *
 * 순서: "준비됐나요?"(알람 소리 계속) → [준비됐어요] → 소리 멈춤 → 3 · 2 · 1 → TTS 로 문제를 읽으며 문제와 보기 표시
 *
 * 소리를 버튼을 누른 뒤에 멈추는 이유: 화면이 자동으로 뜨자마자 소리를 끄면 자고 있는 사람이 깨지 않는다.
 *
 * 다 풀기 전에 다른 화면으로 나가면(앱 전환, 홈, 화면 끄기) 알람 소리를 다시 울린다.
 * 돌아오면: 카운트다운 중이었으면 "준비됐나요?"부터 다시, 문제를 풀던 중이었으면 소리를 멈추고 지금 문제를 다시 읽어 준다.
 */
@Composable
fun AlarmRingOverlay(alarmId: Int, onDone: () -> Unit) {
    val context = LocalContext.current
    val alarm = remember(alarmId) { AlarmScheduler.load(context).find { it.id == alarmId } }
    val title = "${AlarmScheduler.displayName(alarm?.label)} 시간이에요!"
    val count = alarm?.difficulty?.count ?: Difficulty.NORMAL.count

    var problems by remember(alarmId) { mutableStateOf<List<Problem>>(emptyList()) }
    var step by remember(alarmId) { mutableStateOf(RingStep.Loading) }
    // 지금 화면에 나와 있는 문제 (돌아왔을 때 다시 읽어 주려고 기억해 둔다)
    var currentProblem by remember(alarmId) { mutableStateOf<Problem?>(null) }
    // 한 번도 안 틀리고 다 풀었는지 (마무리 카드에 표시)
    var perfect by remember(alarmId) { mutableStateOf(false) }
    // 마무리 인사는 알람 시각 기준 (알람을 못 찾으면 지금 시각)
    val period = remember(alarmId) {
        DayPeriod.of(
            alarm?.hour ?: java.util.Calendar.getInstance(AlarmScheduler.koreaTimeZone)
                .get(java.util.Calendar.HOUR_OF_DAY)
        )
    }

    val speaker = remember { QuestionSpeaker(context) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }

    // 문제를 다 풀기 전에는 뒤로가기로 닫을 수 없다 (마무리 카드는 뒤로가기로 닫힌다)
    BackHandler(enabled = true) {
        if (step == RingStep.Finished) onDone()
    }

    LaunchedEffect(alarmId) {
        val questions = AppDatabase.getInstance(context).questionDao().getAll()
        problems = ProblemGenerator.ocrProblems(questions, count)
        step = if (problems.isEmpty()) RingStep.Empty else RingStep.Ready
    }

    // ---- 다른 화면으로 나갔다가 돌아올 때 ----
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestStep by rememberUpdatedState(step)
    val latestProblem by rememberUpdatedState(currentProblem)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    // 이미 다 풀어서 알람이 꺼졌으면 할 일이 없다
                    if (latestStep == RingStep.Finished) return@LifecycleEventObserver
                    // 문제를 안 풀고 나갔다 → 알람 소리를 다시 울린다
                    speaker.stop()
                    AlarmRing.unmuteSound(context)
                    // 카운트다운이 안 보는 사이에 끝나 버리지 않게 "준비됐나요?"로 되돌린다
                    if (latestStep == RingStep.Countdown) step = RingStep.Ready
                }

                Lifecycle.Event.ON_START -> {
                    // 문제를 풀던 중에 돌아왔다 → 소리를 멈추고 지금 문제를 다시 읽어 준다
                    if (latestStep == RingStep.Solve) {
                        AlarmRing.muteSound(context)
                        latestProblem?.let { speaker.speak(it.text) }
                    }
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    when (step) {
        RingStep.Loading -> RingDim { }

        RingStep.Empty -> NoProblemsScreen(
            title = title,
            onDismiss = {
                AlarmRing.dismiss(context, alarmId)
                onDone()
            }
        )

        RingStep.Ready, RingStep.Countdown -> CountdownCard(
            title = title,
            counting = step == RingStep.Countdown,
            onReady = {
                // TTS 로 문제를 읽어야 하므로 알람 소리를 잠시 멈춘다
                AlarmRing.muteSound(context)
                step = RingStep.Countdown
            },
            onFinished = { step = RingStep.Solve }
        )

        RingStep.Solve -> ChallengeScreen(
            ringing = true,
            heading = "ALARM MISSION",
            title = title,
            subtitle = "문제를 듣고 알맞은 대답을 골라 주세요.",
            problems = problems,
            onClose = null,
            onProblemShown = {
                currentProblem = it
                speaker.speak(it.text)
            },
            onProblemDone = { problem, firstWrong ->
                AppStore.recordProblemResult(context.applicationContext, problem, firstWrong)
            },
            onFinished = { allRight ->
                speaker.stop()
                AlarmRing.dismiss(context, alarmId)
                // 한 번도 안 틀리고 끈 날만 "한 번에 끈 날"로 기록
                if (allRight) AppStore.markSuccessDay(context.applicationContext)
                perfect = allRight
                step = RingStep.Finished
            }
        )

        RingStep.Finished -> AlarmFinishCard(
            period = period,
            perfect = perfect,
            onClose = onDone
        )
    }
}

/**
 * "준비됐나요?" 창.
 * counting = false: 버튼을 기다린다 (알람 소리 울리는 중)
 * counting = true : 3 → 2 → 1 숫자가 작게 튀어나왔다가 옆으로 지나간다. 끝나면 onFinished.
 */
@Composable
private fun CountdownCard(
    title: String,
    counting: Boolean,
    onReady: () -> Unit,
    onFinished: () -> Unit
) {
    // 0 = 아직 숫자 없음
    var number by remember { mutableIntStateOf(0) }

    LaunchedEffect(counting) {
        if (!counting) {
            number = 0
            return@LaunchedEffect
        }
        delay(300)
        for (n in 3 downTo 1) {
            number = n
            delay(900)
        }
        number = -1 // "시작!"
        delay(700)
        onFinished()
    }

    // 창이 처음 뜰 때 작게 있다가 톡 튀어나오는 효과
    val popIn = remember { Animatable(0.85f) }
    LaunchedEffect(Unit) {
        popIn.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }

    RingDim {
        Column(
            Modifier
                .padding(20.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = popIn.value
                    scaleY = popIn.value
                    alpha = ((popIn.value - 0.85f) / 0.15f).coerceIn(0f, 1f)
                }
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White)
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            WText(
                title, 13, color = WakeColors.Green, weight = FontWeight.Bold,
                align = TextAlign.Center
            )
            WText(
                "준비됐나요?", 26, weight = FontWeight.ExtraBold,
                align = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)
            )
            WText(
                if (counting) "곧 영어 문제를 읽어 드릴게요.\n잘 들어 보세요!"
                else "버튼을 누르면 알람이 멈추고\n영어 문제를 읽어 드려요.",
                14, color = WakeColors.Subtle, align = TextAlign.Center, lineHeight = 22.sp,
                modifier = Modifier.padding(top = 8.dp)
            )

            Box(
                Modifier
                    .padding(top = 24.dp)
                    .size(150.dp),
                contentAlignment = Alignment.Center
            ) {
                PulseRings(active = !counting)

                if (!counting) {
                    // 알람 아이콘이 살짝 흔들리며 "울리는 중" 표시
                    RingingBell()
                } else {
                    AnimatedContent(
                        targetState = number,
                        transitionSpec = {
                            // 들어올 때: 작게 → 크게 튀어나옴 / 나갈 때: 다시 작아지며 사라짐
                            (scaleIn(
                                initialScale = 0.3f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ) + fadeIn(tween(150))) togetherWith
                                    (scaleOut(
                                        targetScale = 0.3f,
                                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                                    ) + fadeOut(tween(200))) using
                                    // 튀어나오며 커진 숫자가 칸 경계에서 잘리지 않게 한다
                                    SizeTransform(clip = false)
                        },
                        label = "countdown"
                    ) { n ->
                        Box(
                            Modifier
                                .size(120.dp)
                                .clip(CircleShape)
                                .background(if (n == 0) Color.Transparent else WakeColors.Green),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                n > 0 -> WText(
                                    n.toString(), 60, color = Color.White,
                                    weight = FontWeight.ExtraBold, align = TextAlign.Center
                                )

                                n < 0 -> WText(
                                    "시작!", 30, color = Color.White,
                                    weight = FontWeight.ExtraBold, align = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // 버튼 자리는 카운트다운 중에도 유지해서 창 크기가 흔들리지 않게 한다
            Box(
                Modifier
                    .padding(top = 24.dp)
                    .bouncyClickable(enabled = !counting, onClick = onReady)
                    .fillMaxWidth()
                    .alpha(if (counting) 0f else 1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(WakeColors.Green)
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                WText("준비됐어요!", 15, color = Color.White, weight = FontWeight.Bold)
            }
        }
    }
}

/** 가운데에서 퍼져 나가는 동그라미 물결 (알람이 울리는 느낌) */
@Composable
private fun PulseRings(active: Boolean) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "pulseProgress"
    )
    if (!active) return
    listOf(0f, 0.5f).forEach { offset ->
        val p = (progress + offset) % 1f
        Box(
            Modifier
                .size(150.dp)
                .scale(0.55f + 0.45f * p)
                .alpha(0.35f * (1f - p))
                .clip(CircleShape)
                .background(WakeColors.Green)
        )
    }
}

/** 좌우로 살짝 흔들리는 알람 아이콘 */
@Composable
private fun RingingBell() {
    val transition = rememberInfiniteTransition(label = "bell")
    val angle by transition.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(tween(140, easing = LinearEasing), RepeatMode.Reverse),
        label = "bellAngle"
    )
    Box(
        Modifier
            .size(84.dp)
            .graphicsLayer { rotationZ = angle }
            .clip(CircleShape)
            .background(WakeColors.Green),
        contentAlignment = Alignment.Center
    ) {
        WIcon(IconName.Alarm, 40.dp, Color.White)
    }
}

/** 메인 화면이 비쳐 보이게 어둡게 덮는 배경. 뒤에 있는 화면은 눌리지 않는다. */
@Composable
private fun RingDim(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(RingDimColor)
            .pointerInput(Unit) { detectTapGestures { } }
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
