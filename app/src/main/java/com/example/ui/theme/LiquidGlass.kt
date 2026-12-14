package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

val liquidGlassBlurSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

object LiquidGlass {
    fun fillColor(dark: Boolean, blurred: Boolean): Color {
        return if (dark) {
            Color(0xFF191D1A).copy(alpha = if (blurred) 0.44f else 0.88f)
        } else {
            Color(0xFFFAF8F2).copy(alpha = if (blurred) 0.52f else 0.92f)
        }
    }

    fun hazeStyle(dark: Boolean): HazeStyle {
        val tintColor = if (dark) {
            Color(0xFF191D1A).copy(alpha = 0.36f)
        } else {
            Color(0xFFFAF8F2).copy(alpha = 0.42f)
        }
        return HazeStyle(
            backgroundColor = Color.Transparent,
            tint = HazeTint(tintColor),
            blurRadius = 22.dp,
            noiseFactor = 0.02f
        )
    }

    fun rimBrush(dark: Boolean): Brush {
        val stops = if (dark) {
            arrayOf(
                0.0f to Color.White.copy(alpha = 0.34f),
                0.45f to Color.White.copy(alpha = 0.14f),
                1.0f to Color.White.copy(alpha = 0.05f)
            )
        } else {
            arrayOf(
                0.0f to Color.White.copy(alpha = 0.92f),
                0.45f to Color.White.copy(alpha = 0.48f),
                1.0f to Color.White.copy(alpha = 0.18f)
            )
        }
        return Brush.linearGradient(
            colorStops = stops,
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        )
    }

    fun sheenBrush(dark: Boolean): Brush {
        val topAlpha = if (dark) 0.07f else 0.24f
        return Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = topAlpha),
                0.48f to Color.Transparent
            )
        )
    }
}

fun Modifier.liquidGlass(
    shape: Shape,
    hazeState: HazeState?,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    val dark = LocalIsDarkTheme.current
    val isPressed by (interactionSource?.collectIsPressedAsState()
        ?: remember { mutableStateOf(false) })

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f),
        label = "glassPressScale"
    )
    val pressLight by animateFloatAsState(
        targetValue = if (isPressed) 0.12f else 0f,
        animationSpec = tween(durationMillis = 130),
        label = "glassPressLight"
    )

    val activeHazeState = if (liquidGlassBlurSupported) hazeState else null
    val useBlur = activeHazeState != null

    var result = this
    if (interactionSource != null) {
        result = result.graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
    }
    result = result.clip(shape)
    if (activeHazeState != null) {
        result = result.hazeEffect(
            state = activeHazeState,
            style = LiquidGlass.hazeStyle(dark)
        )
    }
    result
        .background(color = LiquidGlass.fillColor(dark = dark, blurred = useBlur), shape = shape)
        .drawBehind {
            drawRect(brush = LiquidGlass.sheenBrush(dark))
            if (pressLight > 0f) {
                drawRect(color = Color.White.copy(alpha = pressLight))
            }
        }
        .border(width = 1.dp, brush = LiquidGlass.rimBrush(dark), shape = shape)
}
