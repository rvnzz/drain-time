package dev.rzzx.chromeclock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import kotlin.math.max

/** Хранит фоновое фото для живых обоев и отдаёт его с кропом под экран. */
object WallpaperPhotoStore {
    private const val FILE = "wallpaper_bg.jpg"
    private const val MAX_DIM = 2560

    private var version = 0L
    private var cache: Bitmap? = null
    private var cacheW = 0
    private var cacheH = 0
    private var cacheVersion = -1L

    fun exists(context: Context): Boolean = photoFile(context).exists()

    /** Сохраняет выбранное изображение (уменьшенное). */
    fun save(context: Context, uri: Uri): Boolean {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, bounds)
            input.close()

            val sample = max(1, max(bounds.outWidth, bounds.outHeight) / MAX_DIM)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val stream2 = context.contentResolver.openInputStream(uri) ?: return false
            val src = BitmapFactory.decodeStream(stream2, null, opts)
            stream2.close()
            src ?: return false

            val f = photoFile(context)
            f.outputStream().use { src.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            src.recycle()
            version++
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Фото, кропнутое «cover» под размер экрана. Кэшируется. */
    @Synchronized
    fun loadScaled(context: Context, w: Int, h: Int): Bitmap? {
        val f = photoFile(context)
        if (!f.exists()) return null
        if (cache != null && cacheVersion == version && cacheW == w && cacheH == h) return cache

        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, opts)
        val scale = max(w.toFloat() / opts.outWidth, h.toFloat() / opts.outHeight)
        val full = BitmapFactory.decodeFile(f.path) ?: return null

        val sw = max(1, (opts.outWidth * scale).toInt())
        val sh = max(1, (opts.outHeight * scale).toInt())
        val scaled = Bitmap.createScaledBitmap(full, sw, sh, true)
        if (scaled != full) full.recycle()

        val x = ((sw - w) / 2f).coerceAtLeast(0f)
        val y = ((sh - h) / 2f).coerceAtLeast(0f)
        val cropped = Bitmap.createBitmap(scaled, x.toInt(), y.toInt(), minOf(w, sw), minOf(h, sh))
        if (cropped != scaled) scaled.recycle()

        cache?.recycle()
        cache = cropped
        cacheW = w
        cacheH = h
        cacheVersion = version
        return cropped
    }

    private fun photoFile(context: Context): File = File(context.filesDir, FILE)

    fun currentVersion(): Long = version
}
