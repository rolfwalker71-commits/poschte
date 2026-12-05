package ch.rolfwalker.poschte.core

/**
 * Every category has its colour, so a tile tells where in the shop the item is. [light] and [dark]
 * are ARGB values for the two themes, [label] and [image] make up its button in the item picker.
 */
data class Aisle(val category: String, val label: String, val image: String, val light: Long, val dark: Long) {
    companion object {
        val all = listOf(
            Aisle("Früchte und Gemüse", "Gemüse", "apfel", 0xFFD6F0C8, 0xFF28422A),
            Aisle("Brot und Backwaren", "Brot", "brot", 0xFFFFE2B8, 0xFF4B3A22),
            Aisle("Milchprodukte und Eier", "Milch", "milch", 0xFFD3E9FB, 0xFF22384F),
            Aisle("Fleisch und Fisch", "Fleisch", "poulet", 0xFFFFD6CF, 0xFF4F2A29),
            Aisle("Tiefkühlprodukte", "Gefroren", "glace", 0xFFD2F1F2, 0xFF1F4245),
            Aisle("Vorrat", "Vorrat", "spaghetti", 0xFFFFEFA6, 0xFF474019),
            Aisle("Gewürze und Saucen", "Gewürze", "salz", 0xFFF6E0C9, 0xFF48341F),
            Aisle("Getränke", "Getränke", "mineralwasser", 0xFFD9E0FF, 0xFF2B3158),
            Aisle("Süsses und Snacks", "Süsses", "schoggi", 0xFFF6D9EE, 0xFF4A2742),
            Aisle("Haushalt", "Haushalt", "wcpapier", 0xFFE8DDF8, 0xFF3A2D55),
            Aisle("Hygiene", "Hygiene", "zahnpasta", 0xFFD5F2E6, 0xFF1F4436),
            Aisle("Baby und Tier", "Baby, Tier", "windeln", 0xFFFFE0D2, 0xFF4C3026),
            Aisle("Geschirr und Küche", "Küche", "teller", 0xFFE6EDCB, 0xFF3A4021),
            Aisle("Elektronik und Technik", "Technik", "ladekabel", 0xFFDDE5EE, 0xFF2D3844),
            Aisle("Werkzeug und Garten", "Werkzeug", "hammer", 0xFFE9E2D4, 0xFF3E382B),
            Aisle("Büro und Hobby", "Hobby", "kugelschreiber", 0xFFFADCE2, 0xFF482A31),
        )
        private val other = Aisle("Andere", "Andere", "", 0xFFEEEAF2, 0xFF332B3D)

        fun of(category: String): Aisle = all.firstOrNull { it.category == category } ?: other
    }
}
