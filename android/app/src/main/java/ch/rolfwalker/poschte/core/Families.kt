package ch.rolfwalker.poschte.core

/**
 * The 16 catalogue categories are grouped into six harmonised colour families, so that the list stays calm.
 * Colours are ARGB; [bg]/[text] for the light theme, [darkBg]/[darkText] for the dark one.
 */
enum class Family(val bg: Long, val text: Long, val darkBg: Long, val darkText: Long) {
    GREEN(0xFFDDEFD0, 0xFF1B3A10, 0xFF2C4A22, 0xFFCFEBBF),
    BLUE(0xFFD8E6FA, 0xFF0C2D57, 0xFF27405F, 0xFFCFE0FA),
    YELLOW(0xFFF8E6C4, 0xFF4A3000, 0xFF55411A, 0xFFF6DFAE),
    PINK(0xFFF9D9DC, 0xFF511422, 0xFF5A2D35, 0xFFF7D3D8),
    VIOLET(0xFFE4DEF8, 0xFF2A1E5C, 0xFF3E3566, 0xFFE0D8FA),
    TEAL(0xFFD2EDEA, 0xFF06403C, 0xFF1E4A47, 0xFFC5ECE7);

    fun background(night: Boolean) = if (night) darkBg else bg
    fun content(night: Boolean) = if (night) darkText else text

    companion object {
        private val byCategory = mapOf(
            "Früchte und Gemüse" to GREEN, "Gewürze und Saucen" to GREEN, "Werkzeug und Garten" to GREEN,
            "Milchprodukte und Eier" to BLUE, "Tiefkühlprodukte" to BLUE,
            "Brot und Backwaren" to YELLOW, "Vorrat" to YELLOW, "Süsses und Snacks" to YELLOW,
            "Fleisch und Fisch" to PINK, "Baby und Tier" to PINK,
            "Getränke" to VIOLET, "Büro und Hobby" to VIOLET, "Elektronik und Technik" to VIOLET,
            "Haushalt" to TEAL, "Hygiene" to TEAL, "Geschirr und Küche" to TEAL,
        )

        /** The family of a category; null for unknown categories and own items (they stay neutral). */
        fun of(category: String): Family? = byCategory[category]
    }
}

/** One part of the segmented progress bar: all items of a family, of which [done] are bought. */
data class FamilySegment(val family: Family?, val total: Int, val done: Int)

object Progress {
    /** Segments in the order of the aisles; [open] and [bought] are the items of the list. */
    fun segments(open: List<Item>, bought: List<Item>): List<FamilySegment> {
        val all = open.map { it to false } + bought.map { it to true }
        return all.groupBy { Family.of(it.first.category) }
            .map { (family, items) -> FamilySegment(family, items.size, items.count { it.second }) }
            .sortedBy { it.family?.ordinal ?: 99 }
    }

    /** The estimated total as "CHF 63.40", or null if no open item has a price. */
    fun estimate(open: List<Item>): String? =
        open.sumOf { it.price.coerceAtLeast(0) }.takeIf { it > 0 }?.let { Format.price(it) }
}

/** How the list is shown. */
enum class ViewMode(val key: String, val label: String) {
    TILES("kacheln", "Kacheln"), LIST("liste", "Liste"), NOTE("zettel", "Zettel");

    companion object {
        /**
         * The stored choice, or, if the new setting was never written, the old boolean "kacheln"
         * (true = tiles, false = note); tiles is the default.
         */
        fun resolve(stored: String?, legacyTiles: Boolean?): ViewMode =
            entries.firstOrNull { it.key == stored } ?: if (legacyTiles == false) NOTE else TILES
    }
}
