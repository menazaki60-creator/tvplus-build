package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester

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
