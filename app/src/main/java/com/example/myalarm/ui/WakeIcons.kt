package com.example.myalarm.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class IconName {
    Alarm, ArrowLeft, Bell, Book, Camera, Calendar, Chart, Check, Chevron,
    Clock, Close, Flame, Home, Plus, Settings, Sparkle, Target, Trash, Volume
}

/**
 * 웹 화면에서 쓰던 24x24 선(stroke) 아이콘을 그대로 옮긴 것.
 * 별도 아이콘 라이브러리 없이 SVG 경로 데이터로 그린다.
 */
private object IconPaths {
    private fun circle(cx: Double, cy: Double, r: Double): String =
        "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

    private fun rect(x: Double, y: Double, w: Double, h: Double, r: Double): String =
        "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}" +
                "a$r $r 0 0 1 ${-r} ${r}h${-(w - 2 * r)}a$r $r 0 0 1 ${-r} ${-r}" +
                "v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}z"

    fun of(name: IconName): String = when (name) {
        IconName.Alarm ->
            circle(12.0, 13.0, 7.0) +
                    "M12 10v3.5l2.5 1.5M5 3 2.5 5.5M19 3l2.5 2.5M7 20l-1.5 2M17 20l1.5 2"
        IconName.ArrowLeft -> "m15 18-6-6 6-6"
        IconName.Bell -> "M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4"
        IconName.Book ->
            "M4 19.5A2.5 2.5 0 0 1 6.5 17H20" +
                    "M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2Z"
        IconName.Camera ->
            "M14.5 5 13 3h-2L9.5 5H5a2 2 0 0 0-2 2v11a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-4.5Z" +
                    circle(12.0, 12.5, 3.5)
        IconName.Calendar ->
            rect(3.0, 5.0, 18.0, 16.0, 2.0) + "M16 3v4M8 3v4M3 10h18"
        IconName.Chart -> "M4 19V9M10 19V5M16 19v-7M22 19H2"
        IconName.Check -> "m5 12 4 4L19 6"
        IconName.Chevron -> "m9 18 6-6-6-6"
        IconName.Clock -> circle(12.0, 12.0, 9.0) + "M12 7v5l3 2"
        IconName.Close -> "M18 6 6 18M6 6l12 12"
        IconName.Flame ->
            "M12 22c4 0 7-3 7-7 0-3-2-6-5-9 .2 3-1 4-2 5-1-3-3-5-3-8-3 3-4 7-4 11 0 5 3 8 7 8Z"
        IconName.Home -> "m3 11 9-8 9 8M5 10v11h14V10M9 21v-7h6v7"
        IconName.Plus -> "M12 5v14M5 12h14"
        IconName.Settings ->
            circle(12.0, 12.0, 3.0) +
                    "M19.4 15a1.7 1.7 0 0 0 .3 1.9l.1.1-2.8 2.8-.1-.1a1.7 1.7 0 0 0-1.9-.3 1.7 1.7 0 0 0-1 1.6v.2h-4V21a1.7 1.7 0 0 0-1-1.6 1.7 1.7 0 0 0-1.9.3l-.1.1L4.2 17l.1-.1a1.7 1.7 0 0 0 .3-1.9A1.7 1.7 0 0 0 3 14H2.8v-4H3a1.7 1.7 0 0 0 1.6-1 1.7 1.7 0 0 0-.3-1.9L4.2 7 7 4.2l.1.1a1.7 1.7 0 0 0 1.9.3 1.7 1.7 0 0 0 1-1.6v-.2h4V3a1.7 1.7 0 0 0 1 1.6 1.7 1.7 0 0 0 1.9-.3l.1-.1L19.8 7l-.1.1a1.7 1.7 0 0 0-.3 1.9 1.7 1.7 0 0 0 1.6 1h.2v4H21a1.7 1.7 0 0 0-1.6 1Z"
        IconName.Sparkle ->
            "m12 3 1.2 4.2L17 9l-3.8 1.8L12 15l-1.2-4.2L7 9l3.8-1.8L12 3ZM5 15l.7 2.3L8 18l-2.3.7L5 21l-.7-2.3L2 18l2.3-.7L5 15Z"
        IconName.Target ->
            circle(12.0, 12.0, 9.0) + circle(12.0, 12.0, 5.0) + circle(12.0, 12.0, 1.0)
        IconName.Trash ->
            "M4 7h16M9 7V4h6v3M7 7l1 14h8l1-14M10 11v6M14 11v6"
        IconName.Volume ->
            "M11 5 6.5 9H3v6h3.5L11 19V5Z" + "M15 9a4 4 0 0 1 0 6M18 6a8 8 0 0 1 0 12"
    }
}

private val iconCache = HashMap<IconName, ImageVector>()

private fun vectorOf(name: IconName): ImageVector =
    iconCache.getOrPut(name) {
        ImageVector.Builder(
            name = name.name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(
            pathData = PathParser().parsePathString(IconPaths.of(name)).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ).build()
    }

@Composable
fun WIcon(
    name: IconName,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = vectorOf(name),
        contentDescription = null,
        modifier = modifier.size(size),
        tint = tint
    )
}
