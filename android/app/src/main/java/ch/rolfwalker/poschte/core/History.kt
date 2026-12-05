package ch.rolfwalker.poschte.core

/** What was bought, by day: answers "when did we last buy this, and who did?". */
object History {
    private fun fold(text: String) = text.trim().lowercase()
        .replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("é", "e").replace("è", "e")
        .replace("ue", "u").replace("ae", "a").replace("oe", "o")

    /** Newest first, grouped by the date dd.mm.yyyy; "ruebli" finds "Rüebli". */
    fun days(items: List<Item>, query: String): List<Pair<String, List<Item>>> {
        val wanted = fold(query)
        return items.filter { it.boughtAt != null && (wanted.isEmpty() || fold(it.name).contains(wanted)) }
            .sortedByDescending { it.boughtAt }
            .groupBy { Format.date(it.boughtAt.orEmpty()) }
            .toList()
    }
}
