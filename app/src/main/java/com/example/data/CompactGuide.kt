package com.example.data

import java.io.File
import java.io.RandomAccessFile

/**
 * The compact guide, read by slice instead of parsed whole.
 *
 * The builder writes one line per programme, sorted by channel, and an index beside it: for each
 * channel, the byte offset and length of its slice in the decompressed file. Opening the guide is
 * then reading a nine-kilobyte index; showing a row is reading that channel's slice, a few
 * kilobytes, and nothing else. A twelve-row screen touches twelve slices, not four hundred
 * channels, and nothing is parsed while the screen is up.
 *
 * A guide the user adds himself has no index. That path keeps the walk-once-and-cache route.
 */
class CompactGuide private constructor(
    private val guideFile: File,
    private val slicesById: Map<String, Slice>,
    private val slicesByKey: Map<String, Slice>,
    private val displayNames: Map<String, String>,
) {

    /** One channel's programmes: where they start in the decompressed file, and how many. */
    data class Slice(val offset: Int, val length: Int, val lines: Int)

    private val loaded = HashMap<String, List<Programme>>(64)
    private val keyCache = HashMap<String, String>(64)

    /** How many of these channels this guide has anything for. */
    fun covers(channels: List<Channel>): Int = channels.count { resolve(it) != null }

    /** The programmes for one channel, read from its slice the first time it is asked for. */
    fun programmesFor(channel: Channel): List<Programme> {
        val slice = resolve(channel) ?: return emptyList()
        val id = channel.tvgId.trim().lowercase().ifEmpty { channel.rawName }
        loaded[id]?.let { return it }
        val programmes = readSlice(slice, id)
        loaded[id] = programmes
        return programmes
    }

    private fun resolve(channel: Channel): Slice? {
        val id = channel.tvgId.trim().lowercase()
        if (id.isNotEmpty()) slicesById[id]?.let { return it }
        return slicesByKey[NameCleaner.epgMatchKey(channel.rawName)]
    }

    private fun readSlice(slice: Slice, channelId: String): List<Programme> {
        val bytes = ByteArray(slice.length)
        runCatching {
            RandomAccessFile(guideFile, "r").use { file ->
                file.seek(slice.offset.toLong())
                file.readFully(bytes)
            }
        }.onFailure { return emptyList() }
        val text = String(bytes, Charsets.UTF_8)
        val out = ArrayList<Programme>(slice.lines.coerceAtLeast(4))
        for (line in text.split('\n')) {
            if (line.isEmpty()) continue
            val parts = line.split('\t', limit = 6)
            if (parts.size < 5) continue
            val start = parts[1].toLongOrNull() ?: continue
            val stop = parts[2].toLongOrNull() ?: continue
            if (stop <= start) continue
            val display = parts[3].ifEmpty { parts[0] }
            out.add(
                Programme(
                    id = "epg_${parts[0]}_$start",
                    channelMatchKey = keyCache.getOrPut(display) { NameCleaner.epgMatchKey(display) },
                    title = parts[4],
                    // Only what the guide says. Nothing is written in for it.
                    description = parts.getOrNull(5).orEmpty(),
                    startMs = start,
                    endMs = stop,
                    epgChannelId = parts[0],
                ),
            )
        }
        return out
    }

    companion object {
        /**
         * Builds a reader from the decompressed guide file and the index text. The index is one
         * line per channel: id, byte offset, byte length, line count, display name.
         */
        fun open(guideFile: File, indexText: String): CompactGuide? {
            if (!guideFile.exists() || guideFile.length() == 0L) return null
            val byId = HashMap<String, Slice>(1024)
            val byKey = HashMap<String, Slice>(1024)
            val names = HashMap<String, String>(1024)
            for (line in indexText.lineSequence()) {
                if (line.isEmpty() || line.startsWith("#")) continue
                val parts = line.split('\t', limit = 5)
                if (parts.size < 4) continue
                val channelId = parts[0].trim()
                val offset = parts[1].toIntOrNull() ?: continue
                val length = parts[2].toIntOrNull() ?: continue
                val lines = parts[3].toIntOrNull() ?: continue
                if (channelId.isEmpty() || length <= 0) continue
                val slice = Slice(offset, length, lines)
                byId[channelId.lowercase()] = slice
                val display = parts.getOrNull(4).orEmpty()
                if (display.isNotEmpty()) {
                    names[channelId] = display
                    byKey[NameCleaner.epgMatchKey(display)] = slice
                }
            }
            if (byId.isEmpty()) return null
            return CompactGuide(guideFile, byId, byKey, names)
        }
    }
}
