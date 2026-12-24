package dev.rzzx.chromeclock

import android.content.Context
import android.content.SharedPreferences

object WidgetPrefs {
    const val NAME = "clock_widget_prefs"

    const val KEY_BG_MODE = "bg_mode"      // transparent | dark_glass | light_glass | solid
    const val KEY_BG_COLOR = "bg_color"    // int ARGB для режима solid
    const val KEY_ACCENT = "accent_color"  // цвет свечения
    const val KEY_FONT = "font_key"        // ключ из ClockRenderer.FONT_MAP
    const val KEY_FONT_SCALE = "font_scale"// множитель размера шрифта
    const val KEY_CHROME = "chrome_key"    // ключ из ClockRenderer.CHROME_MAP
    const val KEY_TRACKING = "tracking"    // межзнаковый интервал, доля от размера шрифта
    const val KEY_WALL_POS = "wall_pos"    // вертикальное положение часов на обоях, 0..1
    const val KEY_WALL_SIZE = "wall_size"  // ширина часов на обоях, доля ширины экрана
    const val KEY_WALL_SCANLINES = "wall_scanlines" // сканлайны поверх фото на обоях

    const val BG_TRANSPARENT = "transparent"
    const val BG_DARK_GLASS = "dark_glass"
    const val BG_LIGHT_GLASS = "light_glass"
    const val BG_SOLID = "solid"

    const val DEFAULT_BG_COLOR = 0xFF0A0E14.toInt()
    const val DEFAULT_ACCENT = 0xFFBFD4FF.toInt()
    const val DEFAULT_FONT = "cybersigilism"
    const val DEFAULT_FONT_SCALE = 1.0f
    const val DEFAULT_CHROME = "silver"
    const val DEFAULT_TRACKING = -0.02f
    const val DEFAULT_WALL_POS = 0.16f
    const val DEFAULT_WALL_SIZE = 0.86f

    fun get(context: Context): SharedPreferences =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
}
