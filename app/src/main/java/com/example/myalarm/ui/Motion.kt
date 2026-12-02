package com.example.myalarm.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/*
 * 앱 전체에서 같이 쓰는 작은 애니메이션 모음.
 * 카운트다운·마무리 카드처럼 "통통 튀는" 느낌을 버튼, 카드, 목록에도 맞춰 준다.
 *
 * 주의: graphicsLayer(크기·위치 바꾸기)는 자기보다 "뒤에" 붙은 모양(clip, background …)에만 적용된다.
 * 그래서 bouncyClickable / riseIn / popIn / shake 는 Modifier 줄의 앞쪽(바깥 padding 다음)에 둔다.
 */

/**
 * 누르는 동안 살짝 작아졌다가 손을 떼면 통 튀어 돌아오는 클릭.
 * 물결(ripple) 효과 대신 이 움직임이 "눌렸다"는 표시가 된다.
 */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    role: Role? = Role.Button,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 700f),
        label = "pressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick
        )
}

/** 처음 나타날 때 아래에서 살짝 떠오르며 서서히 보인다. delayMillis 로 목록을 차례차례 등장시킨다. */
fun Modifier.riseIn(delayMillis: Int = 0, distance: Dp = 18.dp): Modifier = composed {
    val progress = remember { Animatable(0f) }
    val distancePx = with(LocalDensity.current) { distance.toPx() }
    LaunchedEffect(Unit) {
        delay(delayMillis.toLong())
        progress.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow))
    }
    graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * distancePx
    }
}

/** 처음 나타날 때 작게 있다가 톡 튀어나온다 (창, 결과 카드 등) */
fun Modifier.popIn(delayMillis: Int = 0, from: Float = 0.85f): Modifier = composed {
    val scale = remember { Animatable(from) }
    LaunchedEffect(Unit) {
        delay(delayMillis.toLong())
        scale.animateTo(
            1f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
        )
    }
    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        alpha = ((scale.value - from) / (1f - from)).coerceIn(0f, 1f)
    }
}

/** trigger 값이 바뀔 때마다 좌우로 도리도리 흔든다 (오답 표시). 0 이면 가만히 있다. */
fun Modifier.shake(trigger: Int): Modifier = composed {
    val offset = remember { Animatable(0f) }
    val density = LocalDensity.current.density
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        for (x in listOf(-10f, 10f, -7f, 7f, -3f, 0f)) {
            offset.animateTo(x, tween(45))
        }
    }
    graphicsLayer { translationX = offset.value * density }
}

/**
 * trigger 가 true 가 되는 순간 한 번 "뿅" 커졌다 돌아온다 (정답, 선택 등).
 * skipInitial = true 면 화면이 처음 그려질 때 이미 true 인 것은 튀지 않는다 (창을 열자마자 다 튀는 것 방지).
 */
fun Modifier.boing(trigger: Boolean, peak: Float = 1.06f, skipInitial: Boolean = true): Modifier = composed {
    val scale = remember { Animatable(1f) }
    var firstRun by remember { mutableStateOf(true) }
    LaunchedEffect(trigger) {
        val wasFirst = firstRun
        firstRun = false
        if (!trigger || (wasFirst && skipInitial)) return@LaunchedEffect
        scale.animateTo(peak, tween(110))
        scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 500f))
    }
    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
