package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GroupEntry
import com.example.ui.i18n.tr
import com.example.ui.theme.TvBorderMuted
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvScrimOverlay
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

/**
 * The one place groups are managed: a list of his groups, each opening rename, move and hide,
 * plus the hidden ones with a way back. Reachable from the group column and from Settings, and
 * driven entirely by the remote: every row here is a focusable d-pad target.
 */
@Composable
fun GroupManager(
    entries: List<GroupEntry>,
    hiddenGroups: Set<String>,
    // Hidden channels live here too: this panel is where hiding happens, so it is where the way
    // back belongs. Each pair is the channel id and the name to show.
    hiddenChannels: List<Pair<String, String>> = emptyList(),
    onUnhideChannel: (String) -> Unit = {},
    onRename: (String, String) -> Unit,
    onMove: (String, Int) -> Unit,
    onHide: (String) -> Unit,
    onUnhide: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    // The column opens it over the screen; the Settings page shows it in place, no scrim.
    scrim: Boolean = true,
) {
    var actionsFor by remember { mutableStateOf<String?>(null) }
    var renameFor by remember { mutableStateOf<String?>(null) }

    // Every row gets its own requester, and focus goes back to the row he was on whenever a
    // dialog closes. Without that the panel keeps focus while a dialog is open and loses it
    // after, so OK on the list does nothing: both were visible in the device runs.
    val rowFocus = remember(entries.size) { List(entries.size) { androidx.compose.ui.focus.FocusRequester() } }
    var activeIndex by remember { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(actionsFor, renameFor, entries.size) {
        if (actionsFor == null && renameFor == null) {
            androidx.compose.runtime.withFrameNanos { }
            runCatching { rowFocus.getOrNull(activeIndex)?.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (scrim) Modifier.background(TvScrimOverlay) else Modifier)
            .testTag("group_manager"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth(0.9f)
                // A dozen groups overflowed the screen and pushed Close out of reach, so the
                // panel has a ceiling and the list scrolls inside it; Close stays pinned below.
                .heightIn(max = 560.dp)
                .tvPanelCanvas(cornerRadius = 16.dp, fillColor = TvPanelDark, borderColor = TvBorderMuted)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = tr(R.string.settings_groups_title),
                color = TvTextPrimary,
                style = MaterialTheme.typography.titleMedium,
            )
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (entries.isEmpty()) {
                    Text(tr(R.string.groups_empty), color = TvTextMuted, fontSize = 13.sp)
                }
                // Hidden groups sit at the top of the list, always in reach: the device runs never
                // drew them when they hung off the end of the group rows.
                hiddenGroups.forEach { hidden ->
                    GroupManagerRow(
                        tag = "hidden_group_row_${hidden.lowercase().replace(" ", "_")}",
                        title = hidden,
                        subtitle = tr(R.string.unhide),
                        dim = true,
                        onClick = { onUnhide(hidden) },
                    )
                }
                hiddenChannels.forEach { (id, label) ->
                    GroupManagerRow(
                        tag = "hidden_channel_row_${id.lowercase().replace(" ", "_")}",
                        title = label,
                        subtitle = tr(R.string.unhide),
                        dim = true,
                        onClick = { onUnhideChannel(id) },
                    )
                }
                entries.forEachIndexed { index, entry ->
                    GroupManagerRow(
                        tag = "group_row_${entry.original.lowercase().replace(" ", "_")}",
                        title = entry.label,
                        subtitle = "${entry.count}",
                        focusRequester = rowFocus.getOrNull(index),
                        onClick = {
                            activeIndex = index
                            actionsFor = entry.original
                        },
                    )
                }
            }
            GroupManagerRow(
                tag = "group_manager_close",
                title = tr(R.string.close),
                subtitle = "",
                onClick = onClose,
            )
        }

        actionsFor?.let { original ->
            val index = entries.indexOfFirst { it.original == original }
            GroupActionsPanel(
                title = entries.firstOrNull { it.original == original }?.label ?: original,
                items = rememberGroupActionItems(
                    canMoveUp = index > 0,
                    canMoveDown = index >= 0 && index < entries.lastIndex,
                ),
                onDismiss = { actionsFor = null },
                onSelect = { action ->
                    actionsFor = null
                    when (action) {
                        GroupAction.RENAME -> renameFor = original
                        GroupAction.MOVE_UP -> onMove(original, -1)
                        GroupAction.MOVE_DOWN -> onMove(original, 1)
                        GroupAction.HIDE -> onHide(original)
                    }
                },
            )
        }

        renameFor?.let { original ->
            GroupRenameDialog(
                originalName = original,
                currentName = entries.firstOrNull { it.original == original }?.label ?: original,
                onDismiss = { renameFor = null },
                onConfirm = { name ->
                    renameFor = null
                    onRename(original, name)
                },
            )
        }
    }
}

@Composable
private fun GroupManagerRow(
    tag: String,
    title: String,
    subtitle: String,
    dim: Boolean = false,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .testTag(tag)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .tvInteractive(focused = focused, focusScale = 1.01f, onFocusChange = { focused = it }, onClick = onClick)
            .tvPanelCanvas(
                cornerRadius = 10.dp,
                fillColor = if (focused) TvSurface else TvPanelDark,
                borderColor = if (focused) TvCyan else TvBorderSubtle,
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            color = if (dim) TvTextSecondary else TvTextPrimary,
            fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(text = subtitle, color = TvTextMuted, fontSize = 11.sp, maxLines = 1)
    }
}
