package com.example.myalarm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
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
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 알람 문제 창의 단계 */
private enum class RingStep {
    /** DB 에서 문제를 불러오는 중 */
    Loading,

    /** 풀 문제가 없음 → "알람 끄기" 버튼만 */
    Empty,

    /** "준비됐나요?" — 알람 소리가 계속 울리고, 밀어서 시작해야 다음으로 넘어간다 */
    Ready,

    /** 3 · 2 · 1 카운트다운 (소리는 멈춘 상태) */
    Countdown,

    /** 듣기 문제 풀이 (소리는 멈춘 상태) */
    Solve,

    /** 다 풀었음 → "수고하셨어요!" 카드 (알람은 이미 꺼짐) */
    Finished
}

/** 듣기 문제 한 개 안에서의 단계 */
private enum class QuizPhase {
    /** TTS 로 문제와 보기를 읽는 중. 아직 답을 고를 수 없다. */
    Reading,

    /** 다 읽었음. 5초 동안 답을 고를 수 있고, 마지막에 고른 답으로 채점한다. */
    Choosing,

    /** 채점 결과: 정답 */
    Correct,

    /** 채점 결과: 오답 또는 무응답 (정답 수에 포함되지 않는다) */
    Wrong
}

/** 다 읽은 뒤 답을 고를 수 있는 시간(초) */
private const val CHOOSE_SECONDS = 5

/**
 * 알람이 울릴 때 메인 화면 위에 뜨는 문제 창.
 *
 * 순서: "준비됐나요?"(알람 소리 계속) → 밀어서 시작 → 소리 멈춤 → 3 · 2 · 1
 *   → 문제와 보기 A/B/C 를 소리로만 읽어 준다 (문제 문장은 화면에 보여 주지 않는다)
 *   → 다 읽으면 5초 동안 보기를 고를 수 있고, 5초가 지나면 마지막에 고른 답으로 채점한다
 *   → 정답이면 정답 수 +1, 오답(무응답 포함)이면 정답 수는 그대로 두고 다음 문제로 넘어간다
 *   → 정답 수가 난이도에 정한 개수에 이르면 알람이 꺼진다.
 *
 * 소리를 밀어서 시작한 뒤에 멈추는 이유: 화면이 자동으로 뜨자마자 소리를 끄면 자고 있는 사람이 깨지 않는다.
 *
 * 다 풀기 전에 다른 화면으로 나가면(앱 전환, 홈, 화면 끄기) 알람 소리를 다시 울린다.
 * 돌아오면: 카운트다운 중이었으면 "준비됐나요?"부터 다시, 문제를 풀던 중이었으면 소리를 멈추고 지금 문제를 처음부터 다시 읽어 준다.
 */
