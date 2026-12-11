package com.etrisad.zenith.data.local.database

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UsageGraphLogEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val level: Level,
    val tag: String,
    val message: String
) {
    enum class Level { D, W, E }

    fun format(): String {
        val sdf = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
        return "${sdf.format(Date(timestamp))} ${level.name} $tag: $message"
    }
}

object UsageGraphLogBuffer {
    private const val MAX_ENTRIES = 500
    private val lock = Any()
    private val entries = ArrayDeque<UsageGraphLogEntry>(32)

    fun d(tag: String, message: String) {
        add(UsageGraphLogEntry(level = UsageGraphLogEntry.Level.D, tag = tag, message = message))
    }

    fun w(tag: String, message: String) {
        add(UsageGraphLogEntry(level = UsageGraphLogEntry.Level.W, tag = tag, message = message))
    }

    fun e(tag: String, message: String) {
        add(UsageGraphLogEntry(level = UsageGraphLogEntry.Level.E, tag = tag, message = message))
    }

    private fun add(entry: UsageGraphLogEntry) {
        synchronized(lock) {
            if (entries.size >= MAX_ENTRIES) {
                entries.removeFirst()
            }
            entries.addLast(entry)
        }
    }

    fun getAll(): List<UsageGraphLogEntry> = synchronized(lock) { entries.toList() }

    fun getFiltered(tag: String? = null, level: UsageGraphLogEntry.Level? = null): List<UsageGraphLogEntry> {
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
        sb.appendLine("=== Zenith Usage Graph Log Dump ===")
        sb.appendLine("Date: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")
        sb.appendLine("Entries: ${snapshot.size}")
        sb.appendLine("Legend: <date>:t=<shown bar total>,db=<database TOTAL or ->,sys=<system TOTAL or ->")
        sb.appendLine("        ,ZERO_BUT_SYS marks a bar showing 0 while system usage has data for that day")
        sb.appendLine("===================================")
        snapshot.forEach { sb.appendLine(it.format()) }
        return sb.toString()
    }
}