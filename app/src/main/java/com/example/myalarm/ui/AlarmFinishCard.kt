package com.example.myalarm.ui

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
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** 알람 시간대. 마무리 인사와 그림이 달라진다. */
enum class DayPeriod(
    val greeting: String,
    val english: String,
    val circleColor: Color
) {
    /** 새벽 4시 ~ 오전 11시 */
    Morning("오늘 하루도 화이팅이에요!", "Have a nice day!", Color(0xFFFFF1D2)),

    /** 오전 11시 ~ 오후 5시 */
    Afternoon("좋은 오후 되세요!", "Have a great afternoon!", Color(0xFFE2F0FF)),

    /** 오후 5시 ~ 새벽 4시 */
    Night("좋은 밤 되세요!", "Have a good night!", Color(0xFF26335C));

    companion object {
        fun of(hour: Int): DayPeriod = when (hour) {
            in 4 until 11 -> Morning
            in 11 until 17 -> Afternoon
            else -> Night
        }
    }
}

/**
 * 알람 문제를 다 풀었을 때 뜨는 "수고하셨어요!" 카드.
 * 창이 톡 튀어나오고 → 색종이가 터지고 → 해/달 그림과 글자가 차례로 올라온다.
 */
@Composable
fun AlarmFinishCard(period: DayPeriod, perfect: Boolean, onClose: () -> Unit) {
    val popIn = remember { Animatable(0.8f) }
    LaunchedEffect(Unit) {
        popIn.animateTo(
            1f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
        )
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
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = popIn.value
                    scaleY = popIn.value
                    alpha = ((popIn.value - 0.8f) / 0.2f).coerceIn(0f, 1f)
                }
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White)
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 그림 + 색종이
            Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                StaggerIn(delayMillis = 120, fromY = 40f) {
                    PeriodIllustration(period)
                }
                ConfettiBurst(delayMillis = 200)
            }

            StaggerIn(delayMillis = 350) {
                WText(
                    "수고하셨어요!", 26, weight = FontWeight.ExtraBold,
                    align = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)
                )
            }
            StaggerIn(delayMillis = 480) {
                WText(
                    period.greeting, 17, color = WakeColors.GreenDark, weight = FontWeight.Bold,
                    align = TextAlign.Center, modifier = Modifier.padding(top = 10.dp)
                )
            }
            StaggerIn(delayMillis = 600) {
                WText(
                    period.english, 14, color = WakeColors.Muted, weight = FontWeight.SemiBold,
                    align = TextAlign.Center, letterSpacing = 0.3.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (perfect) {
                StaggerIn(delayMillis = 760) {
                    Box(Modifier.padding(top = 16.dp)) {
                        Pill("한 번에 다 맞혔어요!", WakeColors.Mint, WakeColors.GreenDark)
                    }
                }
            }
            StaggerIn(delayMillis = 900) {
                Box(
                    Modifier
                        .padding(top = 24.dp)
                        .bouncyClickable(onClick = onClose)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(WakeColors.Green)
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    WText("좋아요!", 15, color = Color.White, weight = FontWeight.Bold)
                }
            }
        }
    }
}

/** delayMillis 뒤에 아래에서 살짝 떠오르며 나타난다 */
@Composable
private fun StaggerIn(delayMillis: Int, fromY: Float = 24f, content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMillis.toLong())
        progress.animateTo(
            1f,
            spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)
        )
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value.coerceIn(0f, 1f)
            translationY = (1f - progress.value) * fromY * density
        }
    ) { content() }
}

// ---------------- 시간대별 그림 ----------------

@Composable
private fun PeriodIllustration(period: DayPeriod) {
    val transition = rememberInfiniteTransition(label = "illustration")
    // 해 빛줄기가 천천히 도는 각도
    val spin by transition.animateFloat(
        0f, 360f, infiniteRepeatable(tween(12000, easing = LinearEasing)), label = "spin"
    )
    // 빛줄기가 숨 쉬듯 늘었다 줄었다 / 별이 반짝반짝
    val breathe by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe"
    )
    // 구름이 좌우로 둥실 / 달이 살짝 흔들
    val drift by transition.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift"
    )

    Box(
        Modifier
            .size(130.dp)
            .clip(CircleShape)
            .background(period.circleColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(130.dp)) {
            when (period) {
                DayPeriod.Morning -> drawSun(spin, breathe, Color(0xFFFFB938), Color(0xFFFF9F1C))
                DayPeriod.Afternoon -> {
                    drawSun(spin, breathe, Color(0xFFFFC94A), Color(0xFFFFAE2B), shift = Offset(-10f, -8f) * density)
                    drawCloud(Offset(size.width * 0.58f + drift * 6.dp.toPx(), size.height * 0.64f))
                }
                DayPeriod.Night -> drawNight(drift, breathe)
            }
        }
    }
}

private fun DrawScope.drawSun(spin: Float, breathe: Float, body: Color, ray: Color, shift: Offset = Offset.Zero) {
    val c = center + shift
    val r = size.minDimension * 0.19f
    rotate(spin, pivot = c) {
        for (i in 0 until 8) {
            val a = (i * 45.0) * PI / 180.0
            val inner = r * 1.35f
            val outer = r * (1.75f + 0.18f * breathe)
            drawLine(
                ray,
                start = c + Offset((cos(a) * inner).toFloat(), (sin(a) * inner).toFloat()),
                end = c + Offset((cos(a) * outer).toFloat(), (sin(a) * outer).toFloat()),
                strokeWidth = r * 0.28f,
                cap = StrokeCap.Round
            )
        }
    }
    drawCircle(body, radius = r, center = c)
    // 볼터치처럼 살짝 밝은 점
    drawCircle(Color.White.copy(alpha = 0.45f), radius = r * 0.28f, center = c + Offset(-r * 0.35f, -r * 0.35f))
}