@Composable
fun AlarmRingOverlay(alarmId: Int, onDone: () -> Unit) {
    val context = LocalContext.current
    val alarm = remember(alarmId) { AlarmScheduler.load(context).find { it.id == alarmId } }
    val title = "${AlarmScheduler.displayName(alarm?.label)} 시간이에요!"
    val count = alarm?.difficulty?.count ?: Difficulty.NORMAL.count

    var step by remember(alarmId) { mutableStateOf(RingStep.Loading) }
    // 낼 수 있는 문제 전체 (오답이면 다시 나올 수 있다)
    var pool by remember(alarmId) { mutableStateOf<List<Problem>>(emptyList()) }
    // 알람을 끄려면 맞혀야 하는 문제 수 (등록된 문제가 적으면 그만큼으로 줄인다)
    var need by remember(alarmId) { mutableIntStateOf(count) }
    var solvedCount by remember(alarmId) { mutableIntStateOf(0) }
    // 이미 맞힌 문제 (같은 문제를 두 번 맞혀서 끄지 않게)
    var solvedTexts by remember(alarmId) { mutableStateOf<Set<String>>(emptySet()) }
    // 이번 알람에서 이미 나온 문제 (틀리면 이 문제들을 빼고 다음 문제를 고른다)
    var shownTexts by remember(alarmId) { mutableStateOf<Set<String>>(emptySet()) }
    var current by remember(alarmId) { mutableStateOf<Problem?>(null) }
    var phase by remember(alarmId) { mutableStateOf(QuizPhase.Reading) }
    // 마지막에 고른 답 ("A"/"B"/"C", 안 골랐으면 "")
    var selected by remember(alarmId) { mutableStateOf("") }
    var secondsLeft by remember(alarmId) { mutableIntStateOf(CHOOSE_SECONDS) }
    // TTS 로 읽지 못했으면 풀 수 있게 문제 문장을 보여 준다
    var readFailed by remember(alarmId) { mutableStateOf(false) }
    // 문제마다 1씩 늘어난다. 이 값이 바뀌면 새 문제를 읽기 시작한다.
    var round by remember(alarmId) { mutableIntStateOf(0) }
    // 화면이 보이는 중인지 (안 보이면 문제 읽기/시간 재기를 멈춘다)
    var visible by remember { mutableStateOf(true) }
    var anyWrong by remember(alarmId) { mutableStateOf(false) }
    // 필요한 만큼 다 맞혀서 알람을 이미 껐는지 (마무리 카드로 넘어가기 직전)
    var alarmOff by remember(alarmId) { mutableStateOf(false) }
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

    /**
     * 다음 문제를 고른다.
     * 1) 이번 알람에서 아직 한 번도 안 나온 문제 중에서 무작위로 고른다. (맞힌 문제, 틀린 문제 모두 제외)
     * 2) 모든 문제가 한 번씩 나왔으면, 아직 못 맞힌 문제를 다시 낸다. 이때도 방금 틀린 문제는 가능하면 피한다.
     *    (저장된 문제가 적으면 다시 나올 수밖에 없다)
     */
    fun pickNext(): Problem? {
        val unsolved = pool.filter { it.text !in solvedTexts }.ifEmpty { pool }
        val notShown = unsolved.filter { it.text !in shownTexts }
        if (notShown.isNotEmpty()) return notShown.random()

        // 한 바퀴 다 돌았다 → 못 맞힌 문제로 새 바퀴를 시작한다
        shownTexts = emptySet()
        val notJustNow = unsolved.filter { it.text != current?.text }
        return notJustNow.ifEmpty { unsolved }.randomOrNull()
    }

    // 문제를 다 풀기 전에는 뒤로가기로 닫을 수 없다 (마무리 카드는 뒤로가기로 닫힌다)
    BackHandler(enabled = true) {
        if (step == RingStep.Finished) onDone()
    }

    LaunchedEffect(alarmId) {
        val questions = AppDatabase.getInstance(context).questionDao().getAll()
        pool = ProblemGenerator.savedPool(questions)
        need = minOf(count, pool.size)
        current = pickNext()
        step = if (pool.isEmpty()) RingStep.Empty else RingStep.Ready
    }

    // ---- 문제 한 개 풀기: 읽기 → 5초 고르기 → 채점 → 다음 문제 ----
    // 화면을 나가면(visible = false) 이 작업이 취소되고, 돌아오면 지금 문제를 처음부터 다시 읽는다.
    LaunchedEffect(step, round, visible) {
        if (step != RingStep.Solve || !visible) return@LaunchedEffect
        // 다 맞힌 직후 화면을 나갔다 돌아왔다 → 마무리 카드로
        if (alarmOff) {
            step = RingStep.Finished
            return@LaunchedEffect
        }
        val q = current ?: return@LaunchedEffect

        // 채점이 끝난 뒤 다음 문제로 넘어가기 전에 나갔다 돌아온 경우 → 같은 문제를 다시 내지 않고 바로 다음 문제로
        if (phase == QuizPhase.Correct || phase == QuizPhase.Wrong) {
            current = pickNext()
            phase = QuizPhase.Reading
            round += 1
            return@LaunchedEffect
        }

        shownTexts = shownTexts + q.text
        selected = ""
        readFailed = false
        secondsLeft = CHOOSE_SECONDS
        phase = QuizPhase.Reading
        delay(400) // 화면이 바뀐 뒤 잠깐 쉬고 읽는다
        readFailed = !speaker.read(q)

        phase = QuizPhase.Choosing
        for (sec in CHOOSE_SECONDS downTo 1) {
            secondsLeft = sec
            delay(1000)
        }
        secondsLeft = 0

        // 마지막에 고른 답으로 확정한다
        val answer = selected
        if (answer.equals(q.stringAnswer, ignoreCase = true)) {
            phase = QuizPhase.Correct
            solvedCount += 1
            solvedTexts = solvedTexts + q.text
            AppStore.recordProblemResult(context.applicationContext, q, null)

            if (solvedCount >= need) {
                // 알람부터 끄고, "정답이에요!"를 잠깐 보여 준 뒤 마무리 카드로 넘어간다
                speaker.stop()
                AlarmRing.dismiss(context, alarmId)
                // 한 번도 안 틀리고 끈 날만 "한 번에 끈 날"로 기록
                if (!anyWrong) AppStore.markSuccessDay(context.applicationContext)
                perfect = !anyWrong
                alarmOff = true
                delay(1200)
                step = RingStep.Finished
                return@LaunchedEffect
            }
        } else {
            // 오답/무응답: 정답 수에는 넣지 않는다. 정답은 알려 주지 않는다 (같은 문제가 또 나와도 외워서 풀 수 없게)
            phase = QuizPhase.Wrong
            anyWrong = true
            AppStore.recordProblemResult(context.applicationContext, q, answer.ifEmpty { "(무응답)" })
        }

        delay(1600) // 결과를 잠깐 보여 준다
        current = pickNext()
        phase = QuizPhase.Reading
        round += 1
    }

    // ---- 다른 화면으로 나갔다가 돌아올 때 ----
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestStep by rememberUpdatedState(step)
    val latestAlarmOff by rememberUpdatedState(alarmOff)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    visible = false
                    // 이미 다 풀어서 알람이 꺼졌으면 할 일이 없다
                    if (latestStep == RingStep.Finished || latestAlarmOff) return@LifecycleEventObserver
                    // 문제를 안 풀고 나갔다 → 알람을 다시 울린다.
                    // 화면이 안 보이는 앱의 소리는 시스템이 음소거하므로(AudioHardening), 소리 서비스는 멈추고
                    // 시스템이 재생하는 "소리 나는 알림"으로 울린다. (두 소리가 겹치지 않게)
                    speaker.stop()
                    AlarmRing.muteSound(context)
                    AlarmRing.postRingNotification(context, alarmId)
                    // 카운트다운이 안 보는 사이에 끝나 버리지 않게 "준비됐나요?"로 되돌린다
                    if (latestStep == RingStep.Countdown) step = RingStep.Ready
                }

                Lifecycle.Event.ON_START -> {
                    if (latestStep != RingStep.Finished && !latestAlarmOff) {
                        // 화면이 보인다 → 알림을 조용한 알림으로 바꾸고, 소리 서비스가 이어서 울린다
                        AlarmRing.quietRingNotification(context, alarmId)
                        if (latestStep == RingStep.Solve) {
                            // 문제를 풀던 중에 돌아왔다 → 소리를 멈춘다. (visible 이 바뀌면 지금 문제를 다시 읽는다)
                            AlarmRing.muteSound(context)
                        } else if (latestStep != RingStep.Countdown) {
                            // "준비됐나요?" 화면: 밀어서 시작할 때까지 알람이 울린다
                            AlarmRing.unmuteSound(context)
                        }
                    }
                    visible = true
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

        RingStep.Solve -> current?.let { q ->
            ListeningQuizCard(
                title = title,
                problem = q,
                round = round,
                phase = phase,
                selected = selected,
                secondsLeft = secondsLeft,
                readFailed = readFailed,
                solvedCount = solvedCount,
                need = need,
                onChoose = { letter ->
                    // 5초 동안은 여러 번 바꿔 골라도 되고, 마지막에 고른 답만 남는다
                    if (phase == QuizPhase.Choosing) selected = letter
                }
            )
        }

        RingStep.Finished -> AlarmFinishCard(
            period = period,
            perfect = perfect,
            onClose = onDone
        )
    }
}

