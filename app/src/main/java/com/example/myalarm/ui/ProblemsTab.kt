package com.example.myalarm.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myalarm.AlarmScheduler
import com.example.myalarm.AppStore
import com.example.myalarm.Difficulty
import com.example.myalarm.ProblemGenerator
import com.example.myalarm.ProblemRecord
import com.example.myalarm.SharedProblem
import com.example.myalarm.data.Question
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProblemsTab(
    state: AppState,
    onOpenSaved: () -> Unit,
    onOpenUpload: () -> Unit,
    onOpenShared: () -> Unit,
    onPractice: (PracticeConfig) -> Unit
) {
    val todayKey = AppStore.dateKey(state.now)

    Spacer(Modifier.height(8.dp))

    // ---- 1. 최근에 풀었던 문제 (오늘 아침 / 최근 풀이) ----
    SectionTitle("최근에 풀었던 문제", "오늘 아침 및 최근 도전했던 풀이 기록이에요")
    Spacer(Modifier.height(14.dp))

    if (state.records.isEmpty()) {
        Box(
            Modifier
                .fillMaxWidth()
                .wakeCard(radius = 20.dp)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            WText(
                "아직 풀었던 문제가 없어요.\n카메라로 문제를 찍거나 공유된 문제에 도전해보세요!",
                13, color = WakeColors.Subtle, lineHeight = 20.sp
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.records.sortedByDescending { it.timestamp }.take(3).forEachIndexed { i, record ->
                Box(Modifier.riseIn(delayMillis = i * 60)) {
                    RecentProblemItem(record = record, todayKey = todayKey)
                }
            }
        }
    }

    // ---- 2. 다른 사람이 공유했던 문제 목록 (Firebase / Server) ----
    Spacer(Modifier.height(28.dp))
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        SectionTitle(
            "다른 사람이 공유한 문제",
            "파이어베이스/서버에서 유저들이 함께 공유한 문제예요",
            Modifier.weight(1f)
        )
        Pill("공유 ${state.sharedProblems.size}개", WakeColors.IvoryMuted, WakeColors.GreenDark)
    }
    Spacer(Modifier.height(14.dp))

    if (state.sharedLoadFailed) {
        Row(
            Modifier
                .padding(bottom = 12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(WakeColors.RedBg)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WText(
                "공유 문제를 불러오지 못했어요. 인터넷 연결을 확인해 주세요.", 12,
                color = WakeColors.RedDark, modifier = Modifier.weight(1f)
            )
            WText(
                "다시 시도", 12, color = WakeColors.GreenDark, weight = FontWeight.Bold,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .bouncyClickable { state.refreshSharedProblems() }
            )
        }
    }

    if (state.sharedProblems.isEmpty()) {
        Box(
            Modifier
                .fillMaxWidth()
                .wakeCard(radius = 20.dp)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            WText(
                if (state.sharedLoadFailed) "공유 문제를 아직 받지 못했어요"
                else "아직 파이어베이스에 공유된 문제가 없어요",
                13, color = WakeColors.Subtle
            )
        }
    } else {
        // 문제 탭에는 최신 공유 문제 몇 개만 보여 주고, 나머지는 "더 보기" 화면에서 본다
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            state.sharedProblems.take(SHARED_PREVIEW_COUNT).forEachIndexed { i, shared ->
                Box(Modifier.riseIn(delayMillis = 120 + i * 60)) { SharedProblemCard(
                    shared = shared,
                    isAlreadySaved = state.questions.any { it.questionText == shared.problem },
                    onImport = { state.importSharedProblem(shared) }
                ) }
            }
        }
        val more = state.sharedProblems.size - SHARED_PREVIEW_COUNT
        if (more > 0) {
            Box(
                Modifier
                    .padding(top = 12.dp)
                    .bouncyClickable(onClick = onOpenShared)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(1.dp, WakeColors.Border, RoundedCornerShape(14.dp))
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                WText(
                    "공유 문제 더 보기 (+${more}개)", 13,
                    color = WakeColors.GreenDark, weight = FontWeight.ExtraBold
                )
            }
        }
    }

    // ---- 3. 내가 등록한 영어 문제 (오늘 날짜별 폴더 그룹화) ----
    Spacer(Modifier.height(28.dp))
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        SectionTitle(
            "내가 등록한 영어 문제 폴더",
            "날짜별 폴더로 깔끔하게 정리되어 있어요",
            Modifier.weight(1f)
        )
        if (state.questions.isNotEmpty()) {
            Pill("전체 ${state.questions.size}개", WakeColors.IvoryMuted, WakeColors.GreenDark)
        }
    }
    if (state.questions.isNotEmpty()) {
        // 내 문제를 골라서 서버(공유 문제)에 한꺼번에 올리기 (버튼 위치는 나중에 옮길 수 있다)
        Row(
            Modifier
                .padding(top = 12.dp)
                .bouncyClickable(onClick = onOpenUpload)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(WakeColors.Mint)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WIcon(IconName.Sparkle, 18.dp, WakeColors.Green)
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 10.dp)
            ) {
                WText("내 문제 서버에 올리기", 13, color = WakeColors.GreenDark, weight = FontWeight.ExtraBold)
                WText(
                    "정답과 해설까지 등록된 문제를 골라 한 번에 공유해요", 11,
                    color = WakeColors.Subtle, modifier = Modifier.padding(top = 2.dp)
                )
            }
            WIcon(IconName.Chevron, 16.dp, WakeColors.Green)
        }
    }
    Spacer(Modifier.height(14.dp))

    if (state.questions.isEmpty()) {
        Box(
            Modifier
                .fillMaxWidth()
                .wakeCard(radius = 20.dp)
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(IconName.Camera, WakeColors.Mint, WakeColors.Green, size = 44.dp, iconSize = 22.dp)
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 14.dp)
                ) {
                    WText("등록된 문제집 사진이 없어요", 14, weight = FontWeight.ExtraBold)
                    WText(
                        "하단 중앙의 카메라 버튼을 눌러 교재나 문제집을 촬영하면 날짜별 폴더로 자동 정리돼요!",
                        11, color = WakeColors.Subtle, lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    } else {
        val dateFormat = remember {
            SimpleDateFormat("M월 d일 (EEEE)", Locale.KOREAN).apply {
                timeZone = AlarmScheduler.koreaTimeZone
            }
        }
        val todayStr = remember(state.now) { dateFormat.format(Date(state.now)) }

        val grouped = remember(state.questions) {
            state.questions.groupBy { q -> dateFormat.format(Date(q.createdAt)) }
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            grouped.entries.forEachIndexed { i, (dateStr, questionsInDate) ->
                Box(Modifier.riseIn(delayMillis = 200 + i * 60)) { DateQuestionFolder(
                    dateStr = dateStr,
                    isToday = dateStr == todayStr,
                    questions = questionsInDate,
                    onSetAnswer = { id, ans -> state.setQuestionAnswer(id, ans) },
                    onDelete = { id -> state.deleteQuestion(id) }
                ) }
            }
        }
    }

    // ---- 맨 아래: 내 문제 중 랜덤으로 하나 풀어보기 ----
    Spacer(Modifier.height(28.dp))
    RandomPracticeCard(state, onPractice)
}

