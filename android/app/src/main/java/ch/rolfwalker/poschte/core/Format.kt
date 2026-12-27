package ch.rolfwalker.poschte.core

import java.time.Instant
import java.time.LocalDate
import java.math.BigDecimal
import java.math.RoundingMode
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

    // ---------- Prices and offers ----------

    /** "CHF 3.49": Swiss format, always two decimals, a typographic apostrophe groups thousands. */
    fun price(cents: Int): String {
        val whole = (cents / 100).toString().reversed().chunked(3).joinToString("\u2019").reversed()
        return "CHF %s.%02d".format(whole, cents % 100)
    }

    /** "2.40": the price without the currency, for the small price on tiles and rows. */
    fun priceShort(cents: Int): String = price(cents).removePrefix("CHF ")

    private val priceInput = Regex("""\d{0,6}([.,]\d{0,2})?""")

    /** Whether the text can still grow into a price while typing. */
    fun priceTyping(text: String) = priceInput.matches(text)

    /** "3.49", "3,49" or "3" to Rappen; blank is 0 (unknown); anything else is null. */
    fun parsePrice(text: String): Int? {
        val t = text.trim().replace(',', '.')
        if (t.isEmpty()) return 0
        if (!priceInput.matches(t) || t.none { it.isDigit() }) return null
        return BigDecimal(t.trimEnd('.').ifEmpty { "0" }.let { if (it.startsWith(".")) "0$it" else it })
            .setScale(2, RoundingMode.HALF_UP).movePointRight(2).toInt()
    }

    /** What goes into the price field: "3.49", or empty for unknown. */
    fun priceField(cents: Int) = if (cents <= 0) "" else "%d.%02d".format(cents / 100, cents % 100)

    private val day = DateTimeFormatter.ofPattern("dd.MM.")

    private fun day(iso: String): LocalDate? = runCatching { LocalDate.parse(iso) }.getOrNull()

    /** "24.12.2026" from a stored "2026-12-24"; empty if there is none. */
    fun offerDate(iso: String): String = day(iso)?.format(date).orEmpty()

    /** Days until the offer ends (0 = today, negative = over); null without a valid date. */
    fun offerDays(item: Item, today: LocalDate = LocalDate.now()): Long? =
        if (!item.offer) null else day(item.offerUntil)?.let { java.time.temporal.ChronoUnit.DAYS.between(today, it) }

    /** "Aktion", "Aktion Migros bis 24.12.", "Aktion endet morgen", "Aktion abgelaufen". */
    fun offerText(item: Item, today: LocalDate = LocalDate.now(), withShop: Boolean = true): String? {
        if (!item.offer) return null
        val shop = if (withShop) item.offerShop.trim() else ""
        val until = day(item.offerUntil) ?: return if (shop.isEmpty()) "Aktion" else "Aktion $shop"
        return when (val left = offerDays(item, today)) {
            null -> "Aktion"
            0L -> "Aktion endet heute"
            1L -> "Aktion endet morgen"
            else -> if (left < 0) "Aktion abgelaufen" else "Aktion " + (if (shop.isEmpty()) "" else "$shop ") + "bis " + until.format(day)
        }
    }

    /** The short info line of a tile or note line: quantity, price, offer, then the rest. */
    fun details(item: Item, today: LocalDate = LocalDate.now()): String = listOfNotNull(
        item.quantity.ifBlank { null },
        item.price.takeIf { it > 0 }?.let { price(it) },
        // The shop is left out here: the line is short, and the shop is in the sheet and in the expiry notice.
        offerText(item, today, withShop = false),
        item.note.ifBlank { null },
        "dringend".takeIf { item.urgent },
        "wenn\u2019s passt".takeIf { item.optional },
    ).joinToString(", ")

    /** Sum of the known prices and how many items have none. */
    fun total(items: List<Item>): Pair<Int, Int> = items.sumOf { it.price } to items.count { it.price <= 0 }

    /** "ca. CHF 23.40" and "ca. CHF 23.40 \u00b7 2 ohne Preis"; null if no item has a price. */
    fun totalText(items: List<Item>): String? {
        val (sum, without) = total(items)
        if (sum <= 0) return null
        return "ca. " + price(sum) + if (without > 0) " \u00b7 $without ohne Preis" else ""
    }

    /** Open items whose offer ends today or tomorrow, soonest first. */
    fun endingSoon(items: List<Item>, today: LocalDate = LocalDate.now()): List<Item> =
        items.filter { offerDays(it, today) in 0L..1L }.sortedBy { offerDays(it, today) }

    /** "Aktion endet morgen: Butter (Migros)". */
    fun endingNotice(item: Item, today: LocalDate = LocalDate.now()): String =
        (offerText(item, today) ?: "Aktion") + ": " + item.name + item.offerShop.trim().let { if (it.isEmpty()) "" else " ($it)" }
}
