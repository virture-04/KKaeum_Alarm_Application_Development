package com.example.myalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.myalarm.AlarmScheduler
import kotlin.math.abs

private val ROW_HEIGHT = 48.dp
private const val VISIBLE_ROWS = 5 // 가운데 한 줄 + 위아래 두 줄씩

/**
 * 앱 디자인에 맞춘 시간 선택창. 오전/오후 · 시 · 분 바퀴를 위아래로 굴려서 고른다.
 * (예전에는 안드로이드 기본 시계 모양 TimePickerDialog 를 썼다)
 */
@Composable
fun WakeTimePickerDialog(
    hour: Int,
    minute: Int,
    onDismiss: () -> Unit,
    onPicked: (hour: Int, minute: Int) -> Unit
) {
    // 바퀴가 가리키는 값. 바퀴를 굴리면 바뀐다
    var pm by remember { mutableStateOf(hour >= 12) }
    var hour12 by remember { mutableIntStateOf((hour % 12).let { if (it == 0) 12 else it }) }
    var pickedMinute by remember { mutableIntStateOf(minute) }
    val hour24 = (hour12 % 12) + if (pm) 12 else 0

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White)
                .padding(24.dp)
        ) {
            WText("ALARM TIME", 11, color = WakeColors.Green, weight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            // 지금 고른 시간 미리 보기
            WText(
                AlarmScheduler.formatAmPm(hour24, pickedMinute), 28,
                color = WakeColors.Deep, weight = FontWeight.ExtraBold, letterSpacing = (-1).sp,
                modifier = Modifier.padding(top = 6.dp)
            )

            Box(
                Modifier
                    .padding(top = 18.dp)
                    .fillMaxWidth()
                    .height(ROW_HEIGHT * VISIBLE_ROWS),
                contentAlignment = Alignment.Center
            ) {
                // 가운데 선택 줄 표시
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(ROW_HEIGHT)
                        .clip(RoundedCornerShape(14.dp))
                        .background(WakeColors.Mint)
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Wheel(
                        items = listOf("오전", "오후"), start = if (pm) 1 else 0, loop = false, width = 72.dp
                    ) { pm = it == 1 }
                    Wheel(
                        items = (1..12).map { "$it" }, start = hour12 - 1, loop = true, width = 64.dp
                    ) { hour12 = it + 1 }
                    WText(":", 24, color = WakeColors.Deep, weight = FontWeight.ExtraBold)
                    Wheel(
                        items = (0..59).map { "%02d".format(it) }, start = pickedMinute, loop = true, width = 64.dp
                    ) { pickedMinute = it }
                }
            }

            Row(
                Modifier
                    .padding(top = 22.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DialogButton("취소", WakeColors.IvoryMuted, WakeColors.Subtle, Modifier.weight(1f), onDismiss)
                DialogButton("확인", WakeColors.Green, Color.White, Modifier.weight(1f)) {
                    onPicked(hour24, pickedMinute)
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun DialogButton(text: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .bouncyClickable(onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        WText(text, 15, color = fg, weight = FontWeight.ExtraBold)
    }
}

/**
 * 위아래로 굴리는 바퀴 하나. 가운데 줄에 멈춘 항목이 선택된다.
 * loop = true 면 끝에서 처음으로 이어진다 (12 다음에 1, 59 다음에 00).
 */
@Composable
private fun Wheel(
    items: List<String>,
    start: Int,
    loop: Boolean,
    width: Dp,
    onSelected: (Int) -> Unit
) {
    val n = items.size
    // 무한히 도는 것처럼 보이도록 목록을 아주 길게 만들고 가운데서 시작한다
    val total = if (loop) n * 400 else n
    val startIndex = if (loop) n * 200 + start else start
    val state = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val rowPx = with(LocalDensity.current) { ROW_HEIGHT.toPx() }

    // 가운데 줄에 있는 항목 번호
    val center by remember {
        derivedStateOf {
            state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { center }.collect { onSelected(it % n) }
    }

    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = ROW_HEIGHT * (VISIBLE_ROWS / 2)),
        modifier = Modifier
            .width(width)
            .height(ROW_HEIGHT * VISIBLE_ROWS),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(total) { index ->
            // 가운데에서 멀어질수록 작고 흐리게
            val distance = abs(index - center).coerceAtMost(3)
            Box(
                Modifier
                    .height(ROW_HEIGHT)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val s = 1f - distance * 0.12f
                        scaleX = s
                        scaleY = s
                    }
                    .alpha(1f - distance * 0.3f),
                contentAlignment = Alignment.Center
            ) {
                WText(
                    items[index % n], if (distance == 0) 24 else 20,
                    color = if (distance == 0) WakeColors.GreenDark else WakeColors.Muted,
                    weight = if (distance == 0) FontWeight.ExtraBold else FontWeight.SemiBold
                )
            }
        }
    }
}