/** 저장된 문제 중 하나를 무작위로 골라 바로 풀어 본다. 누를 때마다 다른 문제가 나온다. */
@Composable
private fun RandomPracticeCard(state: AppState, onPractice: (PracticeConfig) -> Unit) {
    val pool = remember(state.questions) { ProblemGenerator.savedPool(state.questions) }
    var lastText by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(WakeColors.Deep)
            .padding(22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(IconName.Target, Color.White.copy(alpha = 0.1f), Color(0xFF7CE0B7), size = 40.dp, iconSize = 20.dp)
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            ) {
                WText("랜덤 문제 한 판!", 17, color = Color.White, weight = FontWeight.ExtraBold)
                WText(
                    if (pool.isEmpty()) "정답이 정해진 문제를 저장하면 도전할 수 있어요"
                    else "저장한 문제 ${pool.size}개 중 하나가 무작위로 나와요",
                    11, color = WakeColors.LightMint, modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
        Box(
            Modifier
                .padding(top = 16.dp)
                .bouncyClickable(enabled = pool.isNotEmpty()) {
                    // 가능하면 방금 풀었던 문제는 피해서 고른다
                    val pick = pool.filter { it.text != lastText }.ifEmpty { pool }.random()
                    lastText = pick.text
                    onPractice(
                        PracticeConfig(
                            title = "랜덤 문제",
                            difficulty = Difficulty.NORMAL,
                            count = 1,
                            customProblems = listOf(pick)
                        )
                    )
                }
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (pool.isEmpty()) Color.White.copy(alpha = 0.15f) else WakeColors.GreenBright)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            WText(
                "랜덤으로 풀어보기", 14,
                color = if (pool.isEmpty()) WakeColors.LightMint else Color.White,
                weight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun DateQuestionFolder(
    dateStr: String,
    isToday: Boolean,
    questions: List<Question>,
    onSetAnswer: (Long, String) -> Unit,
    onDelete: (Long) -> Unit
) {
    var expanded by remember(dateStr) { mutableStateOf(isToday) }
    val unanswered = questions.count { it.correctAnswer.isEmpty() }

    Column(
        Modifier
            .fillMaxWidth()
            .wakeCard(radius = 22.dp)
    ) {
        Row(
            Modifier
                .bouncyClickable { expanded = !expanded }
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = IconName.Book,
                    background = if (isToday) WakeColors.Mint else WakeColors.IvoryMuted,
                    tint = if (isToday) WakeColors.Green else WakeColors.Subtle,
                    size = 40.dp, iconSize = 20.dp
                )
                Column(Modifier.padding(start = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WText(
                            text = if (isToday) "오늘 ($dateStr)" else dateStr,
                            size = 15,
                            weight = FontWeight.ExtraBold
                        )
                        if (isToday) {
                            Pill("오늘 등록", WakeColors.Mint, WakeColors.GreenDark)
                        }
                    }
                    WText(
                        text = "총 ${questions.size}개 문제" + if (unanswered > 0) " · 정답 미입력 ${unanswered}개" else " · 정답 입력 완료",
                        size = 11,
                        color = if (unanswered > 0) WakeColors.Amber else WakeColors.Muted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(WakeColors.Ivory)
                    .padding(8.dp)
            ) {
                WIcon(IconName.Chevron, 16.dp, WakeColors.Subtle)
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                questions.forEach { question ->
                    QuestionCard(
                        question = question,
                        onSetAnswer = { ans -> onSetAnswer(question.id, ans) },
                        onDelete = { onDelete(question.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentProblemItem(record: ProblemRecord, todayKey: String) {
    val isToday = record.dateKey == todayKey
    val timeLabel = if (isToday) "오늘 풀이" else record.dateKey

    Row(
        Modifier
            .fillMaxWidth()
            .wakeCard(radius = 18.dp)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(
            icon = if (!record.wrong) IconName.Check else IconName.Close,
            background = if (!record.wrong) WakeColors.Mint else WakeColors.RedBg,
            tint = if (!record.wrong) WakeColors.Green else WakeColors.RedDark,
            size = 36.dp, iconSize = 18.dp, radius = 10.dp
        )
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Pill(
                    if (!record.wrong) "정답" else "오답 (${record.submitted})",
                    if (!record.wrong) WakeColors.Mint else WakeColors.RedBg,
                    if (!record.wrong) WakeColors.GreenDark else WakeColors.RedDark
                )
                WText(timeLabel, 10, color = WakeColors.Muted)
            }
            WText(
                record.problem, 13, weight = FontWeight.Bold,
                lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

/** 문제 탭에 바로 보여 줄 공유 문제 개수 */
private const val SHARED_PREVIEW_COUNT = 5

@Composable
fun SharedProblemCard(
    shared: SharedProblem,
    isAlreadySaved: Boolean,
    onImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    var imported by remember(isAlreadySaved) { mutableStateOf(isAlreadySaved) }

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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(shared.category.ifBlank { "영어 문제" }, WakeColors.BlueBg, WakeColors.Blue)
                WText("· ${shared.authorName}", 12, color = WakeColors.Muted, weight = FontWeight.SemiBold)
            }
            if (shared.sharedAt.isNotBlank()) {
                WText(shared.sharedAt, 10, color = Color(0xFF9AA6A0))
            }
        }

        WText(
            shared.problem, 15, weight = FontWeight.ExtraBold,
            lineHeight = 22.sp, modifier = Modifier.padding(top = 10.dp)
        )

        if (shared.choiceA.isNotBlank()) {
            Column(
                Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(
                    "A" to shared.choiceA,
                    "B" to shared.choiceB,
                    "C" to shared.choiceC
                ).filter { it.second.isNotBlank() }.forEach { (letter, text) ->
                    WText("$letter. $text", 12, color = WakeColors.Subtle)
                }
            }
        }

        Row(
            Modifier
                .padding(top = 14.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier
                    .bouncyClickable(enabled = !imported) {
                        onImport()
                        imported = true
                    }
                    .boing(imported)
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (imported) WakeColors.Ivory else WakeColors.Green)
                    .border(1.dp, if (imported) WakeColors.Border else WakeColors.Green, RoundedCornerShape(12.dp))
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                WText(
                    if (imported) "등록 완료" else "내 문제로 저장", 12,
                    color = if (imported) WakeColors.Muted else Color.White,
                    weight = FontWeight.Bold
                )
            }
        }
    }
}
