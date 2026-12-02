package com.example.myalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myalarm.Problem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Feedback { Idle, Wrong, Correct }

/** 알람 문제 창 뒤의 어두운 배경. 뒤의 메인 화면이 살짝 비쳐 보인다. */
val RingDimColor = Color(0xB30B2119)

/**
 * 문제 풀이 화면.
 * - 알람이 울릴 때(ringing = true): 닫을 수 없고, 모든 문제를 맞혀야 끝난다.
 * - 연습할 때(ringing = false): onClose 로 닫을 수 있다.
 *
 * onProblemShown: 새 문제가 화면에 나올 때마다 호출 (TTS 로 문제 읽기에 쓴다).
 * onProblemDone: 문제 하나를 맞혔을 때 호출. firstWrong 은 처음 낸 오답(한 번에 맞혔으면 null).
 * onFinished: 모든 문제를 마쳤을 때 호출. perfect 는 한 번도 안 틀렸는지 여부.
 */
@Composable
fun ChallengeScreen(
    ringing: Boolean,
    heading: String,
    title: String,
    subtitle: String?,
    problems: List<Problem>,
    onClose: (() -> Unit)?,
    onProblemShown: ((Problem) -> Unit)? = null,
    onProblemDone: (Problem, String?) -> Unit,
    onFinished: (perfect: Boolean) -> Unit
) {
    var index by remember { mutableIntStateOf(0) }
    var answer by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf(Feedback.Idle) }
    var firstWrong by remember { mutableStateOf<String?>(null) }
    var anyWrong by remember { mutableStateOf(false) }
    // 틀릴 때마다 1씩 늘려서 고른 보기를 도리도리 흔든다
    var wrongTick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    val problem = problems.getOrNull(index)

    LaunchedEffect(index) {
        problem?.let { onProblemShown?.invoke(it) }
    }

    fun submit() {
        val current = problem ?: return
        if (feedback == Feedback.Correct) return

        // 글자 정답(stringAnswer)이 있으면 대소문자 무시하고 비교, 없으면 숫자 정답(answer)과 비교
        val input = answer.trim()
        val isRight = if (current.stringAnswer.isNotBlank()) {
            input.equals(current.stringAnswer.trim(), ignoreCase = true)
        } else {
            input.toIntOrNull() == current.answer
        }
        if (isRight) {
            feedback = Feedback.Correct
            onProblemDone(current, firstWrong)
            scope.launch {
                delay(800)
                if (index >= problems.lastIndex) {
                    onFinished(!anyWrong)
                } else {
                    index += 1
                    answer = ""
                    feedback = Feedback.Idle
                    firstWrong = null
                }
            }
        } else {
            feedback = Feedback.Wrong
            anyWrong = true
            wrongTick += 1
            if (firstWrong == null) {
                firstWrong = answer.trim().ifEmpty { "(빈 답)" }
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(if (ringing) RingDimColor else Color(0x9917151F))
            // 바깥(어두운 영역)을 눌러도 뒤에 있는 화면이 눌리지 않게 막는다
            .pointerInput(Unit) { detectTapGestures { } }
            .systemBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .padding(20.dp)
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
                IconBadge(
                    icon = if (ringing) IconName.Alarm else IconName.Book,
                    background = if (ringing) WakeColors.Green else WakeColors.Mint,
                    tint = if (ringing) Color.White else WakeColors.Green,
                    size = 44.dp
                )
                if (onClose != null) {
                    Box(
                        Modifier
                            .bouncyClickable(onClick = onClose)
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF5F4F7)),
                        contentAlignment = Alignment.Center
                    ) {
                        WIcon(IconName.Close, 18.dp, Color(0xFF7E7987))
                    }
                }
            }

            WText(
                text = "$heading · ${(index + 1).coerceAtMost(problems.size)} / ${problems.size}",
                size = 12,
                color = WakeColors.Green,
                weight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                modifier = Modifier.padding(top = 24.dp)
            )
            WText(
                text = title,
                size = 24,
                weight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp)
            )
            if (subtitle != null) {
                WText(
                    text = subtitle,
                    size = 14,
                    color = WakeColors.Subtle,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            // 문제가 바뀔 때마다 문제와 보기가 새로 떠오르며 등장한다
            key(index) { Column(Modifier.riseIn(distance = 28.dp)) {
            Box(
                Modifier
                    .padding(vertical = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(WakeColors.IvoryMuted)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                WText(
                    text = problem?.text ?: "",
                    size = if (problem?.isMultipleChoice == true) 18 else 28,
                    weight = FontWeight.Bold,
                    align = if (problem?.isMultipleChoice == true) TextAlign.Start else TextAlign.Center,
                    lineHeight = 26.sp
                )
            }

            if (problem?.isMultipleChoice == true) {
                WText("보기를 보고 정답(A/B/C)을 선택하세요", 12, weight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))

                listOf(
                    "A" to problem.choiceA,
                    "B" to problem.choiceB,
                    "C" to problem.choiceC
                ).filter { it.second.isNotBlank() }.forEach { (letter, text) ->
                    val isSelected = answer == letter
                    val isCorrect = feedback == Feedback.Correct && problem.stringAnswer == letter
                    val isWrongChoice = feedback == Feedback.Wrong && isSelected

                    val bgColor = when {
                        isCorrect -> Color(0xFFDFF4EA)
                        isWrongChoice -> Color(0xFFFFEBE7)
                        isSelected -> WakeColors.Mint
                        else -> Color(0xFFF7F6F9)
                    }
                    val borderColor = when {
                        isCorrect -> Color(0xFF30B983)
                        isWrongChoice -> Color(0xFFFF6C5C)
                        isSelected -> WakeColors.Green
                        else -> Color(0xFFE5E2EC)
                    }

                    Row(
                        Modifier
                            .padding(bottom = 10.dp)
                            .shake(if (isWrongChoice) wrongTick else 0)
                            .boing(isCorrect)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(bgColor)
                            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                            .clickable {
                                if (feedback == Feedback.Correct) return@clickable
                                answer = letter
                                val current = problem ?: return@clickable
                                if (letter.equals(current.stringAnswer, ignoreCase = true)) {
                                    feedback = Feedback.Correct
                                    onProblemDone(current, firstWrong)
                                    scope.launch {
                                        delay(800)
                                        if (index >= problems.lastIndex) {
                                            onFinished(!anyWrong)
                                        } else {
                                            index += 1
                                            answer = ""
                                            feedback = Feedback.Idle
                                            firstWrong = null
                                        }
                                    }
                                } else {
                                    feedback = Feedback.Wrong
                                    anyWrong = true
                                    wrongTick += 1
                                    if (firstWrong == null) {
                                        firstWrong = letter
                                    }
                                }
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected || isCorrect) WakeColors.Green else Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            WText(
                                letter, 13, weight = FontWeight.ExtraBold,
                                color = if (isSelected || isCorrect) Color.White else WakeColors.Subtle
                            )
                        }
                        WText(
                            text, 14, weight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 12.dp),
                            lineHeight = 20.sp
                        )
                    }
                }
            } else {
                WText("정답 입력", 12, weight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))

                val borderColor = when (feedback) {
                    Feedback.Wrong -> Color(0xFFFF6C5C)
                    Feedback.Correct -> Color(0xFF30B983)
                    Feedback.Idle -> Color(0xFFDEDBE4)
                }
                OutlinedTextField(
                    value = answer,
                    onValueChange = {
                        answer = it
                        if (feedback == Feedback.Wrong) feedback = Feedback.Idle
                    },
                    modifier = Modifier
                        .shake(if (feedback == Feedback.Wrong) wrongTick else 0)
                        .fillMaxWidth(),
                    singleLine = true,
                    placeholder = { WText("정답을 입력하세요", 14, color = WakeColors.Muted) },
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (feedback == Feedback.Idle) WakeColors.Green else borderColor,
                        unfocusedBorderColor = borderColor,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )
            }

            } }

            WText(
                text = when (feedback) {
                    Feedback.Wrong -> if (problem?.isMultipleChoice == true) "오답이에요. 다시 정답을 골라보세요!" else "조금 아쉬워요. 다시 풀어 보세요."
                    Feedback.Correct -> "정답이에요. 완벽한 시작이에요!"
                    Feedback.Idle -> ""
                },
                size = 12,
                weight = FontWeight.Medium,
                color = if (feedback == Feedback.Wrong) Color(0xFFE45143) else Color(0xFF27A975),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .height(20.dp)
            )

            if (problem?.isMultipleChoice == false) {
                Box(
                    Modifier
                        .padding(top = 12.dp)
                        .bouncyClickable { submit() }
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(WakeColors.Green)
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    WText(
                        text = if (ringing) "정답 확인하고 알람 끄기" else "정답 확인",
                        size = 14,
                        color = Color.White,
                        weight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/** 알람이 울렸지만 풀 문제가 없을 때 보여 주는 화면. 버튼으로 바로 알람을 끈다. */
@Composable
fun NoProblemsScreen(title: String, onDismiss: () -> Unit) {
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
                .padding(28.dp)
        ) {
            IconBadge(
                icon = IconName.Alarm,
                background = WakeColors.Green,
                tint = Color.White,
                size = 44.dp
            )
            WText(
                text = title,
                size = 24,
                weight = FontWeight.Bold,
                modifier = Modifier.padding(top = 24.dp)
            )
            WText(
                text = "아직 저장된 영어 문제가 없어요.\n사진으로 문제를 등록하거나 공유된 문제를 내 문제로 저장하면 다음 알람부터 문제가 나와요.",
                size = 14,
                color = WakeColors.Subtle,
                lineHeight = 22.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
            Box(
                Modifier
                    .padding(top = 24.dp)
                    .bouncyClickable(onClick = onDismiss)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(WakeColors.Green)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                WText("알람 끄기", 14, color = Color.White, weight = FontWeight.Bold)
            }
        }
    }
}
