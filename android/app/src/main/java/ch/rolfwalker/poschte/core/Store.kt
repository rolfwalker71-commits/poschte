package ch.rolfwalker.poschte.core

import android.content.Context
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/**
 * The lists on this device. Item changes show at once and wait in a queue until the server has them,
 * so shopping works without reception. All state is touched on the main thread only.
 */
class Store(context: Context, private val session: Session, private val onLogout: () -> Unit = {}) {
    private val file = File(context.filesDir, "cache.json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sending = Mutex()
    private var live: Job? = null

    val cache = MutableStateFlow(load())
    val online = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)

    private fun load(): Cache =
        runCatching { Api.json.decodeFromString<Cache>(file.readText()) }.getOrDefault(Cache())

    private fun save(next: Cache) {
        cache.value = next
        val temp = File(file.path + ".tmp")
        temp.writeText(Api.json.encodeToString(next))
        temp.renameTo(file)
    }

    private fun server(change: (Snapshot) -> Snapshot) = save(cache.value.copy(server = change(cache.value.server)))

    // ---------- Items: work offline ----------

    fun add(listId: String, name: String, category: String, catalogKey: String = "", quantity: String = ""): String? {
        val account = session.account.value ?: return null
        val id = UUID.randomUUID().toString()
        enqueue(
            Op.Put(
                Item(
                    id = id, listId = listId, name = name.take(80), category = category,
                    catalogKey = catalogKey, quantity = quantity, addedBy = account.userId, addedAt = Instant.now().toString(),
                ),
            ),
        )
        return id
    }

    fun change(item: Item) = enqueue(Op.Put(item))

    fun setBought(item: Item, bought: Boolean) {
        val account = session.account.value ?: return
        enqueue(Op.Bought(item.id, bought, account.userId, Instant.now().toString()))
    }

    fun setMissing(item: Item, missing: Boolean) {
        val account = session.account.value ?: return
        enqueue(Op.Missing(item.id, missing, account.userId, Instant.now().toString()))
    }

    fun delete(item: Item) = enqueue(Op.Delete(item.id))

    private fun enqueue(op: Op) {
        save(cache.value.copy(pending = cache.value.pending + op))
        scope.launch { attempt { flush() } }
    }

    private suspend fun flush() = sending.withLock {
        while (true) {
            val account = session.account.value ?: return@withLock
            val op = cache.value.pending.firstOrNull() ?: return@withLock
            var confirmed: Item? = null
            try {
                confirmed = send(account, op)
            } catch (e: ApiException) {
                // 401 and server trouble keep the queue; a refused change would block it forever.
                if (e.status == 401 || e.status == 429 || e.status >= 500) throw e
                if (e.status != 404) message.value = e.message
            }
            val current = cache.value
            val server = confirmed?.let { current.server.withItem(it) }
                ?: if (op is Op.Delete) op.applyTo(current.server) else current.server
            save(Cache(server, current.pending.drop(1)))
        }
    }

    private suspend fun send(account: Account, op: Op): Item? {
        suspend fun call(method: String, path: String, body: (JsonObjectBuilder.() -> Unit)? = null) =
            Api.call(account.server, account.token, method, path, body)
        return when (op) {
            is Op.Put -> Api.json.decodeFromString<Item>(
                call("PUT", "/api/lists/${op.item.listId}/items/${op.item.id}") {
                    put("name", op.item.name)
                    put("category", op.item.category)
                    put("catalogKey", op.item.catalogKey)
                    put("quantity", op.item.quantity)
                    put("note", op.item.note)
                    put("urgent", op.item.urgent)
                    put("offer", op.item.offer)
                    put("optional", op.item.optional)
                    put("price", op.item.price)
                    put("repeatDays", op.item.repeatDays)
                    put("offerShop", op.item.offerShop)
                    put("offerUntil", op.item.offerUntil)
                    put("shop", op.item.shop)
                },
            )
            is Op.Bought -> Api.json.decodeFromString<Item>(
                call("POST", "/api/items/${op.itemId}/bought") { put("bought", op.bought) },
            )
            is Op.Missing -> Api.json.decodeFromString<Item>(
                call("POST", "/api/items/${op.itemId}/missing") { put("missing", op.missing) },
            )
            is Op.Delete -> {
                call("DELETE", "/api/items/${op.itemId}")
                null
            }
        }
    }

