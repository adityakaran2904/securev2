package com.securecall.data

data class Event(val time: Long, val level: String, val message: String)

/**
 * Capped (100 entries) local security event log. Never records phone numbers, contact names or PINs.
 */
class EventLog(private val store: Store) {

    @Synchronized
    fun add(level: String, message: String) {
        val clean = message.replace('\n', ' ').take(160)
        val lines = store.eventsRaw.lines().filter { it.isNotBlank() }.toMutableList()
        lines += "${System.currentTimeMillis()}|$level|$clean"
        store.eventsRaw = lines.takeLast(MAX).joinToString("\n")
    }

    @Synchronized
    fun all(): List<Event> = store.eventsRaw.lines()
        .filter { it.isNotBlank() }
        .mapNotNull {
            val p = it.split("|", limit = 3)
            if (p.size == 3) Event(p[0].toLongOrNull() ?: 0L, p[1], p[2]) else null
        }
        .reversed()

    companion object { private const val MAX = 100 }
}
