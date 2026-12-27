package ch.rolfwalker.poschte.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import ch.rolfwalker.poschte.R
import ch.rolfwalker.poschte.core.Photo
import ch.rolfwalker.poschte.core.Photos
import ch.rolfwalker.poschte.poschte
import kotlinx.coroutines.runBlocking
import ch.rolfwalker.poschte.ui.MainActivity

/** Draws the notifications; the server only sends their text. */
object Notices {
    private const val ACCENT = 0xFF0E7C7B.toInt()
    const val LINK = "poschte://meldung/"

    fun dismiss(context: Context, tag: String) =
        context.getSystemService(NotificationManager::class.java).cancel(tag, 0)

    /**
     * Android fixes sound and vibration when a channel is created. So there is one channel per
     * combination, and only the chosen one exists.
     */
    fun channel(context: Context, choice: Choice): String {
        val manager = context.getSystemService(NotificationManager::class.java)
        val id = "meldungen_${if (choice.sound) 1 else 0}${if (choice.vibration) 1 else 0}"
        manager.notificationChannels.filter { it.id.startsWith("meldungen_") && it.id != id }
            .forEach { manager.deleteNotificationChannel(it.id) }
        val importance =
            if (choice.sound || choice.vibration) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
        val channel = NotificationChannel(id, "Meldungen", importance)
        if (choice.sound) {
            channel.setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build(),
            )
        } else {
            channel.setSound(null, null)
        }
        channel.enableVibration(choice.vibration)
        manager.createNotificationChannel(channel)
        return id
    }

    fun show(context: Context, data: Map<String, String>) {
        val choice = Push.choice(context)
        val type = data["type"] ?: return
        val wanted = when (type) {
            "shopping" -> choice.shopping
            "urgent" -> choice.urgent
            "added" -> choice.added
            "done" -> choice.done
            "missing" -> choice.missing
            else -> false
        }
        // The server may not have heard of a change yet.
        if (!choice.on || !wanted || !Push.allowed(context)) return

        val tag = data["tag"] ?: type
        val listId = data["listId"]

        fun open(add: Boolean): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                // Distinct data keeps the pending intents of different notifications apart.
                .setData(Uri.parse("$LINK$tag/$add"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_LIST, listId)
                .putExtra(MainActivity.EXTRA_ADD, add)
            return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        val builder = NotificationCompat.Builder(context, channel(context, choice))
            .setSmallIcon(R.drawable.ic_stat_wagen)
            .setColor(ACCENT)
            .setContentTitle(data["title"])
            .setContentText(data["body"])
            .setStyle(NotificationCompat.BigTextStyle().bigText(data["body"]))
            .setSubText(data["group"]?.ifEmpty { null })
            .setLargeIcon(face(context, data["actor"].orEmpty(), data["avatar"].orEmpty()))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(open(false))
        if (type == "shopping") builder.addAction(0, "Artikel ergänzen", open(true))
        context.getSystemService(NotificationManager::class.java).notify(tag, 0, builder.build())
    }

    /** The person's avatar as a circle, otherwise their initial. */
    private fun face(context: Context, name: String, avatar: String): Bitmap {
        val size = 192
        val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val picture = if (avatar.matches(Regex("[mfbg][1-5]"))) {
            runCatching { context.assets.open("avatare/$avatar.webp").use(BitmapFactory::decodeStream) }.getOrNull()
        } else if (Photo.isPhoto(avatar)) {
            // Cached photo, or a short fetch; the initial is the fallback.
            val server = context.poschte.session.account.value?.server.orEmpty()
            Photos.cached(avatar) ?: runCatching {
                if (server.isEmpty()) null else runBlocking { Photos.load(context, server, avatar, timeoutSeconds = 3) }
            }.getOrNull()
        } else null
        if (picture != null) {
            val scaled = Bitmap.createScaledBitmap(picture, size, size, true)
            paint.shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        } else {
            paint.color = 0xFF0F5F63.toInt()
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
            paint.color = 0xFFFFFFFF.toInt()
            paint.textSize = size * 0.45f
            paint.textAlign = Paint.Align.CENTER
            paint.isFakeBoldText = true
            canvas.drawText(name.take(1).uppercase(), size / 2f, size / 2f - (paint.ascent() + paint.descent()) / 2, paint)
        }
        return result
    }
}
