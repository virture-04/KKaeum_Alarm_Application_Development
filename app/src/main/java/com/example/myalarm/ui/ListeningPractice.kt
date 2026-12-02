package com.example.myalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myalarm.AppStore
import com.example.myalarm.Problem
import com.example.myalarm.SHARED_IMPORT_PREFIX

/** 듣기 연습에서 문제 하나의 단계 */
private enum class PracticePhase {
    /** TTS 가 문제와 보기를 읽는 중 */
    Reading,

    /** 다 읽었음. 시간 제한 없이 보기를 고르고 "채점하기"를 누른다 */
    Choosing,

    /** 채점 끝: 정답/오답과 함께 문제 문장, 정답, 해설을 보여 준다 */
    Result
}

/**
 * 랜덤 문제 듣기 연습.
 * 알람을 끌 때처럼 문제와 보기를 소리로만 읽어 주고(문제 문장은 화면에 나오지 않는다),
 * 다 읽으면 시간 제한 없이 보기를 고른 뒤 "채점하기"로 확인한다.
 * 채점 뒤에는 들었던 문제 문장과 정답·해설을 보여 주고, "다른 문제"로 이어서 풀 수 있다.
 *
 * problems: 풀 문제들 (무작위 순서). 다 풀면 처음부터 다시 돈다.
 */
