package ch.rolfwalker.poschte.core

import java.time.Instant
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
    /** Price in Rappen, 0 = unknown. */
    val price: Int = 0,
    /** Days after which the item comes back on the list once bought, 0 = never. */
    val repeatDays: Int = 0,
    val offerShop: String = "",
    /** The shop the item is meant to be bought at, empty = any. */
    val shop: String = "",
    /** Last day of the offer as yyyy-mm-dd, or empty. */
    val offerUntil: String = "",
    val addedBy: String? = null,
    val addedAt: String = "",
    val boughtBy: String? = null,
    val boughtAt: String? = null,
    val missingBy: String? = null,
    val missingAt: String? = null,
)

@Serializable data class Shopping(val userId: String, val listId: String, val since: String)

/** Someone said when they will go shopping. */
@Serializable data class Plan(val userId: String, val listId: String, val at: String)

@Serializable data class Snapshot(
    val me: Person? = null,
    val groups: List<Group> = emptyList(),
    val lists: List<ShopList> = emptyList(),
    val items: List<Item> = emptyList(),
    val shopping: List<Shopping> = emptyList(),
    val plans: List<Plan> = emptyList(),
) {
    /** Announcements for a list that still count: until an hour after the time named. */
    fun plans(listId: String, now: Instant = Instant.now()) =
        plans.filter { it.listId == listId && Format.recent(it.at, 1, now) }.sortedBy { it.at }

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
        plans = plans.filterNot { it.listId == id },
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
            // Whether it is bought or was not found is not part of Put.
            return s.withItem(
                item.copy(boughtBy = old?.boughtBy, boughtAt = old?.boughtAt, missingBy = old?.missingBy, missingAt = old?.missingAt),
            )
        }
    }

    @Serializable data class Bought(val itemId: String, val bought: Boolean, val by: String, val at: String) : Op {
        override fun applyTo(s: Snapshot): Snapshot {
            val item = s.items.firstOrNull { it.id == itemId } ?: return s
            if (bought == (item.boughtAt != null)) return s
            return s.withItem(item.copy(boughtBy = by.takeIf { bought }, boughtAt = at.takeIf { bought }, missingBy = null, missingAt = null))
        }
    }

    /** "Not found in the shop": the item stays on the list. */
    @Serializable data class Missing(val itemId: String, val missing: Boolean, val by: String, val at: String) : Op {
        override fun applyTo(s: Snapshot): Snapshot {
            val item = s.items.firstOrNull { it.id == itemId } ?: return s
            if (item.boughtAt != null || missing == (item.missingAt != null)) return s
            return s.withItem(item.copy(missingBy = by.takeIf { missing }, missingAt = at.takeIf { missing }))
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