/**
 * 듣기 문제 창. 문제 문장은 보여 주지 않고(소리로만 읽는다), 보기 A/B/C 만 보여 준다.
 * TTS 가 실패했을 때만 풀 수 있게 문제 문장을 보여 준다.
 */
@Composable
private fun ListeningQuizCard(
    title: String,
    problem: Problem,
    round: Int,
    phase: QuizPhase,
    selected: String,
    secondsLeft: Int,
    readFailed: Boolean,
    solvedCount: Int,
    need: Int,
    onChoose: (String) -> Unit
) {
    RingDim {
        Column(
            Modifier
                .padding(20.dp)
                .popIn()
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White)
                .verticalScroll(rememberScrollState())
                .padding(28.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(icon = IconName.Volume, background = WakeColors.Green, tint = Color.White, size = 44.dp)
                Pill("정답 $solvedCount / $need", WakeColors.Mint, WakeColors.GreenDark)
            }
            WText(
                "ALARM MISSION · LISTENING", 12, color = WakeColors.Green, weight = FontWeight.Bold,
                letterSpacing = 1.4.sp, modifier = Modifier.padding(top = 24.dp)
            )
            WText(title, 24, weight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))

            // 문제가 바뀔 때마다 새로 떠오르며 등장한다
            key(round) {
                Column(Modifier.riseIn(distance = 28.dp)) {
                    ListeningPanel(phase, secondsLeft, readFailed, problem.text)

                    WText(
                        when (phase) {
                            QuizPhase.Reading -> "다 읽으면 ${CHOOSE_SECONDS}초 동안 답을 고를 수 있어요"
                            QuizPhase.Choosing -> "마지막에 고른 답으로 채점돼요"
                            QuizPhase.Correct -> ""
                            QuizPhase.Wrong -> ""
                        },
                        12, color = WakeColors.Muted, weight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    listOf(
                        "A" to problem.choiceA,
                        "B" to problem.choiceB,
                        "C" to problem.choiceC
                    ).filter { it.second.isNotBlank() }.forEach { (letter, text) ->
                        ChoiceRow(
                            letter = letter,
                            text = text,
                            isSelected = selected == letter,
                            judged = phase == QuizPhase.Correct || phase == QuizPhase.Wrong,
                            isRight = phase == QuizPhase.Correct,
                            enabled = phase == QuizPhase.Choosing,
                            onClick = { onChoose(letter) }
                        )
                    }
                }
            }
        }
    }
}

