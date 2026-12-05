package ch.rolfwalker.poschte.core

/** An item for the "often needed" widget and whether it is on the list already. */
data class Often(val entry: Entry, val onList: Boolean)

object Frequent {
    /** Fills the places for which the list has no history yet. */
    val basics = listOf("Milch", "Brot", "Eier", "Butter", "Bananen", "Rüebli", "Käse", "WC-Papier", "Tomaten", "Äpfel")

    /**
     * What this list buys most, from the purchases the server still sends. Only purchases count,
     * so tapping a tile does not move the tiles around.
     */
    fun of(data: Snapshot, listId: String, count: Int): List<Often> {
        val often = data.bought(listId)
            .groupBy { it.name.lowercase() }.values
            .sortedWith(compareByDescending<List<Item>> { it.size }.thenBy { it.first().name.lowercase() })
            .map { with(it.first()) { Entry(name, category, catalogKey) } }
        val filled = (often + basics.mapNotNull { Catalog.exact(it) }).distinctBy { it.name.lowercase() }.take(count)
        val open = data.open(listId).map { it.name.lowercase() }.toSet()
        return filled.map { Often(it, it.name.lowercase() in open) }
    }
}