private fun DrawScope.drawCloud(at: Offset) {
    val u = size.minDimension * 0.07f
    val cloud = Color.White
    drawCircle(cloud, radius = u * 1.5f, center = at + Offset(-u * 1.3f, u * 0.3f))
    drawCircle(cloud, radius = u * 2.0f, center = at + Offset(0f, -u * 0.4f))
    drawCircle(cloud, radius = u * 1.4f, center = at + Offset(u * 1.5f, u * 0.4f))
    drawRoundRect(
        cloud,
        topLeft = at + Offset(-u * 2.6f, u * 0.2f),
        size = Size(u * 5.4f, u * 1.6f),
        cornerRadius = CornerRadius(u * 0.8f)
    )
}

private fun DrawScope.drawNight(drift: Float, twinkle: Float) {
    val r = size.minDimension * 0.22f
    val c = center + Offset(4.dp.toPx(), 0f)

    // 초승달 = 큰 원에서 옆으로 비킨 원을 빼서 만든다
    val full = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
    val cut = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(r * 0.55f, -r * 0.3f), r * 0.9f)) }
    val moon = Path().apply { op(full, cut, PathOperation.Difference) }
    rotate(drift * 8f, pivot = c) {
        drawPath(moon, Color(0xFFFFD86B))
    }

    // 반짝이는 별 (각자 다른 박자로)
    val stars = listOf(
        Triple(Offset(0.25f, 0.28f), 1.0f, 0.0f),
        Triple(Offset(0.72f, 0.22f), 0.75f, 0.5f),
        Triple(Offset(0.78f, 0.70f), 0.6f, 0.25f),
        Triple(Offset(0.22f, 0.72f), 0.55f, 0.75f)
    )
    stars.forEach { (pos, scale, phase) ->
        val t = ((twinkle + phase) % 1f)
        val glow = 0.35f + 0.65f * (if (t < 0.5f) t * 2 else (1 - t) * 2)
        drawSparkle(
            Offset(size.width * pos.x, size.height * pos.y),
            radius = 5.dp.toPx() * scale * (0.8f + 0.3f * glow),
            color = Color.White.copy(alpha = glow)
        )
    }
}

/** 네 갈래로 뾰족한 반짝이 */
private fun DrawScope.drawSparkle(at: Offset, radius: Float, color: Color) {
    val w = radius * 0.32f
    val path = Path().apply {
        moveTo(at.x, at.y - radius)
        quadraticTo(at.x + w * 0.3f, at.y - w * 0.3f, at.x + radius, at.y)
        quadraticTo(at.x + w * 0.3f, at.y + w * 0.3f, at.x, at.y + radius)
        quadraticTo(at.x - w * 0.3f, at.y + w * 0.3f, at.x - radius, at.y)
        quadraticTo(at.x - w * 0.3f, at.y - w * 0.3f, at.x, at.y - radius)
        close()
    }
    drawPath(path, color)
}

// ---------------- 색종이 ----------------

private data class ConfettiPiece(
    val angle: Float,
    val distance: Float,
    val color: Color,
    val width: Float,
    val height: Float,
    val spin: Float
)

/** 가운데에서 색종이가 팡 터져 퍼졌다가 살짝 떨어지며 사라진다 (한 번만) */
@Composable
private fun ConfettiBurst(delayMillis: Int) {
    val colors = listOf(
        WakeColors.Green, WakeColors.GreenBright, Color(0xFFFFC94A),
        Color(0xFFFF8A7A), Color(0xFF7EA6FF), Color(0xFFB9E8D4)
    )
    val pieces = remember {
        List(22) { i ->
            ConfettiPiece(
                angle = (i * (360f / 22) + Random.nextInt(-10, 10)) * (PI.toFloat() / 180f),
                distance = Random.nextInt(85, 110).toFloat(),
                color = colors[i % colors.size],
                width = Random.nextInt(5, 9).toFloat(),
                height = Random.nextInt(9, 14).toFloat(),
                spin = Random.nextInt(-540, 540).toFloat()
            )
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMillis.toLong())
        launch { progress.animateTo(1f, tween(1300, easing = FastOutSlowInEasing)) }
    }

    Canvas(Modifier.size(190.dp)) {
        val p = progress.value
        if (p <= 0f || p >= 1f) return@Canvas
        pieces.forEach { piece ->
            // 그림(동그라미) 가장자리에서 출발해 바깥으로 퍼진다
            val d = 58.dp.toPx() + (piece.distance - 58f).coerceAtLeast(20f).dp.toPx() * p
            val fall = 30.dp.toPx() * p * p // 살짝 떨어지는 느낌
            val pos = center + Offset(cos(piece.angle) * d, sin(piece.angle) * d + fall)
            val alpha = (1f - p * p).coerceIn(0f, 1f)
            rotate(piece.spin * p, pivot = pos) {
                drawRoundRect(
                    piece.color.copy(alpha = alpha),
                    topLeft = pos - Offset(piece.width.dp.toPx() / 2, piece.height.dp.toPx() / 2),
                    size = Size(piece.width.dp.toPx(), piece.height.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
            }
        }
    }
}
