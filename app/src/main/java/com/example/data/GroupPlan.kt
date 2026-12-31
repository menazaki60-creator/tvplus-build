package com.example.data

/**
 * The user's own arrangement of the playlist's groups: the order he moved them into and the
 * names he gave them. Channels keep the playlist's own group string, so nothing that matches on
 * it — the banner, the guide, hiding — is affected by a rename; only the label changes.
 */
data class GroupEntry(
    val original: String,
    val label: String,
    val count: Int,
)

/** The name shown for a group: his own name if he gave it one, otherwise the playlist's. */
fun groupDisplayName(original: String, settings: AppSettings): String {
    val renamed = settings.groupRenames[original]
    return if (renamed.isNullOrBlank()) original else renamed
}

/**
 * Every group the loaded channels carry, in the playlist's order except for the ones he moved:
 * those come first in his order, and groups he has never touched keep their playlist position
 * after them. Hidden groups never reach here, because their channels are filtered out first.
 */
fun orderedGroupNames(channels: List<Channel>, settings: AppSettings): List<String> {
    val playlistOrder = channels.map { it.group.trim() }.filter { it.isNotEmpty() }.distinct()
    val moved = settings.groupOrder.filter { it in playlistOrder }
    val untouched = playlistOrder.filter { it !in moved }
    return moved + untouched
}

fun groupEntries(channels: List<Channel>, settings: AppSettings): List<GroupEntry> =
    orderedGroupNames(channels, settings).map { group ->
        GroupEntry(
            original = group,
            label = groupDisplayName(group, settings),
            count = channels.count { it.group.trim().equals(group, ignoreCase = true) },
        )
    }

/** The user's order after moving one group a single step up (-1) or down (+1). */
fun movedGroupOrder(
    channels: List<Channel>,
    settings: AppSettings,
    name: String,
    delta: Int,
): List<String> {
    val order = orderedGroupNames(channels, settings).toMutableList()
    val from = order.indexOf(name)
    if (from < 0) return order
    val to = (from + delta).coerceIn(0, order.size - 1)
    if (to == from) return order
    order.removeAt(from)
    order.add(to, name)
    return order
}
