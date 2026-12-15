package com.example.drishtijava.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class DrishtiSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val minTouchTarget: Dp = 48.dp,
    val buttonHeight: Dp = 56.dp,
    val maxContentWidth: Dp = 640.dp
)

val LocalDrishtiSpacing = staticCompositionLocalOf { DrishtiSpacing() }
