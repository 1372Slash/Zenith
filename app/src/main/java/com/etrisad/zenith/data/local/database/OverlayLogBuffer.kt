package com.etrisad.zenith.data.local.database

import java.text.SimpleDateFormat
import java.util.*

data class OverlayLogEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val level: Level,
    val tag: String,
    val message: String
) {
    enum class Level { D, I, W, E }

    fun format(): String {
        val sdf = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
        return "${sdf.format(Date(timestamp))} ${level.name} $tag: $message"
    }
}

object OverlayLogBuffer {
    private const val MAX_ENTRIES = 350
    private val lock = Any()
    private val entries = ArrayDeque<OverlayLogEntry>(32)

    fun d(tag: String, message: String) {
        add(OverlayLogEntry(level = OverlayLogEntry.Level.D, tag = tag, message = message))
    }

    fun w(tag: String, message: String) {
        add(OverlayLogEntry(level = OverlayLogEntry.Level.W, tag = tag, message = message))
    }

    fun e(tag: String, message: String) {
        add(OverlayLogEntry(level = OverlayLogEntry.Level.E, tag = tag, message = message))
    }

    private fun add(entry: OverlayLogEntry) {
        synchronized(lock) {
            if (entries.size >= MAX_ENTRIES) {
                entries.removeFirst()
            }
            entries.addLast(entry)
        }
    }

    fun getAll(): List<OverlayLogEntry> = synchronized(lock) { entries.toList() }

    fun getFiltered(tag: String? = null, level: OverlayLogEntry.Level? = null): List<OverlayLogEntry> {
        return synchronized(lock) {
            entries.filter { e ->
                (tag == null || e.tag == tag) && (level == null || e.level == level)
            }
        }
    }

    fun clear() = synchronized(lock) { entries.clear() }

    fun trimTo(maxKeep: Int = 100) {
        synchronized(lock) {
            val target = maxKeep.coerceAtLeast(0)
            while (entries.size > target) {
                entries.removeFirst()
            }
        }
    }

    fun copyAll(): String {
        val snapshot = getAll()
        val sb = StringBuilder()
        sb.appendLine("=== Zenith Overlay Log Dump ===")
        sb.appendLine("Date: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")
        sb.appendLine("Entries: ${snapshot.size}")
        sb.appendLine("================================")
        snapshot.forEach { sb.appendLine(it.format()) }
        return sb.toString()
    }

    fun copyFiltered(tag: String): String {
        val filtered = getFiltered(tag = tag)
        val sb = StringBuilder()
        sb.appendLine("=== Zenith Log: $tag ===")
        sb.appendLine("Entries: ${filtered.size}")
        sb.appendLine("==========================")
        filtered.forEach { sb.appendLine(it.format()) }
        return sb.toString()
    }
}