@Composable
fun ListeningPracticeScreen(
    problems: List<Problem>,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val speaker = remember { QuestionSpeaker(context) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }

    var index by remember { mutableIntStateOf(0) }
    /** 같은 문제를 "다시 듣기" 할 때도 읽기를 새로 시작하려고 늘리는 번호 */
    var readRound by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(PracticePhase.Reading) }
    var selected by remember { mutableStateOf("") }
    var readFailed by remember { mutableStateOf(false) }

    if (problems.isEmpty()) {
        NoProblemsScreen("랜덤 문제", onClose)
        return
    }
    val problem = problems[index % problems.size]
    val isRight = selected.equals(problem.stringAnswer.trim(), ignoreCase = true)

    // 문제를 소리로 읽고, 다 읽으면 고르기 단계로
    LaunchedEffect(index, readRound) {
        phase = PracticePhase.Reading
        readFailed = !speaker.read(problem)
        if (phase == PracticePhase.Reading) phase = PracticePhase.Choosing
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(RingDimColor)
            .pointerInput(Unit) { detectTapGestures { } }
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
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
                WText(
                    "닫기", 14, color = WakeColors.Subtle, weight = FontWeight.Bold,
                    modifier = Modifier.bouncyClickable {
                        speaker.stop()
                        onClose()
                    }
                )
            }
            WText(
                "RANDOM PRACTICE · LISTENING", 12, color = WakeColors.Green, weight = FontWeight.Bold,
                letterSpacing = 1.4.sp, modifier = Modifier.padding(top = 24.dp)
            )
            WText("랜덤 문제 한 판", 24, weight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))

            key(index) {
                Column(Modifier.riseIn(distance = 28.dp)) {
                    PracticePanel(phase, isRight, readFailed, problem)

                    listOf(
                        "A" to problem.choiceA,
                        "B" to problem.choiceB,
                        "C" to problem.choiceC
                    ).filter { it.second.isNotBlank() }.forEach { (letter, text) ->
                        ChoiceRow(
                            letter = letter,
                            text = text,
                            isSelected = selected == letter,
                            judged = phase == PracticePhase.Result,
                            isRight = isRight,
                            enabled = phase == PracticePhase.Choosing,
                            onClick = { selected = letter },
                            isAnswer = letter.equals(problem.stringAnswer.trim(), ignoreCase = true),
                            revealAnswer = true
                        )
                    }

                    // 공유에서 가져온 문제는 해설 자리에 "공유받은 문제 (작성자)" 표시만 있으므로 보여 주지 않는다
                    if (phase == PracticePhase.Result && problem.explanation.isNotBlank() &&
                        !problem.explanation.startsWith(SHARED_IMPORT_PREFIX)
                    ) {
                        WText(
                            "해설", 12, color = WakeColors.Muted, weight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        WText(
                            problem.explanation, 13, color = WakeColors.Subtle, lineHeight = 20.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    // 아래 버튼들
                    Row(
                        Modifier
                            .padding(top = 16.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (phase) {
                            PracticePhase.Reading -> PracticeButton(
                                "듣는 중…", WakeColors.IvoryMuted, WakeColors.Muted, Modifier.weight(1f), enabled = false
                            ) {}

                            PracticePhase.Choosing -> {
                                PracticeButton("다시 듣기", WakeColors.IvoryMuted, WakeColors.Subtle, Modifier.weight(1f)) {
                                    readRound++
                                }
                                PracticeButton(
                                    if (selected.isEmpty()) "답을 골라 주세요" else "채점하기",
                                    WakeColors.Green, Color.White, Modifier.weight(1f),
                                    enabled = selected.isNotEmpty()
                                ) {
                                    phase = PracticePhase.Result
                                    AppStore.recordProblemResult(
                                        context.applicationContext, problem, if (isRight) null else selected
                                    )
                                }
                            }

                            PracticePhase.Result -> {
                                PracticeButton("그만하기", WakeColors.IvoryMuted, WakeColors.Subtle, Modifier.weight(1f)) {
                                    speaker.stop()
                                    onClose()
                                }
                                PracticeButton(
                                    if (problems.size > 1) "다른 문제" else "다시 풀기",
                                    WakeColors.Green, Color.White, Modifier.weight(1f)
                                ) {
                                    selected = ""
                                    if (problems.size > 1) index++ else readRound++
                                    phase = PracticePhase.Reading
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 문제 문장 자리: 듣는 중 / 고르기 안내 / 채점 결과와 들었던 문제 */
@Composable
private fun PracticePanel(phase: PracticePhase, isRight: Boolean, readFailed: Boolean, problem: Problem) {
    val bg = when {
        phase == PracticePhase.Result && isRight -> Color(0xFFDFF4EA)
        phase == PracticePhase.Result -> WakeColors.RedBg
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
            PracticePhase.Reading -> {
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

            PracticePhase.Choosing -> {
                WText("답을 골라 주세요", 18, weight = FontWeight.Bold, align = TextAlign.Center)
                WText(
                    "시간 제한은 없어요. 고른 뒤 채점하기를 눌러 주세요.", 13, color = WakeColors.Subtle,
                    align = TextAlign.Center, modifier = Modifier.padding(top = 4.dp)
                )
            }

            PracticePhase.Result -> {
                WText(
                    if (isRight) "정답이에요!" else "아쉬워요, 오답이에요",
                    20, weight = FontWeight.ExtraBold,
                    color = if (isRight) WakeColors.GreenDark else WakeColors.RedDark,
                    align = TextAlign.Center,
                    modifier = Modifier.boing(isRight, skipInitial = false)
                )
            }
        }

        // 채점 뒤, 또는 소리로 읽지 못했을 때는 문제 문장을 보여 준다
        if (phase == PracticePhase.Result || (readFailed && phase == PracticePhase.Choosing)) {
            WText(
                if (phase == PracticePhase.Result) "들었던 문제" else "소리로 읽지 못해서 문제를 보여 드려요",
                11,
                color = if (phase == PracticePhase.Result) WakeColors.Muted else WakeColors.RedDark,
                modifier = Modifier.padding(top = 14.dp)
            )
            WText(
                problem.text, 16, weight = FontWeight.Bold, lineHeight = 24.sp,
                align = TextAlign.Center, modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun PracticeButton(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier
            .bouncyClickable(enabled = enabled, onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) bg else bg.copy(alpha = 0.6f))
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        WText(text, 15, color = fg, weight = FontWeight.ExtraBold)
    }
}
