package ch.rolfwalker.poschte.widget

import android.content.Context
import android.os.Build
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import ch.rolfwalker.poschte.core.Aisle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.material3.ColorProviders
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ch.rolfwalker.poschte.R
import ch.rolfwalker.poschte.core.Catalog
import ch.rolfwalker.poschte.core.ShopList
import ch.rolfwalker.poschte.core.Snapshot
import ch.rolfwalker.poschte.poschte
import ch.rolfwalker.poschte.ui.MainActivity
import ch.rolfwalker.poschte.ui.dark
import ch.rolfwalker.poschte.ui.light
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.withTimeoutOrNull

/** What both widgets share. They show the lists stored on the phone, so they work offline. */
object Widgets {
    /** The list a placed widget shows, chosen when it was added. */
    val listKey = stringPreferencesKey("list")

    private const val PERIODIC = "widgets-refresh"
    private const val SEND = "widgets-send"

    private val widgets get() = listOf(ListWidget(), FrequentWidget())

    suspend fun inUse(context: Context): Boolean {
        val manager = GlanceAppWidgetManager(context)
        return widgets.any { manager.getGlanceIds(it.javaClass).isNotEmpty() }
    }

    suspend fun redraw(context: Context) {
        widgets.forEach { runCatching { it.updateAll(context) } }
    }

    fun list(data: Snapshot, prefs: Preferences): ShopList? =
        data.lists.firstOrNull { it.id == prefs[listKey] } ?: data.lists.firstOrNull()

    /** The group's name, with the list's own name where the group has several. */
    fun title(data: Snapshot, list: ShopList): String {
        val group = data.groups.firstOrNull { it.id == list.groupId }?.name ?: "Privat"
        return if (data.lists.count { it.groupId == list.groupId } > 1) "$group: ${list.name}" else group
    }

    /**
     * Brings a tap in a widget to the server right away. Without reception it stays queued and
     * a job sends it as soon as there is a network again.
     */
    suspend fun send(context: Context) {
        val store = context.poschte.store
        withTimeoutOrNull(8_000) { store.sync() }
        if (store.cache.value.pending.isNotEmpty()) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                SEND, ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online()).build(),
            )
        }
    }

    /** Without push the phone asks for news itself; 15 minutes is the shortest Android allows. */
    fun schedule(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(online()).build(),
        )
    }

    fun unschedule(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
    }

    private fun online() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Opens the app on this list, with [add] directly on the item picker. */
    fun open(context: Context, listId: String?, add: Boolean = false): Action = actionStartActivity(
        Intent(context, MainActivity::class.java)
            // The action tells the pending intents of different widgets apart.
            .setAction("ch.rolfwalker.poschte.OPEN.$listId.$add")
            .putExtra(MainActivity.EXTRA_LIST, listId)
            .putExtra(MainActivity.EXTRA_ADD, add)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
}

class SyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if (applicationContext.poschte.session.account.value != null) applicationContext.poschte.store.sync()
        Widgets.redraw(applicationContext)
        return Result.success()
    }
}

/** Starts the regular refresh with the first widget and ends it with the last. */
abstract class PoschteWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onUpdate(context: Context, appWidgetManager: android.appwidget.AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        Widgets.schedule(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        // Only this kind is gone; the other one may still be on a screen.
        val manager = android.appwidget.AppWidgetManager.getInstance(context)
        val left = listOf(ListWidgetReceiver::class.java, FrequentWidgetReceiver::class.java)
            .any { manager.getAppWidgetIds(android.content.ComponentName(context, it)).isNotEmpty() }
        if (!left) Widgets.unschedule(context)
    }
}

private val colors = ColorProviders(light = light, dark = dark)

/** The card colour of the app; Glance would derive a greenish tone of its own. */
private val frame = ColorProvider(day = light.surfaceContainer, night = dark.surfaceContainer)

/** The same tones as in the app: the three container colours of the theme in turn, one per aisle. */
private fun toneOf(category: String) = Aisle.all.indexOfFirst { it.category == category }.let { if (it < 0) -1 else it % 3 }

@Composable
fun aisle(category: String): ColorProvider = GlanceTheme.colors.let {
    when (toneOf(category)) {
        0 -> it.primaryContainer
        1 -> it.secondaryContainer
        2 -> it.tertiaryContainer
        else -> it.surfaceVariant
    }
}

/** The text colour that belongs on [aisle]. */
@Composable
fun aisleOn(category: String): ColorProvider = GlanceTheme.colors.let {
    when (toneOf(category)) {
        0 -> it.onPrimaryContainer
        1 -> it.onSecondaryContainer
        2 -> it.onTertiaryContainer
        else -> it.onSurfaceVariant
    }
}

/** Common frame of both widgets: brand colours and a rounded background. */
@Composable
fun WidgetFrame(content: @Composable () -> Unit) {
    // Material You: Android 12 and up colour the widgets from the wallpaper, older ones keep the petrol palette.
    val dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val body: @Composable () -> Unit = {
        Box(
            GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(28.dp)
                .background(if (dynamic) GlanceTheme.colors.widgetBackground else frame).padding(10.dp),
        ) { content() }
    }
    if (dynamic) GlanceTheme { body() } else GlanceTheme(colors) { body() }
}

/** A single sentence instead of content, opening the app on tap. */
@Composable
fun Notice(context: Context, text: String) {
    Box(GlanceModifier.fillMaxSize().clickable(Widgets.open(context, null)), contentAlignment = Alignment.Center) {
        Text(text, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, textAlign = TextAlign.Center))
    }
}

/** Small pictures for the widgets; they are sent to the home screen, so keep them light. */
private val pictures = object : LruCache<String, Bitmap>(2 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
}

private fun picture(context: Context, key: String): Bitmap? = pictures[key]
    ?: runCatching { context.assets.open("artikel/$key.webp").use(BitmapFactory::decodeStream) }.getOrNull()
        ?.let { Bitmap.createScaledBitmap(it, 96, 96, true) }
        ?.also { pictures.put(key, it) }

/** The picture of an item, cut free so that it sits on the tone behind it, or the neutral basket. */
@Composable
fun WidgetPicture(context: Context, name: String, catalogKey: String, size: Dp) {
    val key = catalogKey.ifEmpty { Catalog.exact(name)?.image.orEmpty() }
    val image = if (key.isEmpty()) null else picture(context, key)
    Box(
        GlanceModifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(ImageProvider(image), null, GlanceModifier.size(size))
        } else {
            Image(
                ImageProvider(R.drawable.ic_basket), null, GlanceModifier.size(size * 0.68f),
                colorFilter = ColorFilter.tint(GlanceTheme.colors.tertiary),
            )
        }
    }
}
