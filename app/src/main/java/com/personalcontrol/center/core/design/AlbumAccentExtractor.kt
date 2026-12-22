package com.personalcontrol.center.core.design

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

private const val MAX_CACHE_ENTRIES = 16
private const val HUE_BUCKETS = 18

private val accentCacheLock = Any()
private val accentCache = object : LinkedHashMap<String, Color?>(MAX_CACHE_ENTRIES, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Color?>?): Boolean =
        size > MAX_CACHE_ENTRIES
}

/**
 * Pure-Kotlin dominant hue extractor (no Android framework HSV dependencies)
 * so it can be unit-tested on the JVM and run safely off the main thread.
 */
internal fun extractDominantColorFromPixels(pixels: IntArray): Color? {
    if (pixels.isEmpty()) return null
    val bucketWeights = FloatArray(HUE_BUCKETS)
    val bucketSatSum = FloatArray(HUE_BUCKETS)
    val bucketValSum = FloatArray(HUE_BUCKETS)
    val bucketCount = IntArray(HUE_BUCKETS)

    for (argb in pixels) {
        val alpha = (argb ushr 24) and 0xFF
        if (alpha < 128) continue
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f

        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        if (max < 0.18f || delta < 0.12f) continue // skip near-black and gray/white pixels
        val sat = delta / max
        if (sat < 0.22f) continue

        val hue = when {
            delta == 0f -> 0f
            max == r -> 60f * (((g - b) / delta) % 6f)
            max == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val bucket = ((hue / 360f) * HUE_BUCKETS).toInt().coerceIn(0, HUE_BUCKETS - 1)
        val weight = sat * max
        bucketWeights[bucket] += weight
        bucketSatSum[bucket] += sat
        bucketValSum[bucket] += max
        bucketCount[bucket] += 1
    }

    var bestBucket = -1
    var bestWeight = 0f
    for (i in 0 until HUE_BUCKETS) {
        if (bucketWeights[i] > bestWeight) {
            bestWeight = bucketWeights[i]
            bestBucket = i
        }
    }
    if (bestBucket < 0 || bucketCount[bestBucket] == 0) return null

    val hue = (bestBucket + 0.5f) * (360f / HUE_BUCKETS)
    val avgSat = bucketSatSum[bestBucket] / bucketCount[bestBucket]
    val avgVal = bucketValSum[bestBucket] / bucketCount[bestBucket]

    // Keep accent readable & tasteful against pure #000000 AMOLED backgrounds.
    val tunedSat = avgSat.coerceIn(0.45f, 0.88f)
    val tunedVal = avgVal.coerceIn(0.62f, 0.92f)
    return hsvToColor(hue, tunedSat, tunedVal)
}

private fun hsvToColor(hue: Float, sat: Float, value: Float): Color {
    val c = value * sat
    val x = c * (1f - abs(((hue / 60f) % 2f) - 1f))
    val m = value - c
    val (r1, g1, b1) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

/**
 * Extracts a cached dominant accent color from a local Spotify cover file off the Main thread.
 */
suspend fun extractAlbumAccentColor(albumArtUrl: String?): Color? {
    val key = albumArtUrl?.takeIf(String::isNotBlank) ?: return null
    synchronized(accentCacheLock) {
        if (accentCache.containsKey(key)) return accentCache[key]
    }
    return withContext(Dispatchers.Default) {
        val result = runCatching {
            val path = if (key.startsWith("file://", ignoreCase = true)) {
                Uri.parse(key).path
            } else if (key.startsWith("/")) {
                key
            } else {
                null
            } ?: return@runCatching null

            val file = File(path)
            if (!file.exists() || !file.canRead()) return@runCatching null

            val options = BitmapFactory.Options().apply {
                inSampleSize = 8
            }
            val bitmap = BitmapFactory.decodeFile(file.absolutePath, options)
                ?: return@runCatching null
            try {
                val width = bitmap.width
                val height = bitmap.height
                if (width <= 0 || height <= 0) return@runCatching null
                val pixels = IntArray(width * height)
                bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
                extractDominantColorFromPixels(pixels)
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()

        synchronized(accentCacheLock) {
            accentCache[key] = result
        }
        result
    }
}
