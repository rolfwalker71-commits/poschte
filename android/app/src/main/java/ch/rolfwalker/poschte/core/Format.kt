package ch.rolfwalker.poschte.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object Format {
    private val time = DateTimeFormatter.ofPattern("HH:mm")
    private val dateTime = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

    private fun parse(iso: String) = runCatching { Instant.parse(iso).atZone(ZoneId.systemDefault()) }.getOrNull()

    /** "18:30" today, otherwise "05.12.2026 18:30". */
    fun moment(iso: String, now: Instant = Instant.now()): String {
        val at = parse(iso) ?: return ""
        return if (at.toLocalDate() == now.atZone(at.zone).toLocalDate()) at.format(time) else at.format(dateTime)
    }

    private val date = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /** "17:30" today, "morgen 08:00" the day after, otherwise with the date. */
    fun planned(iso: String, now: Instant = Instant.now()): String {
        val at = parse(iso) ?: return ""
        val today = now.atZone(at.zone).toLocalDate()
        return when (at.toLocalDate()) {
            today -> at.format(time)
            today.plusDays(1) -> "morgen " + at.format(time)
            else -> at.format(dateTime)
        }
    }

    fun time(iso: String): String = parse(iso)?.format(time).orEmpty()

    /** The next time the clock shows this: today, or tomorrow if it has passed. */
    fun next(hour: Int, minute: Int, now: Instant = Instant.now()): Instant {
        val zoned = now.atZone(ZoneId.systemDefault())
        val today = zoned.toLocalDate().atTime(hour, minute).atZone(zoned.zone)
        // A minute of slack: picking the current time means "now".
        return (if (today.toInstant().isBefore(now.minusSeconds(60))) today.plusDays(1) else today).toInstant()
    }

    fun date(iso: String): String = parse(iso)?.format(date).orEmpty()

    fun dateTime(iso: String): String = parse(iso)?.format(dateTime).orEmpty()

    fun recent(iso: String?, hours: Long, now: Instant = Instant.now()): Boolean {
        val at = iso?.let { parse(it) }?.toInstant() ?: return false
        return at.isAfter(now.minusSeconds(hours * 3600))
    }
}
