package ch.rolfwalker.poschte.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Profile photos: fetching with a memory and a disk cache, and preparing a picked picture for upload. */
object Photos {
    // Tokens are immutable: a cached file never goes stale. Never log them, they are the access right.
    private val memory = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    private val client = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).followRedirects(false).build()

    fun cached(avatar: String): Bitmap? = Photo.token(avatar)?.let { memory[it] }

    /** Decoded photo for an avatar value: memory, then disk, then the server. Null on any failure. */
    suspend fun load(context: Context, server: String, avatar: String, timeoutSeconds: Long = 10): Bitmap? {
        val token = Photo.token(avatar) ?: return null
        memory[token]?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.cacheDir, "fotos").apply { mkdirs() }
                val file = File(dir, token)
                var bitmap = if (file.exists()) BitmapFactory.decodeFile(file.path) else null
                if (bitmap == null) {
                    val call = client.newBuilder().callTimeout(timeoutSeconds, TimeUnit.SECONDS).build()
                        .newCall(Request.Builder().url("$server/foto/$token").build())
                    val bytes = call.execute().use { if (it.isSuccessful) it.body.bytes() else null } ?: return@runCatching null
                    bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
                    val part = File(dir, "$token.part")
                    part.writeBytes(bytes)
                    part.renameTo(file)
                }
                memory.put(token, bitmap)
                bitmap
            }.getOrNull()
        }
    }

    /** Base64 (no wrap) of a 256x256 centre-cropped JPEG made from the picked picture, honouring EXIF rotation. */
    suspend fun prepare(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "no picture" }
        val options = BitmapFactory.Options().apply { inSampleSize = Photo.sampleSize(bounds.outWidth, bounds.outHeight) }
        val decoded = resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) }!!
        val orientation = runCatching {
            resolver.openInputStream(uri)!!.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
        }
        val upright = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        val (x, y, side) = Photo.squareCrop(upright.width, upright.height)
        val square = Bitmap.createBitmap(upright, x, y, side, side)
        val scaled = Bitmap.createScaledBitmap(square, Photo.SIZE, Photo.SIZE, true)
        // JPEG has no alpha: put transparent pictures on white instead of black.
        val flat = Bitmap.createBitmap(Photo.SIZE, Photo.SIZE, Bitmap.Config.ARGB_8888)
        Canvas(flat).apply { drawColor(Color.WHITE); drawBitmap(scaled, 0f, 0f, null) }
        val out = ByteArrayOutputStream()
        flat.compress(Bitmap.CompressFormat.JPEG, Photo.QUALITY, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
