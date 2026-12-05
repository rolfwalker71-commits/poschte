package ch.rolfwalker.poschte.push

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import ch.rolfwalker.poschte.core.Api
import ch.rolfwalker.poschte.poschte
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.put

/** Which notifications this device wants. Kept on the device; the server gets a copy. */
data class Choice(
    val on: Boolean,
    val shopping: Boolean,
    val urgent: Boolean,
    val added: Boolean,
    val done: Boolean,
    val missing: Boolean,
    val sound: Boolean,
    val vibration: Boolean,
)

@Serializable
data class FirebaseConfig(val projectId: String, val appId: String, val apiKey: String, val senderId: String)

@Serializable
private data class ServerPush(val firebase: FirebaseConfig? = null)

/**
 * Registration with Firebase and with the Poschte server. The Firebase project belongs to whoever
 * runs the server, so the app gets its settings from there instead of from the build.
 */
object Push {
    private val busy = Mutex()

    /** Whether the server can send to this app; null until it has been asked. */
    val available = MutableStateFlow<Boolean?>(null)

    private fun prefs(context: Context) = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun choice(context: Context) = prefs(context).run {
        Choice(
            on = getBoolean("notify", true),
            shopping = getBoolean("notify_shopping", true),
            urgent = getBoolean("notify_urgent", true),
            added = getBoolean("notify_added", false),
            done = getBoolean("notify_done", false),
            missing = getBoolean("notify_missing", true),
            sound = getBoolean("notify_sound", true),
            vibration = getBoolean("notify_vibration", true),
        )
    }

    fun save(context: Context, choice: Choice) {
        prefs(context).edit()
            .putBoolean("notify", choice.on)
            .putBoolean("notify_shopping", choice.shopping)
            .putBoolean("notify_urgent", choice.urgent)
            .putBoolean("notify_added", choice.added)
            .putBoolean("notify_done", choice.done)
            .putBoolean("notify_missing", choice.missing)
            .putBoolean("notify_sound", choice.sound)
            .putBoolean("notify_vibration", choice.vibration)
            .apply()
    }

    fun allowed(context: Context) = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun config(context: Context): FirebaseConfig? =
        context.getSharedPreferences("push", Context.MODE_PRIVATE).getString("firebase", null)
            ?.let { runCatching { Api.json.decodeFromString<FirebaseConfig>(it) }.getOrNull() }

    /** Called when the process starts, also when a message wakes a closed app. */
    fun init(context: Context) {
        val config = config(context) ?: return
        val current = FirebaseApp.getApps(context).firstOrNull()
        if (current != null) {
            if (current.options.applicationId == config.appId) return
            current.delete()
        }
        FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder().setProjectId(config.projectId).setApplicationId(config.appId)
                .setApiKey(config.apiKey).setGcmSenderId(config.senderId).build(),
        )
    }

    /** Tells the server what this device wants. Quiet on failure: the next start tries again. */
    suspend fun sync(context: Context) = busy.withLock {
        val app = context.applicationContext
        val account = app.poschte.session.account.value ?: return@withLock
        try {
            val answer = Api.call(account.server, account.token, "GET", "/api/push")
            val config = Api.json.decodeFromString<ServerPush>(answer).firebase
            app.getSharedPreferences("push", Context.MODE_PRIVATE).edit()
                .putString("firebase", config?.let { Api.json.encodeToString(it) }).apply()
            available.value = config != null
            if (config == null) return@withLock
            init(app)
            val choice = choice(app)
            if (!choice.on || !allowed(app)) {
                Api.call(account.server, account.token, "DELETE", "/api/push")
                return@withLock
            }
            Notices.channel(app, choice)
            val token = token() ?: return@withLock
            Api.call(account.server, account.token, "PUT", "/api/push") {
                put("kind", "fcm")
                put("token", token)
                put("shopping", choice.shopping)
                put("urgent", choice.urgent)
                put("added", choice.added)
                put("done", choice.done)
                put("missing", choice.missing)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline, an older server or no Google services on this phone.
        }
    }

    private suspend fun token(): String? = suspendCancellableCoroutine { next ->
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            next.resume(if (task.isSuccessful) task.result else null)
        }
    }

    /** After signing out the old address must be dead, even if the server was not reachable. */
    fun clear(context: Context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) runCatching { FirebaseMessaging.getInstance().deleteToken() }
        available.value = null
    }
}
