package ch.rolfwalker.poschte.core

/** Pure rules for profile photos; the Android side lives in [Photos]. */
object Photo {
    const val SIZE = 256
    const val QUALITY = 85
    private val pattern = Regex("p[A-Za-z0-9_-]{22}")

    /** An avatar value that points to an uploaded photo (set avatars are m1..g5). */
    fun isPhoto(avatar: String) = avatar.startsWith("p") && avatar.length > 1

    /** The 22-character token (avatar without the leading p) of a well-formed photo avatar, or null. Safe to use as a file name. */
    fun token(avatar: String): String? = avatar.takeIf { pattern.matches(it) }?.substring(1)

    /** Largest power of two that keeps the shorter side at least [target] pixels. */
    fun sampleSize(width: Int, height: Int, target: Int = SIZE): Int {
        var sample = 1
        val shorter = minOf(width, height)
        while (shorter / (sample * 2) >= target) sample *= 2
        return sample
    }

    /** Centred square inside a [width] x [height] picture: left, top, side. */
    fun squareCrop(width: Int, height: Int): Triple<Int, Int, Int> {
        val side = minOf(width, height)
        return Triple((width - side) / 2, (height - side) / 2, side)
    }
}
