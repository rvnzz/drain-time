package dev.rzzx.chromeclock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/**
 * Живые обои DRAIN://TIME: фото пользователя (или тёмный фон) + хром-часы.
 * Рисуются на домашнем экране и локскрине; перерисовка — раз в минуту.
 */
class DrainWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = DrainEngine()

    inner class DrainEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var lastMinute = -1L
        private var lastPhotoVersion = -1L
        private var visible = false

        private val tick = object : Runnable {
            override fun run() {
                if (visible) {
                    val minute = System.currentTimeMillis() / 60_000L
                    val photoVersion = WallpaperPhotoStore.currentVersion()
                    if (minute != lastMinute || photoVersion != lastPhotoVersion) {
                        lastMinute = minute
                        lastPhotoVersion = photoVersion
                        drawFrame()
                    }
                }
                handler.postDelayed(this, 500L)
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                lastMinute = -1L
                handler.removeCallbacks(tick)
                handler.post(tick)
                drawFrame()
            } else {
                handler.removeCallbacks(tick)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            handler.removeCallbacks(tick)
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            val canvas = holder.lockCanvas() ?: return
            try {
                draw(canvas)
            } finally {
                try {
                    holder.unlockCanvasAndPost(canvas)
                } catch (_: Exception) {
                }
            }
        }

        private fun draw(canvas: Canvas) {
            val w = surfaceHolder.surfaceFrame.width().coerceAtLeast(1)
            val h = surfaceHolder.surfaceFrame.height().coerceAtLeast(1)
            val prefs = WidgetPrefs.get(this@DrainWallpaperService)

            // ---- фон: фото пользователя или тёмный градиент ----
            val photo = WallpaperPhotoStore.loadScaled(this@DrainWallpaperService, w, h)
            if (photo != null) {
                canvas.drawBitmap(photo, 0f, 0f, null)
            } else {
                val bg = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, h.toFloat(),
                        0xFF0B0F15.toInt(), 0xFF151A22.toInt(), Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
            }

            // ---- сканлайны ----
            if (prefs.getBoolean(WidgetPrefs.KEY_WALL_SCANLINES, true)) {
                val line = Paint().apply { color = 0x14FFFFFF; strokeWidth = 1.5f }
                val step = maxOf(3f, h / 260f)
                var y = step
                while (y < h) {
                    canvas.drawLine(0f, y, w.toFloat(), y, line)
                    y += step
                }
            }

            // ---- часы ----
            val size = prefs.getFloat(WidgetPrefs.KEY_WALL_SIZE, WidgetPrefs.DEFAULT_WALL_SIZE)
                .coerceIn(0.2f, 1.6f)
            val cw = (w * size).toInt().coerceAtLeast(1)
            val ch = (cw * 0.40f).toInt().coerceAtLeast(1)
            val clockBitmap = ClockRenderer.render(
                this@DrainWallpaperService, cw, ch,
                bgMode = WidgetPrefs.BG_TRANSPARENT,
                bgColor = WidgetPrefs.DEFAULT_BG_COLOR,
                accent = prefs.getInt(WidgetPrefs.KEY_ACCENT, WidgetPrefs.DEFAULT_ACCENT),
                fontKey = prefs.getString(WidgetPrefs.KEY_FONT, WidgetPrefs.DEFAULT_FONT)
                    ?: WidgetPrefs.DEFAULT_FONT,
                fontScale = prefs.getFloat(WidgetPrefs.KEY_FONT_SCALE, WidgetPrefs.DEFAULT_FONT_SCALE),
                chromeKey = prefs.getString(WidgetPrefs.KEY_CHROME, WidgetPrefs.DEFAULT_CHROME)
                    ?: WidgetPrefs.DEFAULT_CHROME,
                tracking = prefs.getFloat(WidgetPrefs.KEY_TRACKING, WidgetPrefs.DEFAULT_TRACKING)
            )
            val pos = prefs.getFloat(WidgetPrefs.KEY_WALL_POS, WidgetPrefs.DEFAULT_WALL_POS)
                .coerceIn(0.03f, 0.97f)
            val yTop = h * pos - ch / 2f
            val xLeft = (w - cw) / 2f
            canvas.drawBitmap(clockBitmap, xLeft, yTop, null)
            clockBitmap.recycle()
        }
    }
}
