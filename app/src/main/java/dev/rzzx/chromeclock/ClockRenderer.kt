package dev.rzzx.chromeclock

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/**
 * Рендерит часы в Y2K drain chrome: хром-градиентный текст со свечением,
 * стеклянный/цветной фон со «сканлайнами». Поддерживает выбор шрифта и масштаб.
 */
object ClockRenderer {

    /** Все доступные шрифты: ключ настроек -> ресурс. */
    val FONT_MAP: Map<String, Int> = linkedMapOf(
        "cybersigilism" to R.font.cybersigilism,
        "unifrakturcook" to R.font.unifrakturcook,
        "unifrakturmaguntia" to R.font.unifrakturmaguntia,
        "metalmania" to R.font.metalmania,
        "creepster" to R.font.creepster,
        "megrim" to R.font.megrim,
        "orbitron" to R.font.orbitron,
        "sharetechmono" to R.font.sharetechmono,
    )

    const val FONT_DEFAULT = "cybersigilism"

    /** Типы хрома: ключ -> человекочитаемое имя. */
    val CHROME_MAP: Map<String, String> = linkedMapOf(
        "silver" to "Classic Chrome",
        "liquid" to "Liquid Metal",
        "black" to "Void Black",
        "holo" to "Holographic",
        "purple" to "Electric Purple",
        "green" to "Neon Green",
        "blood" to "Blood Red",
    )

    /** Цвета для превью-свотчей в настройках (упрощённые). */
    val CHROME_SWATCH: Map<String, IntArray> = linkedMapOf(
        "silver" to intArrayOf(0xFFFFFFFF.toInt(), 0xFF3E4A57.toInt(), 0xFFE2EAF2.toInt()),
        "liquid" to intArrayOf(0xFFF2F6FB.toInt(), 0xFF141A23.toInt(), 0xFFE9F1FA.toInt()),
        "black" to intArrayOf(0xFF2A3441.toInt(), 0xFFE8EEF6.toInt(), 0xFF10151C.toInt()),
        "holo" to intArrayOf(0xFFBF00FF.toInt(), 0xFFE8E8E8.toInt(), 0xFF00FF41.toInt()),
        "purple" to intArrayOf(0xFFE9D8FF.toInt(), 0xFF4A0A66.toInt(), 0xFFD9A8FF.toInt()),
        "green" to intArrayOf(0xFFC6FFD8.toInt(), 0xFF0A3D1C.toInt(), 0xFF6CFF9E.toInt()),
        "blood" to intArrayOf(0xFFFFC9C9.toInt(), 0xFF5C0A0A.toInt(), 0xFFFF8A8A.toInt()),
    )

    private val typefaceCache = mutableMapOf<String, Typeface>()

    fun typeface(context: Context, key: String): Typeface =
        typefaceCache.getOrPut(key) {
            val res = FONT_MAP[key] ?: R.font.cybersigilism
            context.resources.getFont(res)
        }

    /** Рендер с параметрами из настроек. */
    fun render(context: Context, widthPx: Int, heightPx: Int): Bitmap {
        val prefs = WidgetPrefs.get(context)
        return render(
            context, widthPx, heightPx,
            bgMode = prefs.getString(WidgetPrefs.KEY_BG_MODE, WidgetPrefs.BG_DARK_GLASS)
                ?: WidgetPrefs.BG_DARK_GLASS,
            bgColor = prefs.getInt(WidgetPrefs.KEY_BG_COLOR, WidgetPrefs.DEFAULT_BG_COLOR),
            accent = prefs.getInt(WidgetPrefs.KEY_ACCENT, WidgetPrefs.DEFAULT_ACCENT),
            fontKey = prefs.getString(WidgetPrefs.KEY_FONT, WidgetPrefs.DEFAULT_FONT)
                ?: WidgetPrefs.DEFAULT_FONT,
            fontScale = prefs.getFloat(WidgetPrefs.KEY_FONT_SCALE, WidgetPrefs.DEFAULT_FONT_SCALE),
            chromeKey = prefs.getString(WidgetPrefs.KEY_CHROME, WidgetPrefs.DEFAULT_CHROME)
                ?: WidgetPrefs.DEFAULT_CHROME,
            tracking = prefs.getFloat(WidgetPrefs.KEY_TRACKING, WidgetPrefs.DEFAULT_TRACKING)
        )
    }

