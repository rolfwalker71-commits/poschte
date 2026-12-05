package ch.rolfwalker.poschte.core

import kotlinx.serialization.Serializable

@Serializable data class Person(val id: String, val name: String, val avatar: String = "", val joinedAt: String = "") {
    companion object {
        /** Pictures in assets/avatare: men, women, boys, girls. */
        val avatars = listOf("m", "f", "b", "g").flatMap { group -> (1..5).map { "$group$it" } }
    }
}

@Serializable data class Group(val id: String, val name: String, val ownerId: String, val members: List<Person> = emptyList())

@Serializable data class ShopList(val id: String, val name: String, val groupId: String? = null)

@Serializable data class Item(
    val id: String,
    val listId: String,
    val name: String,
    val category: String = "",
    val catalogKey: String = "",
    val quantity: String = "",
    val note: String = "",
    val urgent: Boolean = false,
    val offer: Boolean = false,
    val optional: Boolean = false,
    val addedBy: String? = null,
    val addedAt: String = "",
    val boughtBy: String? = null,
    val boughtAt: String? = null,
)

@Serializable data class Shopping(val userId: String, val listId: String, val since: String)

@Serializable data class Snapshot(
    val me: Person? = null,
    val groups: List<Group> = emptyList(),
    val lists: List<ShopList> = emptyList(),
    val items: List<Item> = emptyList(),
    val shopping: List<Shopping> = emptyList(),
) {
    fun name(userId: String?): String =
        groups.asSequence().flatMap { it.members }.firstOrNull { it.id == userId }?.name
            ?: me?.takeIf { it.id == userId }?.name ?: "Jemand"

    fun person(userId: String?): Person? =
        groups.asSequence().flatMap { it.members }.firstOrNull { it.id == userId } ?: me?.takeIf { it.id == userId }

    fun open(listId: String) = items.filter { it.listId == listId && it.boughtAt == null }
    fun bought(listId: String) = items.filter { it.listId == listId && it.boughtAt != null }.sortedByDescending { it.boughtAt }

    fun withItem(item: Item) =
        copy(items = if (items.any { it.id == item.id }) items.map { if (it.id == item.id) item else it } else items + item)
    fun withoutItem(id: String) = copy(items = items.filterNot { it.id == id })
    fun withList(list: ShopList) =
        copy(lists = if (lists.any { it.id == list.id }) lists.map { if (it.id == list.id) list else it } else lists + list)
    fun withoutList(id: String) = copy(
        lists = lists.filterNot { it.id == id },
        items = items.filterNot { it.listId == id },
        shopping = shopping.filterNot { it.listId == id },
    )
    fun withoutGroup(id: String): Snapshot =
        lists.filter { it.groupId == id }.fold(copy(groups = groups.filterNot { it.id == id })) { s, l -> s.withoutList(l.id) }
}

/** A change that has not reached the server yet. */
@Serializable sealed interface Op {
    fun applyTo(s: Snapshot): Snapshot

    /** Creates an item or changes its fields; the server treats both alike. */
    @Serializable data class Put(val item: Item) : Op {
        override fun applyTo(s: Snapshot): Snapshot {
            if (s.lists.none { it.id == item.listId }) return s
            val old = s.items.firstOrNull { it.id == item.id }
            // Whether it is bought is not part of Put.
            return s.withItem(item.copy(boughtBy = old?.boughtBy, boughtAt = old?.boughtAt))
        }
    }

    @Serializable data class Bought(val itemId: String, val bought: Boolean, val by: String, val at: String) : Op {
        override fun applyTo(s: Snapshot): Snapshot {
            val item = s.items.firstOrNull { it.id == itemId } ?: return s
            if (bought == (item.boughtAt != null)) return s
            return s.withItem(item.copy(boughtBy = by.takeIf { bought }, boughtAt = at.takeIf { bought }))
        }
    }

    @Serializable data class Delete(val itemId: String) : Op {
        override fun applyTo(s: Snapshot) = s.withoutItem(itemId)
    }
}

/** What is stored on the device: the last state of the server plus the queue. */
@Serializable data class Cache(val server: Snapshot = Snapshot(), val pending: List<Op> = emptyList()) {
    val view: Snapshot get() = pending.fold(server) { s, op -> op.applyTo(s) }
}
