package ch.rolfwalker.poschte

import ch.rolfwalker.poschte.core.Aisle
import ch.rolfwalker.poschte.core.Api
import ch.rolfwalker.poschte.core.Cache
import ch.rolfwalker.poschte.core.Catalog
import ch.rolfwalker.poschte.core.Format
import ch.rolfwalker.poschte.core.Frequent
import ch.rolfwalker.poschte.core.History
import ch.rolfwalker.poschte.core.Plan
import ch.rolfwalker.poschte.core.Item
import ch.rolfwalker.poschte.core.JoinLink
import ch.rolfwalker.poschte.core.Op
import ch.rolfwalker.poschte.core.Person
import ch.rolfwalker.poschte.core.ShopList
import ch.rolfwalker.poschte.core.Snapshot
import ch.rolfwalker.poschte.core.parseRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class LogicTest {
    private val code = "AbCdEf012345-_xyz"

    @Test fun readsInvitations() {
        assertEquals("https://poschte.example.ch", JoinLink.parse("https://poschte.example.ch/join#$code", false)?.server)
        assertEquals(code, JoinLink.parse(" poschte://join?server=https://poschte.example.ch#$code ", false)?.code)
        assertEquals("http://10.0.2.2:5299", JoinLink.parse("http://10.0.2.2:5299/join#$code", true)?.server)
    }

    @Test fun refusesDoubtfulInvitations() {
        assertNull(JoinLink.parse("http://poschte.example.ch/join#$code", false))
        assertNull(JoinLink.parse("https://poschte.example.ch@evil.example/join#$code", false))
        assertNull(JoinLink.parse("https://poschte.example.ch/anders#$code", false))
        assertNull(JoinLink.parse("https://poschte.example.ch/join", false))
        assertNull(JoinLink.parse("irgendwas", false))
    }

    @Test fun waitingChangesLieOnTopOfTheServerState() {
        val server = Snapshot(lists = listOf(ShopList("l", "Einkauf", "g")))
        val item = Item("i", "l", "Milch", addedAt = "2026-12-05T10:00:00Z")
        val cache = Cache(server, listOf(Op.Put(item), Op.Bought("i", true, "anna", "2026-12-05T10:05:00Z")))
        assertTrue(cache.view.open("l").isEmpty())
        assertEquals("anna", cache.view.bought("l").single().boughtBy)
        // Survives being stored.
        assertEquals(cache, Api.json.decodeFromString<Cache>(Api.json.encodeToString(cache)))
        // A change for a list that is gone is dropped from view.
        assertTrue(Cache(Snapshot(), listOf(Op.Put(item))).view.items.isEmpty())
    }

    @Test fun findsSwissWords() {
        assertEquals("Rüebli", Catalog.search("ruebli").first().name)
        assertEquals("Härdöpfel", Catalog.search("härd").first().name)
        assertTrue(Catalog.entries.size >= 250)
        assertEquals(Catalog.entries.size, Catalog.entries.map { it.category to it.name }.toSet().size)
    }

    @Test fun everyCatalogItemHasAPicture() {
        val missing = Catalog.entries.filter { !File("src/main/assets/artikel/${it.image}.webp").exists() }
        assertEquals(emptyList<String>(), missing.map { it.name })
    }

    @Test fun everyAvatarHasAPicture() {
        assertEquals(20, Person.avatars.size)
        assertTrue(Person.avatars.all { File("src/main/assets/avatare/$it.webp").exists() })
    }

    @Test fun findsTheApkOfARelease() {
        val json = """{"assets":[{"name":"icon.png","browser_download_url":"https://github.com/x/icon.png"},
            {"name":"poschte-0.2.0-2026120601.apk","browser_download_url":"https://github.com/x/a.apk","size":5}]}"""
        assertEquals(2026120601L, parseRelease(json)?.code)
        assertNull(parseRelease("""{"assets":[]}"""))
    }

    @Test fun oftenNeededCountsPurchasesAndFillsUp() {
        fun item(id: String, name: String, boughtAt: String?) =
            Item(id = id, listId = "l", name = name, boughtAt = boughtAt)
        val data = Snapshot(
            items = listOf(
                item("1", "Hefe", "2026-12-01T10:00:00Z"),
                item("2", "Zwetschgen", "2026-12-01T10:00:00Z"),
                item("3", "zwetschgen", "2026-12-02T10:00:00Z"),
                item("4", "Milch", null),
            ),
        )
        val often = Frequent.of(data, "l", 4)
        assertEquals(listOf("zwetschgen", "Hefe", "Milch", "Brot"), often.map { it.entry.name })
        assertEquals(listOf(false, false, true, false), often.map { it.onList })
    }

    @Test fun everyBasicIsInTheCatalog() {
        assertEquals(emptyList<String>(), Frequent.basics.filter { Catalog.exact(it) == null })
    }

    @Test fun everyCategoryHasItsColourAndPicture() {
        assertEquals(Catalog.categories.dropLast(1), Aisle.all.map { it.category })
        assertEquals(emptyList<String>(), Aisle.all.map { it.image }.filterNot { File("src/main/assets/artikel/$it.webp").exists() })
    }

    @Test fun notFoundStaysOnTheListUntilBought() {
        val server = Snapshot(lists = listOf(ShopList("l", "Einkauf", "g")), items = listOf(Item("i", "l", "Milch")))
        val missing = Cache(server, listOf(Op.Missing("i", true, "anna", "2026-12-05T10:00:00Z")))
        assertEquals("anna", missing.view.open("l").single().missingBy)
        // Editing keeps the mark, buying removes it.
        val edited = missing.copy(pending = missing.pending + Op.Put(Item("i", "l", "Milch", quantity = "2 l")))
        assertEquals("anna", edited.view.items.single().missingBy)
        val bought = edited.copy(pending = edited.pending + Op.Bought("i", true, "ben", "2026-12-05T10:05:00Z"))
        assertNull(bought.view.items.single().missingAt)
        assertEquals(bought, Api.json.decodeFromString<Cache>(Api.json.encodeToString(bought)))
    }

    @Test fun announcementsEndAnHourAfterTheirTime() {
        val data = Snapshot(plans = listOf(Plan("anna", "l", "2026-12-05T16:30:00Z")))
        assertEquals(1, data.plans("l", Instant.parse("2026-12-05T17:29:00Z")).size)
        assertEquals(0, data.plans("l", Instant.parse("2026-12-05T17:31:00Z")).size)
    }

    @Test fun aPassedTimeMeansTomorrow() {
        val now = ZonedDateTime.of(2026, 12, 5, 18, 0, 0, 0, ZoneId.systemDefault()).toInstant()
        assertEquals("19:15", Format.planned(Format.next(19, 15, now).toString(), now))
        assertEquals("morgen 08:00", Format.planned(Format.next(8, 0, now).toString(), now))
    }

    @Test fun historyGroupsByDayAndFindsUmlauts() {
        val items = listOf(
            Item("1", "l", "Rüebli", boughtAt = "2026-12-01T12:00:00Z"),
            Item("2", "l", "Milch", boughtAt = "2026-12-03T12:00:00Z"),
            Item("3", "l", "Brot"),
        )
        assertEquals(listOf("03.12.2026", "01.12.2026"), History.days(items, "").map { it.first })
        assertEquals("Rüebli", History.days(items, "ruebli").single().second.single().name)
    }

    private val today = java.time.LocalDate.of(2026, 12, 23)
    private fun offer(until: String, shop: String = "") = Item("1", "l", "Butter", offer = true, offerUntil = until, offerShop = shop)

    @Test fun formatsAndParsesPrices() {
        assertEquals("CHF 3.49", Format.price(349))
        assertEquals("CHF 3.50", Format.price(350))
        assertEquals("CHF 0.05", Format.price(5))
        assertEquals("CHF 1\u2019234.00", Format.price(123400))
        assertEquals(349, Format.parsePrice("3.49"))
        assertEquals(349, Format.parsePrice(" 3,49 "))
        assertEquals(350, Format.parsePrice("3.5"))
        assertEquals(300, Format.parsePrice("3."))
        assertEquals(50, Format.parsePrice(".5"))
        assertEquals(0, Format.parsePrice(""))
        assertNull(Format.parsePrice("."))
        assertNull(Format.parsePrice("abc"))
        assertEquals("3.49", Format.priceField(349))
        assertEquals("", Format.priceField(0))
        assertTrue(Format.priceTyping("12,3") && !Format.priceTyping("1.234") && !Format.priceTyping("-1"))
    }

    @Test fun describesOffers() {
        assertEquals("24.12.2026", Format.offerDate("2026-12-24"))
        assertEquals("", Format.offerDate(""))
        assertEquals("Aktion bis 31.12.", Format.offerText(offer("2026-12-31"), today))
        assertEquals("Aktion Migros bis 31.12.", Format.offerText(offer("2026-12-31", "Migros"), today))
        assertEquals("Aktion endet heute", Format.offerText(offer("2026-12-23"), today))
        assertEquals("Aktion endet morgen", Format.offerText(offer("2026-12-24"), today))
        assertEquals("Aktion abgelaufen", Format.offerText(offer("2026-12-22"), today))
        assertEquals("Aktion Coop", Format.offerText(offer("", "Coop"), today))
        assertNull(Format.offerText(offer("2026-12-24").copy(offer = false), today))
    }

    @Test fun buildsInfoTotalsAndNotices() {
        val item = offer("2026-12-24", "Migros").copy(quantity = "2", price = 349, urgent = true)
        assertEquals("2, CHF 3.49, Aktion endet morgen, dringend", Format.details(item, today))
        val items = listOf(item, Item("2", "l", "Brot", price = 500), Item("3", "l", "Salz"), Item("4", "l", "Tee"))
        assertEquals("ca. CHF 8.49 \u00b7 2 ohne Preis", Format.totalText(items))
        assertEquals("ca. CHF 8.49", Format.totalText(items.take(2)))
        assertNull(Format.totalText(items.drop(2)))
        val soon = Format.endingSoon(items + offer("2026-12-30"), today)
        assertEquals(listOf("Butter"), soon.map { it.name })
        assertEquals("Aktion endet morgen: Butter (Migros)", Format.endingNotice(item, today))
    }

    @Test fun oldItemsStillLoad() {
        val item = Api.json.decodeFromString<Item>("""{"id":"1","listId":"l","name":"Milch"}""")
        assertEquals(0, item.price)
        assertEquals("", item.offerUntil)
    }
}
