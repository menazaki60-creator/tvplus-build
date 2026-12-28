package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TvBackground
import com.example.ui.theme.TvBackgroundDeep
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvFocusGlow
import com.example.ui.theme.TvFocusGlowGradient
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvSurfaceTranslucent
import com.example.ui.theme.TvViolet

/**
 * Full-screen flat backdrop respecting live Theme & Colours configuration.
 */
@Composable
fun TvAmbientBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = TvBackground)
            },
    )
}

/**
 * Draws a flat rounded panel with a crisp border (solid accent border when active/focused).
 */
fun Modifier.tvPanelCanvas(
    cornerRadius: Dp = 14.dp,
    fillColor: Color = TvSurfaceTranslucent,
    borderColor: Color = TvBorderSubtle,
    useGradientBorder: Boolean = false,
    showGlow: Boolean = false,
    glowColorA: Color = TvFocusGlow,
    glowColorB: Color = TvViolet,
    borderWidth: Dp = 1.dp,
    activeBorderWidth: Dp = 1.6.dp,
    fillBrush: Brush? = null,
): Modifier = drawBehind {
    val radiusPx = cornerRadius.toPx()
    val corner = CornerRadius(radiusPx, radiusPx)

    if (fillBrush != null) {
        drawRoundRect(brush = fillBrush, cornerRadius = corner)
    } else {
        drawRoundRect(color = fillColor, cornerRadius = corner)
    }

    if (useGradientBorder || showGlow) {
        val strokeColor = if (glowColorA == TvFocusGlow) TvFocusGlow else glowColorA
        drawRoundRect(
            color = strokeColor,
            cornerRadius = corner,
            style = Stroke(width = activeBorderWidth.toPx()),
        )
    } else {
        drawRoundRect(
            color = borderColor,
            cornerRadius = corner,
            style = Stroke(width = borderWidth.toPx()),
        )
    }
}

/**
 * Draws a flat pill chip background & outline directly on Canvas.
 */
fun Modifier.tvCategoryPillCanvas(
    accentColor: Color,
    isActive: Boolean,
    isFocused: Boolean,
    cornerRadius: Dp = 50.dp,
): Modifier = drawBehind {
    val radiusPx = cornerRadius.toPx()
    val corner = CornerRadius(radiusPx, radiusPx)
    if (isActive || isFocused) {
        drawRoundRect(
            color = accentColor.copy(alpha = if (isActive) 0.20f else 0.12f),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = accentColor.copy(alpha = if (isFocused) 0.95f else 0.78f),
            cornerRadius = corner,
            style = Stroke(width = if (isFocused) 1.6.dp.toPx() else 1.2.dp.toPx()),
        )
    } else {
        drawRoundRect(
            color = TvPanelDark,
            cornerRadius = corner,
        )
        drawRoundRect(
            color = TvBorderSubtle,
            cornerRadius = corner,
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

/**
 * D-pad + touch + click (+ optional long-press OK) interactive modifier with smooth GPU scale on focus.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tvInteractive(
    focused: Boolean,
    focusScale: Float = 1.035f,
    onFocusChange: ((Boolean) -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = if (focused) focusScale else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
        label = "tv_focus_scale",
    )
    val interactionSource = remember { MutableInteractionSource() }
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .onFocusChanged { state ->
            onFocusChange?.invoke(state.isFocused)
        }
        .onKeyEvent { event ->
            val isOkKey = event.key == Key.DirectionCenter ||
                event.key == Key.Enter ||
                event.key == Key.NumPadEnter
            if (isOkKey && onLongClick != null &&
                event.type == KeyEventType.KeyDown &&
                (event.nativeKeyEvent.isLongPress || event.nativeKeyEvent.repeatCount > 0)
            ) {
                onLongClick()
                true
            } else if (isOkKey && event.type == KeyEventType.KeyUp) {
                if (onLongClick != null && event.nativeKeyEvent.isCanceled) {
                    true
                } else {
                    onClick()
                    true
                }
            } else {
                false
            }
        }
        .focusable(interactionSource = interactionSource)
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        )
}