/** 문제 문장 자리: 읽는 중 / 남은 시간 / 채점 결과를 보여 준다 */
@Composable
private fun ListeningPanel(phase: QuizPhase, secondsLeft: Int, readFailed: Boolean, text: String) {
    val bg = when (phase) {
        QuizPhase.Correct -> Color(0xFFDFF4EA)
        QuizPhase.Wrong -> WakeColors.RedBg
        else -> WakeColors.IvoryMuted
    }
    Column(
        Modifier
            .padding(vertical = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (phase) {
            QuizPhase.Reading -> {
                SoundWave()
                WText(
                    "문제를 읽고 있어요", 18, weight = FontWeight.Bold,
                    align = TextAlign.Center, modifier = Modifier.padding(top = 12.dp)
                )
                WText(
                    "화면에는 문제가 나오지 않아요. 잘 들어 보세요!", 13, color = WakeColors.Subtle,
                    align = TextAlign.Center, modifier = Modifier.padding(top = 4.dp)
                )
            }

            QuizPhase.Choosing -> {
                WText(
                    "$secondsLeft", 44, weight = FontWeight.ExtraBold, color = WakeColors.Green,
                    align = TextAlign.Center
                )
                WText(
                    "초 안에 답을 골라 주세요", 15, weight = FontWeight.Bold,
                    align = TextAlign.Center, modifier = Modifier.padding(top = 2.dp)
                )
                val progress by animateFloatAsState(
                    targetValue = secondsLeft / CHOOSE_SECONDS.toFloat(),
                    animationSpec = tween(900, easing = LinearEasing),
                    label = "chooseTime"
                )
                Box(
                    Modifier
                        .padding(top = 14.dp)
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(WakeColors.IvoryDeep)
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .clip(RoundedCornerShape(3.dp))
                            .background(WakeColors.Green)
                    )
                }
            }

            QuizPhase.Correct -> WText(
                "정답이에요!", 20, weight = FontWeight.ExtraBold, color = WakeColors.GreenDark,
                align = TextAlign.Center, modifier = Modifier.boing(true, skipInitial = false)
            )

            QuizPhase.Wrong -> {
                WText(
                    "오답이에요", 20, weight = FontWeight.ExtraBold, color = WakeColors.RedDark,
                    align = TextAlign.Center
                )
                WText(
                    "정답 수에 들어가지 않아요. 다음 문제로 넘어갈게요.", 13, color = WakeColors.Subtle,
                    align = TextAlign.Center, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        // 소리로 읽지 못했을 때만 문제 문장을 보여 준다 (소리 없이도 알람을 끌 수 있게)
        if (readFailed && (phase == QuizPhase.Choosing || phase == QuizPhase.Reading)) {
            WText(
                "소리로 읽지 못해서 문제를 보여 드려요", 11, color = WakeColors.RedDark,
                modifier = Modifier.padding(top = 14.dp)
            )
            WText(
                text, 16, weight = FontWeight.Bold, lineHeight = 24.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
internal fun ChoiceRow(
    letter: String,
    text: String,
    isSelected: Boolean,
    judged: Boolean,
    isRight: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    /** 연습용: 채점 뒤 정답 보기도 초록으로 알려 준다 (알람에서는 정답을 알려 주지 않는다) */
    isAnswer: Boolean = false,
    revealAnswer: Boolean = false
) {
    // 채점 뒤에는 내가 고른 보기만 정답(초록)/오답(빨강)으로 표시한다. 오답일 때 정답은 알려 주지 않는다.
    val markRight = judged && ((isSelected && isRight) || (revealAnswer && isAnswer))
    val markWrong = judged && isSelected && !isRight
    val bg = when {
        markRight -> Color(0xFFDFF4EA)
        markWrong -> Color(0xFFFFEBE7)
        isSelected -> WakeColors.Mint
        else -> Color(0xFFF7F6F9)
    }
    val border = when {
        markRight -> Color(0xFF30B983)
        markWrong -> Color(0xFFFF6C5C)
        isSelected -> WakeColors.Green
        else -> Color(0xFFE5E2EC)
    }
    Row(
        Modifier
            .padding(bottom = 10.dp)
            .shake(if (markWrong) 1 else 0)
            .boing(isSelected && !judged || markRight)
            .fillMaxWidth()
            .alpha(if (enabled || judged || isSelected) 1f else 0.55f)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        markWrong -> WakeColors.Red
                        isSelected || markRight -> WakeColors.Green
                        else -> Color.White
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            WText(
                letter, 13, weight = FontWeight.ExtraBold,
                color = if (isSelected || markRight) Color.White else WakeColors.Subtle
            )
        }
        WText(
            text, 14, weight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 12.dp), lineHeight = 20.sp
        )
    }
}

/** 읽는 중임을 보여 주는 소리 막대 */
@Composable
internal fun SoundWave() {
    val transition = rememberInfiniteTransition(label = "wave")
    Row(
        Modifier.height(36.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(0, 180, 360, 120, 300).forEach { offset ->
            val h by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(520, delayMillis = offset, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse
                ),
                label = "bar"
            )
            Box(
                Modifier
                    .width(6.dp)
                    .height(36.dp * h)
                    .clip(RoundedCornerShape(3.dp))
                    .background(WakeColors.Green)
            )
        }
    }
}

/**
 * 오른쪽 끝까지 밀어야 시작되는 버튼.
 * 85% 넘게 밀고 손을 떼면 onComplete, 아니면 처음 자리로 미끄러져 돌아간다.
 */
@Composable
private fun SwipeToStart(enabled: Boolean, onComplete: () -> Unit) {
    val density = LocalDensity.current
    val thumbSize = 56.dp
    val thumbPx = with(density) { thumbSize.toPx() }
    var trackPx by remember { mutableIntStateOf(0) }
    val maxOffset = (trackPx - thumbPx).coerceAtLeast(0f)
    var dragX by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    // 다시 "준비됐나요?"로 돌아오면 손잡이를 처음 자리로
    LaunchedEffect(enabled) { if (enabled) dragX = 0f }

    val fraction = if (maxOffset > 0f) dragX / maxOffset else 0f
    val dragState = rememberDraggableState { delta ->
        dragX = (dragX + delta).coerceIn(0f, maxOffset)
    }

    Box(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(WakeColors.Mint)
            .padding(4.dp)
            .onSizeChanged { trackPx = it.width },
        contentAlignment = Alignment.CenterStart
    ) {
        // 지나온 자리를 초록으로 채운다
        Box(
            Modifier
                .fillMaxHeight()
                .width(with(density) { (dragX + thumbPx).toDp() })
                .clip(RoundedCornerShape(28.dp))
                .background(WakeColors.Green.copy(alpha = 0.18f))
        )
        WText(
            "밀어서 문제 듣기  ›››", 14, color = WakeColors.GreenDark, weight = FontWeight.Bold,
            align = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = thumbSize)
                .alpha((1f - fraction * 1.6f).coerceIn(0f, 1f))
        )
        Box(
            Modifier
                .offset { IntOffset(dragX.roundToInt(), 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(WakeColors.Green)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    enabled = enabled,
                    onDragStopped = {
                        if (maxOffset > 0f && dragX >= maxOffset * 0.85f) {
                            dragX = maxOffset
                            onComplete()
                        } else {
                            scope.launch {
                                animate(dragX, 0f, animationSpec = spring(dampingRatio = 0.6f)) { v, _ -> dragX = v }
                            }
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            WIcon(IconName.Chevron, 24.dp, Color.White)
        }
    }
}

/**
 * "준비됐나요?" 창.
 * counting = false: 밀어서 시작하기를 기다린다 (알람 소리 울리는 중)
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
                else "밀어서 시작하면 알람이 멈추고\n영어 문제를 소리로 읽어 드려요.",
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

            // 밀기 버튼 자리는 카운트다운 중에도 유지해서 창 크기가 흔들리지 않게 한다
            Box(
                Modifier
                    .padding(top = 24.dp)
                    .fillMaxWidth()
                    .alpha(if (counting) 0f else 1f)
            ) {
                SwipeToStart(enabled = !counting, onComplete = onReady)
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
