package com.example.myalarm.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 글자 크기(sp)를 숫자로 바로 받는 Text 도우미 */
@Composable
fun WText(
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = WakeColors.Ink,
    weight: FontWeight = FontWeight.Normal,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        fontWeight = weight,
        textAlign = align,
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
        lineHeight = lineHeight,
        letterSpacing = letterSpacing
    )
}

/** 켜짐/꺼짐 스위치 (웹의 Toggle) */
@Composable
fun WakeToggle(
    active: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    /** 초록 배경 위에 놓일 때: 켜진 색을 연한 민트로 하고 흰 테두리를 둘러 배경과 구분되게 한다 */
    onDark: Boolean = false
) {
    val track by animateColorAsState(
        when {
            active && onDark -> Color(0xFF8FDDB9)
            onDark -> Color.White.copy(alpha = 0.22f)
            active -> WakeColors.Green
            else -> WakeColors.ToggleOff
        },
        label = "toggleTrack"
    )
    val knob by animateDpAsState(
        if (active) 24.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label = "toggleKnob"
    )
    // 켜고 끌 때 손잡이가 잠깐 납작해졌다가 돌아온다 (처음 그릴 때는 가만히)
    val squash = remember { Animatable(1f) }
    var firstDraw by remember { mutableStateOf(true) }
    LaunchedEffect(active) {
        if (firstDraw) {
            firstDraw = false
            return@LaunchedEffect
        }
        squash.animateTo(1.3f, tween(90))
        squash.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 600f))
    }

    Box(
        modifier = modifier
            .size(48.dp, 28.dp)
            .clip(CircleShape)
            .background(track)
            .then(if (onDark) Modifier.border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape) else Modifier)
            .toggleable(
                value = active,
                role = Role.Switch,
                onValueChange = { onToggle() }
            )
    ) {
        Box(
            Modifier
                .offset(x = knob, y = 4.dp)
                .size(20.dp)
                .graphicsLayer {
                    scaleX = squash.value
                    scaleY = 2f - squash.value
                }
                .shadow(1.dp, CircleShape)
                .background(Color.White, CircleShape)
        )
    }
}

/** 흰 배경에 테두리와 옅은 그림자가 있는 카드 모양 */
fun Modifier.wakeCard(
    radius: Dp = 22.dp,
    border: Color = WakeColors.BorderMint,
    background: Color = Color.White
): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .shadow(
            elevation = 3.dp,
            shape = shape,
            ambientColor = Color(0x1A2C453A),
            spotColor = Color(0x1A2C453A)
        )
        .clip(shape)
        .background(background)
        .border(1.dp, border, shape)
}

/** 짙은 초록(또는 지정 색) 배경에 동그란 장식이 있는 큰 카드 */
@Composable
fun HeroCard(
    color: Color,
    modifier: Modifier = Modifier,
    radius: Dp = 28.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(color)
            .drawBehind {
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.minDimension * 0.28f,
                    center = Offset(size.width, 0f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = size.minDimension * 0.30f,
                    center = Offset(0f, size.height),
                    style = Stroke(width = 18.dp.toPx())
                )
            }
            .padding(24.dp),
        content = content
    )
}

/** 둥근 사각형 안에 아이콘이 들어간 배지 */
@Composable
fun IconBadge(
    icon: IconName,
    background: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    radius: Dp = 16.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(radius))
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        WIcon(icon, iconSize, tint)
    }
}

/** 작은 알약 모양 라벨 */
@Composable
fun Pill(
    text: String,
    background: Color,
    color: Color,
    modifier: Modifier = Modifier,
    size: Int = 10
) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        WText(text, size, color = color, weight = FontWeight.Bold)
    }
}

/** 섹션 제목 + 부제 */
@Composable
fun SectionTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        WText(title, 18, weight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
        if (subtitle != null) {
            WText(subtitle, 12, color = WakeColors.Muted, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
