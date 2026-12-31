package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.i18n.tr
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvScrimOverlay
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextPrimary

/** The three things he can do to a group, reachable from the group column and from Settings. */
object GroupAction {
    const val RENAME = "rename"
    const val MOVE_UP = "move_up"
    const val MOVE_DOWN = "move_down"
    const val HIDE = "hide"
}

@Composable
fun rememberGroupActionItems(canMoveUp: Boolean, canMoveDown: Boolean): List<OptionMenuItem> {
    val rename = tr(R.string.group_rename)
    val up = tr(R.string.group_move_up)
    val down = tr(R.string.group_move_down)
    val hide = tr(R.string.group_hide)
    return remember(canMoveUp, canMoveDown, rename, up, down, hide) {
        buildList {
            add(OptionMenuItem(GroupAction.RENAME, rename, Icons.Rounded.Edit))
            if (canMoveUp) add(OptionMenuItem(GroupAction.MOVE_UP, up, Icons.AutoMirrored.Rounded.ArrowBack))
            if (canMoveDown) add(OptionMenuItem(GroupAction.MOVE_DOWN, down, Icons.AutoMirrored.Rounded.ArrowBack))
            add(OptionMenuItem(GroupAction.HIDE, hide, Icons.Rounded.VisibilityOff))
        }
    }
}

/** The action panel, over a scrim, with the group's own name as the heading. */
@Composable
fun GroupActionsPanel(
    title: String,
    items: List<OptionMenuItem>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TvScrimOverlay)
                .tvInteractive(focused = false, focusScale = 1f, onClick = onDismiss),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth(0.42f)
                .background(TvSurface, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = title, color = TvTextPrimary, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            OptionsMenuPanel(
                items = items,
                onSelect = onSelect,
                onDismiss = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Rename with the remote: the field takes focus, the on-screen keyboard does the typing. */
@Composable
fun GroupRenameDialog(
    originalName: String,
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember(originalName) { mutableStateOf(currentName) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    // The buttons sit under the keyboard, so the remote needs a way from the field to Save.
    val saveFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var fieldFocused by remember { mutableStateOf(true) }
    // The field takes focus as soon as the dialog opens, so the remote types straight into it.
    androidx.compose.runtime.LaunchedEffect(originalName) {
        runCatching { focus.requestFocus() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TvSurface,
        titleContentColor = TvTextPrimary,
        title = { Text(tr(R.string.group_rename_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        // The text field swallows a plain DOWN, so this has to run before it:
                        // preview, not onKeyEvent. Down lands on Save, up returns to the field,
                        // and OK on the field saves, which a remote has to be able to do.
                        Key.DirectionDown -> {
                            runCatching { saveFocus.requestFocus() }
                            true
                        }
                        Key.DirectionUp -> {
                            runCatching { focus.requestFocus() }
                            true
                        }
                        Key.DirectionCenter -> {
                            if (!fieldFocused) false else {
                                onConfirm(text)
                                true
                            }
                        }
                        else -> false
                    }
                },
            ) {
                Text(text = originalName, color = TvTextPrimary.copy(alpha = 0.7f))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(tr(R.string.group_rename_field)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TvCyan,
                        unfocusedBorderColor = TvBorderSubtle,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .onFocusChanged { fieldFocused = it.isFocused },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text) },
                modifier = Modifier.focusRequester(saveFocus).tvFocusRing(RoundedCornerShape(12.dp)),
            ) { Text(tr(R.string.group_rename_save), color = TvCyan) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing(RoundedCornerShape(12.dp))) {
                Text(tr(R.string.cancel), color = TvCyan)
            }
        },
    )
}