    /** Рендер с явными параметрами (для превью в настройках). */
    fun render(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        bgMode: String,
        bgColor: Int,
        accent: Int,
        fontKey: String,
        fontScale: Float,
        chromeKey: String,
        tracking: Float
    ): Bitmap {
        val w = widthPx.coerceAtLeast(1)
        val h = heightPx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val time = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val density = context.resources.displayMetrics.density

        if (bgMode != WidgetPrefs.BG_TRANSPARENT) {
            drawBackground(canvas, w, h, bgMode, bgColor, density)
        }
        drawClockText(
            canvas, w, h, time, accent, density,
            typeface(context, fontKey), fontScale, chromeKey, tracking
        )
        return bitmap
    }

    // ---------- Фон ----------

    private fun drawBackground(
        canvas: Canvas,
        w: Int,
        h: Int,
        mode: String,
        bgColor: Int,
        density: Float
    ) {
        val radius = min(w, h) * 0.22f
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isDither = true
            when (mode) {
                WidgetPrefs.BG_DARK_GLASS -> shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    0xD90B0F15.toInt(), 0x73151A22.toInt(), Shader.TileMode.CLAMP
                )
                WidgetPrefs.BG_LIGHT_GLASS -> shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    0xB3FFFFFF.toInt(), 0x4DFFFFFF.toInt(), Shader.TileMode.CLAMP
                )
                else -> { // solid — лёгкий вертикальный градиент поверх цвета
                    val c = bgColor
                    shader = LinearGradient(
                        0f, 0f, 0f, h.toFloat(),
                        lighten(c, 1.10f), darken(c, 0.82f), Shader.TileMode.CLAMP
                    )
                }
            }
        }
        canvas.drawRoundRect(rect, radius, radius, fill)

        // Сканлайны (drain-вайб)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (mode == WidgetPrefs.BG_LIGHT_GLASS) 0x12000000 else 0x18FFFFFF
            strokeWidth = maxOf(1f, density * 0.8f)
        }
        val step = maxOf(3f, h / 34f)
        var y = step
        while (y < h) {
            canvas.drawLine(rect.left + radius * 0.2f, y, rect.right - radius * 0.2f, y, line)
            y += step
        }

        // Верхний блик
        val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * 0.55f,
                if (mode == WidgetPrefs.BG_LIGHT_GLASS) 0x33FFFFFF.toInt() else 0x2EFFFFFF.toInt(),
                0x00000000, Shader.TileMode.CLAMP
            )
        }
        val glossRect = RectF(0f, 0f, w.toFloat(), h * 0.55f)
        canvas.drawRoundRect(glossRect, radius, radius, gloss)

        // Тонкая хромовая окантовка
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, density)
            pathEffect = CornerPathEffect(radius * 0.5f)
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                0x66FFFFFF.toInt(), 0x22FFFFFF.toInt(), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, border)
    }

    // ---------- Текст ----------

    /**
     * Глиф с его «чернильными» границами. Метрики advance у декоративных шрифтов
     * (вроде Cybersigilism) сильно шире реального контура, поэтому позиционируем
     * каждый символ по фактическому контуру из getTextBounds.
     */
    private data class Glyph(
        val text: String,
        val tf: Typeface,
        val inkLeft: Float,   // смещение контура от точки отрисовки
        val inkWidth: Float,  // ширина контура
        val top: Float,       // верх контура относительно базовой линии
        val bottom: Float     // низ контура относительно базовой линии
    )

    private fun layoutGlyphs(
        text: String,
        typeface: Typeface,
        textSize: Float,
        tracking: Float
    ): Pair<List<Glyph>, Float> {
        val main = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSize
        }
        val fallback = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = Typeface.DEFAULT
            this.textSize = textSize
        }
        val bounds = Rect()
        val glyphs = mutableListOf<Glyph>()
        for (ch in text) {
            val useMain = main.hasGlyph(ch.toString())
            val p = if (useMain) main else fallback
            p.getTextBounds(ch.toString(), 0, 1, bounds)
            glyphs.add(
                Glyph(
                    text = ch.toString(),
                    tf = if (useMain) typeface else Typeface.DEFAULT,
                    inkLeft = bounds.left.toFloat(),
                    inkWidth = maxOf(bounds.width().toFloat(), 1f),
                    top = bounds.top.toFloat(),
                    bottom = bounds.bottom.toFloat()
                )
            )
        }
        val gap = tracking * textSize
        val total = glyphs.sumOf { it.inkWidth.toDouble() }.toFloat() + gap * (glyphs.size - 1)
        return glyphs to total
    }

    private fun drawClockText(
        canvas: Canvas,
        w: Int,
        h: Int,
        time: String,
        accent: Int,
        density: Float,
        typeface: Typeface,
        scale: Float,
        chromeKey: String,
        tracking: Float
    ) {
        // Подбор размера: сначала по метрикам на 100, затем финальный расчёт
        val (_, total100) = layoutGlyphs(time, typeface, 100f, tracking)
        val byHeight = h * 0.58f
        val byWidth = 100f * (w * 0.94f) / total100
        val textSize = min(byHeight, byWidth) * scale.coerceIn(0.4f, 2.0f)

        val (glyphs, totalW) = layoutGlyphs(time, typeface, textSize, tracking)
        val gap = tracking * textSize

        // Центрируем по вертикали по фактическим границам надписи, а не по базовой линии
        val inkTop = glyphs.minOf { it.top }
        val inkBottom = glyphs.maxOf { it.bottom }
        val baseline = h / 2f - (inkTop + inkBottom) / 2f

        // Общий хром-градиент по вертикальным границам всей строки,
        // чтобы полосы были на одной высоте во всех символах
        val chrome = chromeShader(
            chromeKey, textSize,
            inkTop, inkTop + (inkBottom - inkTop) * 1.12f
        )

        var x = (w - totalW) / 2f
        for (g in glyphs) {
            canvas.save()
            // контур глифа начинается в точке x
            canvas.translate(x - g.inkLeft, 0f)
            drawGlyph(canvas, g, textSize, baseline, accent, density, chrome)
            canvas.restore()
            x += g.inkWidth + gap
        }
    }

    /** Свечение (два прохода) + хром для одного глифа. */
    private fun drawGlyph(
        canvas: Canvas,
        glyph: Glyph,
        textSize: Float,
        baseline: Float,
        accent: Int,
        density: Float,
        chromeShader: Shader
    ) {
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = glyph.tf
            this.textSize = textSize
            textAlign = Paint.Align.LEFT
            style = Paint.Style.STROKE
            strokeWidth = textSize * 0.035f
            color = accent
            alpha = 130
            maskFilter = BlurMaskFilter(textSize * 0.07f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawText(glyph.text, 0f, baseline, glow)
        glow.alpha = 200
        glow.strokeWidth = textSize * 0.012f
        glow.maskFilter = BlurMaskFilter(textSize * 0.025f, BlurMaskFilter.Blur.NORMAL)
        canvas.drawText(glyph.text, 0f, baseline, glow)

        val chrome = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = glyph.tf
            this.textSize = textSize
            textAlign = Paint.Align.LEFT
            setShadowLayer(density * 3f, 0f, density * 2f, 0xB3000000.toInt())
            shader = chromeShader
        }
        canvas.drawText(glyph.text, 0f, baseline, chrome)
    }

    /**
     * Градиенты «хрома» по мотивам палитры Cybersigilism:
     * серебро/чёрное, holographic (purple-chrome-green) и неоновые акценты.
     */
    private fun chromeShader(key: String, textSize: Float, y0: Float, y1: Float): Shader {
        // (позиции, цвета, наклон по X)
        data class Style(val pos: FloatArray, val colors: IntArray, val slant: Float)

        val style = when (key) {
            "liquid" -> Style( // резкие полосы, лёгкий наклон — «расплавленный» металл
                floatArrayOf(0f, 0.20f, 0.34f, 0.38f, 0.55f, 0.62f, 0.78f, 1f),
                intArrayOf(
                    0xFFFFFFFF.toInt(), 0xFF9FB2C6.toInt(), 0xFF141A23.toInt(), 0xFFFFFFFF.toInt(),
                    0xFF5A6B7E.toInt(), 0xFFE9F1FA.toInt(), 0xFF6E7E90.toInt(), 0xFFF5F9FF.toInt()
                ),
                0.22f
            )
            "black" -> Style( // black-on-black: тёмные полосы + тонкая серебряная линия
                floatArrayOf(0f, 0.30f, 0.50f, 0.54f, 0.80f, 1f),
                intArrayOf(
                    0xFF3A4553.toInt(), 0xFF10151C.toInt(), 0xFFE8EEF6.toInt(),
                    0xFF0B0E13.toInt(), 0xFF161C24.toInt(), 0xFF2A3441.toInt()
                ),
                0f
            )
            "holo" -> Style( // iridescent: purple → chrome → green, как на референсе
                floatArrayOf(0f, 0.26f, 0.45f, 0.62f, 0.82f, 1f),
                intArrayOf(
                    0xFFF2EFFF.toInt(), 0xFFBF00FF.toInt(), 0xFFE8E8E8.toInt(),
                    0xFF58FF9B.toInt(), 0xFF0D3A22.toInt(), 0xFFE8E8E8.toInt()
                ),
                0f
            )
            "purple" -> Style( // electric purple #BF00FF
                floatArrayOf(0f, 0.28f, 0.47f, 0.50f, 0.62f, 0.85f, 1f),
                intArrayOf(
                    0xFFF7EDFF.toInt(), 0xFFD9A8FF.toInt(), 0xFF3A0A4F.toInt(), 0xFFF6E9FF.toInt(),
                    0xFFA855F7.toInt(), 0xFF6E1E91.toInt(), 0xFFE9D8FF.toInt()
                ),
                0f
            )
            "green" -> Style( // neon green #00FF41 на тёмном
                floatArrayOf(0f, 0.28f, 0.47f, 0.50f, 0.62f, 0.85f, 1f),
                intArrayOf(
                    0xFFF0FFF4.toInt(), 0xFF6CFF9E.toInt(), 0xFF0A3D1C.toInt(), 0xFFEAFFF2.toInt(),
                    0xFF39FF6E.toInt(), 0xFF14522A.toInt(), 0xFFC6FFD8.toInt()
                ),
                0f
            )
            "blood" -> Style( // blood red #CC0000
                floatArrayOf(0f, 0.28f, 0.47f, 0.50f, 0.62f, 0.85f, 1f),
                intArrayOf(
                    0xFFFFECEC.toInt(), 0xFFFF8A8A.toInt(), 0xFF4A0808.toInt(), 0xFFFFE9E9.toInt(),
                    0xFFE63946.toInt(), 0xFF7A1218.toInt(), 0xFFFFC9C9.toInt()
                ),
                0f
            )
            else -> Style( // классический silver chrome
                floatArrayOf(0f, 0.30f, 0.47f, 0.50f, 0.58f, 0.80f, 1f),
                intArrayOf(
                    0xFFFFFFFF.toInt(), 0xFFB7C5D8.toInt(), 0xFF3E4A57.toInt(), 0xFFF6F9FF.toInt(),
                    0xFF8B99A8.toInt(), 0xFFC9D5E3.toInt(), 0xFFFFFFFF.toInt()
                ),
                0f
            )
        }

        return LinearGradient(
            0f, y0, textSize * style.slant, y1,
            style.colors, style.pos, Shader.TileMode.CLAMP
        )
    }

    // ---------- Утилиты цвета ----------

    private fun lighten(color: Int, factor: Float): Int {
        val r = min(255, ((color shr 16 and 0xFF) * factor).toInt())
        val g = min(255, ((color shr 8 and 0xFF) * factor).toInt())
        val b = min(255, ((color and 0xFF) * factor).toInt())
        return Color.argb(color ushr 24, r, g, b)
    }

    private fun darken(color: Int, factor: Float): Int =
        Color.argb(
            color ushr 24,
            ((color shr 16 and 0xFF) * factor).toInt(),
            ((color shr 8 and 0xFF) * factor).toInt(),
            ((color and 0xFF) * factor).toInt()
        )
}
