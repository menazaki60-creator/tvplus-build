package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One pattern for every dialog and panel in the app: the surface takes focus on its first
 * control the moment it opens, so the d-pad always has somewhere to go.
 *
 * Attach the returned requester to the first focusable control with `Modifier.focusRequester(...)`.
 * Compose's own focus search is not reliable here: a dialog that opens with no focused child
 * leaves the remote pressing into the screen behind it, which is exactly the bug this replaces.
 */
@Composable
fun rememberOpenFocus(key: Any? = Unit): FocusRequester {
    val requester = remember(key) { FocusRequester() }
    LaunchedEffect(key) {
        // Two frames: one for the dialog window to exist, one for its content to be laid out.
        withFrameNanos { }
        withFrameNanos { }
        runCatching { requester.requestFocus() }
    }
    return requester
}

/**
 * A ring the remote can actually see. Material's own buttons show a ripple, not a focus
 * outline, so on a TV a focused button looks exactly like an unfocused one. Every control
 * inside a dialog uses this so the ring is visible on the surface that took focus.
 */
fun Modifier.tvFocusRing(
    shape: Shape = RectangleShape,
    color: Color = Color.White,
    width: Dp = 2.dp,
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    onFocusChanged { focused = it.isFocused }
        .then(if (focused) Modifier.border(width, color, shape) else Modifier)
}
