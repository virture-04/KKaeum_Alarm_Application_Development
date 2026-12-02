package com.example.myalarm.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** 웹 화면(깨움)에서 쓰던 색을 그대로 옮긴 팔레트 */
object WakeColors {
    val Ivory = Color(0xFFFFFAF0)
    val IvoryMuted = Color(0xFFF6EFDF)
    val IvoryDeep = Color(0xFFE9DFCC)

    val Green = Color(0xFF15966A)
    val GreenDark = Color(0xFF0F7F59)
    val GreenBright = Color(0xFF27A878)
    val Deep = Color(0xFF173D30)
    val LightMint = Color(0xFFB9D4C9)

    val Ink = Color(0xFF1D2924)
    val Muted = Color(0xFF8A9891)
    val Subtle = Color(0xFF6F7D76)

    val Border = Color(0xFFE7E1D5)
    val BorderMint = Color(0xFFE4ECE8)
    val Divider = Color(0xFFEDF1EF)

    val Mint = Color(0xFFE8F6F0)
    val MintSoft = Color(0xFFF1F7F4)

    val Red = Color(0xFFE06454)
    val RedDark = Color(0xFFC65345)
    val RedBg = Color(0xFFFFF0ED)

    val Blue = Color(0xFF5771BB)
    val BlueBg = Color(0xFFEAF0FF)
    val Amber = Color(0xFF9A6D25)

    val ToggleOff = Color(0xFFD8D6E0)
}

@Composable
fun WakeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = WakeColors.Green,
            onPrimary = Color.White,
            background = WakeColors.Ivory,
            onBackground = WakeColors.Ink,
            surface = Color.White,
            onSurface = WakeColors.Ink
        ),
        content = content
    )
}
