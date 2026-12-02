package com.example.myalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myalarm.data.Question

/**
 * 사진으로 등록해 DB에 저장된 문제 한 개.
 * - 해설에서 정답을 찾았으면 정답(A/B/C)이 표시되고, 못 찾았으면 직접 골라야 한다.
 * - 정답 버튼을 누르면 DB에 저장된다. 이미 정한 정답도 다시 눌러 바꿀 수 있다.
 */
@Composable
fun QuestionCard(
    question: Question,
    onSetAnswer: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onShareToFirebase: (() -> Unit)? = null
) {
    var confirmDelete by remember(question.id) { mutableStateOf(false) }
    var shareMsg by remember(question.id) { mutableStateOf<String?>(null) }
    val hasAnswer = question.correctAnswer.isNotEmpty()

    Column(
        modifier
            .fillMaxWidth()
            .wakeCard(radius = 20.dp)
            .padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasAnswer) {
                Pill("정답 ${question.correctAnswer}", WakeColors.Mint, WakeColors.GreenDark)
            } else {
                Pill("정답 입력 필요", WakeColors.IvoryMuted, WakeColors.Amber)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasAnswer && onShareToFirebase != null) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(WakeColors.MintSoft)
                            .clickable {
                                onShareToFirebase()
                                shareMsg = "Firebase 공유 완료!"
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        WText("Firebase 공유", 11, color = WakeColors.GreenDark, weight = FontWeight.Bold)
                    }
                }
                Box(
                    Modifier
                        .bouncyClickable { confirmDelete = !confirmDelete }
                        .clip(RoundedCornerShape(10.dp))
                        .padding(6.dp)
                ) {
                    WIcon(IconName.Trash, 16.dp, Color(0xFF9AA6A0))
                }
            }
        }

        WText(
            question.questionText, 15, weight = FontWeight.ExtraBold,
            lineHeight = 24.sp, modifier = Modifier.padding(top = 12.dp)
        )

        Column(
            Modifier.padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                "A" to question.choiceA,
                "B" to question.choiceB,
                "C" to question.choiceC
            ).forEach { (letter, text) ->
                val correct = question.correctAnswer == letter
                WText(
                    "$letter. $text", 13,
                    color = if (correct) WakeColors.GreenDark else WakeColors.Subtle,
                    weight = if (correct) FontWeight.ExtraBold else FontWeight.Medium,
                    lineHeight = 20.sp
                )
            }
        }

        // 정답 고르기
        Row(
            Modifier
                .padding(top = 14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WText("정답", 11, color = WakeColors.Muted, weight = FontWeight.SemiBold)
            listOf("A", "B", "C").forEach { letter ->
                val on = question.correctAnswer == letter
                Box(
                    Modifier
                        .bouncyClickable { onSetAnswer(letter) }
                        .boing(on, peak = 1.15f)
                        .size(width = 44.dp, height = 34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (on) WakeColors.Green else WakeColors.Ivory)
                        .border(
                            1.dp,
                            if (on) WakeColors.Green else WakeColors.Border,
                            RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    WText(
                        letter, 13, weight = FontWeight.ExtraBold,
                        color = if (on) Color.White else WakeColors.Subtle,
                        align = TextAlign.Center
                    )
                }
            }
        }

        if (question.explanation.isNotBlank()) {
            Box(
                Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(WakeColors.MintSoft)
                    .padding(12.dp)
            ) {
                WText(question.explanation, 11, color = WakeColors.Subtle, lineHeight = 18.sp)
            }
        }

        if (confirmDelete) {
            Row(
                Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(WakeColors.RedBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WText("이 문제를 지울까요?", 12, color = WakeColors.RedDark, weight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.bouncyClickable { confirmDelete = false }) {
                        WText("취소", 12, color = WakeColors.Subtle, weight = FontWeight.Bold)
                    }
                    Box(Modifier.bouncyClickable { onDelete() }) {
                        WText("삭제", 12, color = WakeColors.RedDark, weight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