    // ---------- Everything else needs a connection ----------

    suspend fun refresh() {
        val account = session.account.value ?: return
        flush()
        val snapshot = Api.json.decodeFromString<Snapshot>(Api.call(account.server, account.token, "GET", "/api/sync"))
        if (session.account.value == account) server { snapshot }
    }

    /** Sends what waits and reloads, for the widgets, which run without the app being open. */
    suspend fun sync() = withContext(Dispatchers.Main.immediate) { attempt { refresh() } }

    /** Runs an online action and reloads. Returns the answer, or null after showing why it failed. */
    suspend fun request(method: String, path: String, body: (JsonObjectBuilder.() -> Unit)? = null): String? {
        val account = session.account.value ?: return null
        var answer: String? = null
        attempt {
            answer = Api.call(account.server, account.token, method, path, body)
            refresh()
        }
        return answer
    }

    private suspend fun attempt(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (e.status == 401) logout("Dieses Gerät wurde abgemeldet.") else message.value = e.message
        } catch (e: IOException) {
            online.value = false
        } catch (e: Exception) {
            message.value = "Unerwartete Antwort des Servers."
        }
    }

    fun logout(reason: String? = null) {
        stop()
        onLogout()
        session.clear()
        file.delete()
        cache.value = Cache()
        message.value = reason
    }

    // ---------- Live updates while the app is visible ----------

    fun start() {
        if (live?.isActive == true) return
        live = scope.launch {
            var wait = 1_000L
            while (isActive) {
                val account = session.account.value ?: break
                val closed = CompletableDeferred<Int>()
                val socket = Api.live(account, listener(closed))
                var connected = false
                try {
                    val code = closed.await()
                    connected = online.value
                    // Ask the server: a 401 there logs out.
                    if (code == 4001 || code == 401) attempt { refresh() }
                } finally {
                    socket.cancel()
                    online.value = false
                }
                wait = if (connected) 1_000L else (wait * 2).coerceAtMost(30_000L)
                delay(wait)
            }
        }
    }

    fun stop() {
        live?.cancel()
        live = null
        online.value = false
    }

    private fun listener(closed: CompletableDeferred<Int>) = object : WebSocketListener() {
        override fun onMessage(webSocket: WebSocket, text: String) {
            scope.launch { if (!closed.isCompleted) attempt { receive(text) } }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
            closed.complete(code)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            closed.complete(response?.code ?: 1006)
        }
    }

    private suspend fun receive(text: String) {
        val event = Api.json.parseToJsonElement(text).jsonObject
        fun field(name: String) = event[name]?.jsonPrimitive?.contentOrNull
        fun <T> part(name: String, read: (JsonObject) -> T) = read(event.getValue(name).jsonObject)
        when (field("type")) {
            // Load after the connection stands, so nothing falls between the two.
            "ready" -> {
                online.value = true
                refresh()
            }
            "item" -> part("item") { o -> server { it.withItem(Api.json.decodeFromJsonElement(Item.serializer(), o)) } }
            "item_removed" -> field("itemId")?.let { id -> server { it.withoutItem(id) } }
            "list" -> part("list") { o -> server { it.withList(Api.json.decodeFromJsonElement(ShopList.serializer(), o)) } }
            "list_removed" -> field("listId")?.let { id -> server { it.withoutList(id) } }
            "group_removed" -> field("groupId")?.let { id -> server { it.withoutGroup(id) } }
            // New members or a new group bring lists and items with them.
            "group" -> refresh()
            "plan" -> {
                val user = field("userId") ?: return
                val list = field("listId") ?: return
                val at = field("at")
                server { s -> s.copy(plans = s.plans.filterNot { it.userId == user } + listOfNotNull(at?.let { Plan(user, list, it) })) }
            }
            "shopping" -> {
                val user = field("userId") ?: return
                val list = field("listId") ?: return
                val since = field("since")
                server { s ->
                    s.copy(shopping = s.shopping.filterNot { it.userId == user } + listOfNotNull(since?.let { Shopping(user, list, it) }))
                }
            }
        }
    }
}
