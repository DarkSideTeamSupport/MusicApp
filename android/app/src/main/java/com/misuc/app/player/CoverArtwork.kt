package com.misuc.app.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import java.io.ByteArrayOutputStream
import kotlin.math.abs

/**
 * Обложка для шторки и экрана блокировки: та же палитра, что и у CoverArt в UI,
 * но в виде PNG-байтов для MediaMetadata.artworkData.
 */
object CoverArtwork {
    private const val SIZE = 128

    private val palettes = arrayOf(
        intArrayOf(0xFF0F766E.toInt(), 0xFF2DD4BF.toInt(), 0xFF134E4A.toInt()),
        intArrayOf(0xFF1F2937.toInt(), 0xFFE4C37A.toInt(), 0xFF3F2E12.toInt()),
        intArrayOf(0xFF0B3D3A.toInt(), 0xFF7DE8DA.toInt(), 0xFF042F2E.toInt()),
        intArrayOf(0xFF3F2E12.toInt(), 0xFFF0D9A6.toInt(), 0xFF1A1408.toInt()),
        intArrayOf(0xFF115E59.toInt(), 0xFF2DD4BF.toInt(), 0xFFE4C37A.toInt()),
        intArrayOf(0xFF111827.toInt(), 0xFF0F766E.toInt(), 0xFF7DE8DA.toInt()),
    )

    @Volatile
    private var cachedSeed: String = ""

    @Volatile
    private var cached: ByteArray? = null

    private val cache = LinkedHashMap<String, ByteArray>(64, 0.75f, true)

    @Synchronized
    fun artwork(seed: String): ByteArray {
        cache[seed]?.let { return it }
        val existing = cached
        if (existing != null && cachedSeed == seed) {
            cache[seed] = existing
            return existing
        }
        val hash = abs(seed.hashCode())
        val palette = palettes[hash % palettes.size]
        val size = SIZE.toFloat()
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f,
            0f,
            size,
            size,
            palette,
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, size, size, paint)
        paint.shader = null
        paint.color = 0x29FFFFFF
        canvas.drawCircle(size * 0.78f, size * 0.18f, size * 0.42f, paint)
        paint.color = if (hash % 2 == 0) 0x99F0D9A6.toInt() else 0x9987E8DA.toInt()
        canvas.drawCircle(size * 0.32f, size * 0.62f, size * (0.18f + (hash % 7) * 0.02f), paint)
        paint.color = 0x4805070A
        canvas.drawCircle(size * 0.68f, size * 0.70f, size * 0.16f, paint)
        val bytes = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            out.toByteArray()
        }
        bitmap.recycle()
        cachedSeed = seed
        cached = bytes
        cache[seed] = bytes
        while (cache.size > 64) {
            val eldest = cache.keys.firstOrNull() ?: break
            cache.remove(eldest)
        }
        return bytes
    }
}
