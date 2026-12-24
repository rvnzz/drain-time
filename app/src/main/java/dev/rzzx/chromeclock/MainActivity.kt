package dev.rzzx.chromeclock

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private companion object {
        const val REQUEST_PICK_PHOTO = 42
    }

    private lateinit var preview: ImageView
    private lateinit var previewTitle: TextView
    private lateinit var sizeLabel: TextView
    private lateinit var trackingLabel: TextView
    private lateinit var posLabel: TextView
    private lateinit var wallSizeLabel: TextView

    private fun prefsGetBool(): Boolean =
        WidgetPrefs.get(this).getBoolean(WidgetPrefs.KEY_WALL_SCANLINES, true)

    private fun installWallpaper() {
        val cn = ComponentName(this, DrainWallpaperService::class.java)
        val intent = Intent(android.app.WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            .putExtra(android.app.WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, cn)
        try {
            startActivity(intent)
        } catch (e: Exception) {
            startActivity(Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
        }
    }

    private fun pickWallpaperPhoto() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(Intent.createChooser(intent, "Выбери фото фона"), REQUEST_PICK_PHOTO)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_PICK_PHOTO && resultCode == RESULT_OK) {
            val uri = data?.data
            if (uri != null && WallpaperPhotoStore.save(this, uri)) {
                Toast.makeText(this, "Фон обоев обновлён", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Не удалось загрузить фото", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun buildPosSlider(): android.widget.SeekBar {
        val dip = resources.displayMetrics.density
        val bar = android.widget.SeekBar(this)
        bar.max = 100
        val pos = WidgetPrefs.get(this).getFloat(WidgetPrefs.KEY_WALL_POS, WidgetPrefs.DEFAULT_WALL_POS)
        bar.progress = (((pos - 0.03f) / 0.94f) * 100f).toInt().coerceIn(0, 100)
        bar.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dip * 8
            setColor(0xFF131824.toInt())
        }
        bar.thumb?.setTint(0xFF8FA0B8.toInt())
        bar.progressTintList = android.content.res.ColorStateList.valueOf(0xFF8FA0B8.toInt())
        updatePosLabel(pos)
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val p = 0.03f + progress / 100f * 0.94f
                WidgetPrefs.get(this@MainActivity).edit().putFloat(WidgetPrefs.KEY_WALL_POS, p).apply()
                updatePosLabel(p)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        return bar
    }

    private fun updatePosLabel(pos: Float) {
        posLabel.text = "${(pos * 100).toInt()}% высоты экрана"
    }

    private fun buildWallSizeSlider(): android.widget.SeekBar {
        val dip = resources.displayMetrics.density
        val bar = android.widget.SeekBar(this)
        // 40% .. 140% ширины экрана
        bar.max = 100
        val size = WidgetPrefs.get(this).getFloat(WidgetPrefs.KEY_WALL_SIZE, WidgetPrefs.DEFAULT_WALL_SIZE)
        bar.progress = ((size - 0.4f) / 1.0f * 100f).toInt().coerceIn(0, 100)
        bar.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dip * 8
            setColor(0xFF131824.toInt())
        }
        bar.thumb?.setTint(0xFF8FA0B8.toInt())
        bar.progressTintList = android.content.res.ColorStateList.valueOf(0xFF8FA0B8.toInt())
        updateWallSizeLabel(size)
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val s = 0.4f + progress / 100f
                WidgetPrefs.get(this@MainActivity).edit().putFloat(WidgetPrefs.KEY_WALL_SIZE, s).apply()
                updateWallSizeLabel(s)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        return bar
    }

    private fun updateWallSizeLabel(size: Float) {
        wallSizeLabel.text = "${(size * 100).toInt()}% ширины экрана"
    }

    private var bgMode = WidgetPrefs.BG_DARK_GLASS
    private var bgColor = WidgetPrefs.DEFAULT_BG_COLOR
    private var accent = WidgetPrefs.DEFAULT_ACCENT
    private var fontKey = WidgetPrefs.DEFAULT_FONT
    private var fontScale = WidgetPrefs.DEFAULT_FONT_SCALE
    private var chromeKey = WidgetPrefs.DEFAULT_CHROME
    private var tracking = WidgetPrefs.DEFAULT_TRACKING

    private val bgSwatches = mutableListOf<SwatchView>()
    private val accentSwatches = mutableListOf<SwatchView>()
    private val fontItems = mutableListOf<Pair<TextView, GradientDrawable>>()
    private val chromeItems = mutableListOf<Pair<TextView, GradientDrawable>>()

    private val handler = Handler(Looper.getMainLooper())
    private val previewTicker = object : Runnable {
        override fun run() {
            drawPreview()
            handler.postDelayed(this, 60_000L - (System.currentTimeMillis() % 60_000))
        }
    }

    private class SwatchView(activity: Activity, val color: Int) : View(activity) {
        fun setPicked(selected: Boolean) {
            // Заливка через градиент из двух одинаковых стопов — тот же путь
            // отрисовки, что у рабочих свотчей «Тип хрома» (setColor в некоторых
            // прошивках не отрисовывается)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(color, color)
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(
                    dip(if (selected) 3 else 1),
                    if (selected) 0xFFFFFFFF.toInt() else 0x66FFFFFF.toInt()
                )
            }
        }
        private fun dip(v: Int) = (v * resources.displayMetrics.density).toInt()
    }

    /** Красивые названия для списка шрифтов. */
    private val fontNames = mapOf(
        "cybersigilism" to "Cybersigilism",
        "unifrakturcook" to "UnifrakturCook",
        "unifrakturmaguntia" to "UnifrakturMaguntia",
        "metalmania" to "Metal Mania",
        "creepster" to "Creepster",
        "megrim" to "Megrim",
        "orbitron" to "Orbitron",
        "sharetechmono" to "Share Tech Mono"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = WidgetPrefs.get(this)
        bgMode = prefs.getString(WidgetPrefs.KEY_BG_MODE, WidgetPrefs.BG_DARK_GLASS) ?: WidgetPrefs.BG_DARK_GLASS
        bgColor = prefs.getInt(WidgetPrefs.KEY_BG_COLOR, WidgetPrefs.DEFAULT_BG_COLOR)
        accent = prefs.getInt(WidgetPrefs.KEY_ACCENT, WidgetPrefs.DEFAULT_ACCENT)
        fontKey = prefs.getString(WidgetPrefs.KEY_FONT, WidgetPrefs.DEFAULT_FONT) ?: WidgetPrefs.DEFAULT_FONT
        fontScale = prefs.getFloat(WidgetPrefs.KEY_FONT_SCALE, WidgetPrefs.DEFAULT_FONT_SCALE)
        chromeKey = prefs.getString(WidgetPrefs.KEY_CHROME, WidgetPrefs.DEFAULT_CHROME) ?: WidgetPrefs.DEFAULT_CHROME
        tracking = prefs.getFloat(WidgetPrefs.KEY_TRACKING, WidgetPrefs.DEFAULT_TRACKING)

        setContentView(buildUi())
        drawPreview()
        handler.postDelayed(previewTicker, 60_000L - (System.currentTimeMillis() % 60_000))
    }

    override fun onDestroy() {
        handler.removeCallbacks(previewTicker)
        super.onDestroy()
    }

    // ---------- UI ----------

    private fun buildUi(): View {
        val dip = resources.displayMetrics.density
        fun dp(v: Int) = (v * dip).toInt()

        val root = ScrollView(this).apply { setBackgroundColor(0xFF07080B.toInt()) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }
        root.addView(col)

        // Заголовок в самом шрифте
        previewTitle = TextView(this).apply {
            text = "DRAIN://TIME"
            setTextColor(0xFFE7EEF7.toInt())
            textSize = 30f
            letterSpacing = 0.06f
            typeface = resources.getFont(R.font.cybersigilism)
            gravity = Gravity.CENTER
        }
        col.addView(previewTitle, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val subtitle = TextView(this).apply {
            text = "Y2K drain · Cybersigilism · MMXXVI"
            setTextColor(0xFF5E6B7C.toInt())
            textSize = 12f
            letterSpacing = 0.18f
            gravity = Gravity.CENTER
        }
        col.addView(subtitle, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) })

        // Превью
        preview = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        col.addView(
            preview,
            LinearLayout.LayoutParams(-1, dp(170)).apply { bottomMargin = dp(24) }
        )

        col.addView(sectionLabel("ШРИФТ"))
        buildFontList(col)

        col.addView(sectionLabel("РАЗМЕР ШРИФТА"))
        sizeLabel = TextView(this).apply {
            setTextColor(0xFFD6DEE9.toInt())
            textSize = 14f
            setPadding(0, 0, 0, dp(6))
        }
        col.addView(sizeLabel)
        col.addView(buildSizeSlider())

        col.addView(sectionLabel("МЕЖЗНАКОВЫЙ ИНТЕРВАЛ"))
        trackingLabel = TextView(this).apply {
            setTextColor(0xFFD6DEE9.toInt())
            textSize = 14f
            setPadding(0, 0, 0, dp(6))
        }
        col.addView(trackingLabel)
        col.addView(buildTrackingSlider())

        col.addView(sectionLabel("ТИП ХРОМА"))
        buildChromeList(col)

        col.addView(sectionLabel("ЖИВЫЕ ОБОИ"))
        col.addView(
            button("УСТАНОВИТЬ КАК ОБОИ", 0xFF131824.toInt()) { installWallpaper() },
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        )
        col.addView(
            button("ВЫБРАТЬ ФОН-ФОТО", 0xFF0B0E15.toInt()) { pickWallpaperPhoto() },
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
        )

        col.addView(sectionLabel("ПОЛОЖЕНИЕ ЧАСОВ НА ОБОЯХ"))
        posLabel = TextView(this).apply {
            setTextColor(0xFFD6DEE9.toInt())
            textSize = 14f
            setPadding(0, 0, 0, dp(6))
        }
        col.addView(posLabel)
        col.addView(buildPosSlider())

        col.addView(sectionLabel("РАЗМЕР ЧАСОВ НА ОБОЯХ"))
        wallSizeLabel = TextView(this).apply {
            setTextColor(0xFFD6DEE9.toInt())
            textSize = 14f
            setPadding(0, 0, 0, dp(6))
        }
        col.addView(wallSizeLabel)
        col.addView(buildWallSizeSlider())

        val scan = android.widget.CheckBox(this).apply {
            text = "Сканлайны на обоях"
            textSize = 15f
            setTextColor(0xFFD6DEE9.toInt())
            isChecked = prefsGetBool()
            setOnCheckedChangeListener { _, checked ->
                WidgetPrefs.get(this@MainActivity).edit()
                    .putBoolean(WidgetPrefs.KEY_WALL_SCANLINES, checked).apply()
            }
        }
        col.addView(
            scan,
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(24) }
        )

        col.addView(sectionLabel("ФОН"))
        col.addView(
            radio(
                listOf(
                    "Прозрачный" to WidgetPrefs.BG_TRANSPARENT,
                    "Тёмное стекло" to WidgetPrefs.BG_DARK_GLASS,
                    "Светлое стекло" to WidgetPrefs.BG_LIGHT_GLASS,
                    "Сплошной цвет" to WidgetPrefs.BG_SOLID
                )
            ) { mode ->
                bgMode = mode
                bgRow.visibility = if (mode == WidgetPrefs.BG_SOLID) View.VISIBLE else View.GONE
                drawPreview()
            }
        )

        // Цвет фона (виден в режиме solid)
        bgRow = swatchRow(
            col,
            listOf(
                0xFF0A0E14.toInt(), 0xFF101828.toInt(), 0xFF14061F.toInt(),
                0xFF07130F.toInt(), 0xFF1C0710.toInt(), 0xFF1B1B1B.toInt(),
                0xFFF2F5FA.toInt(), 0xFFB9C6D6.toInt()
            ),
            bgSwatches, bgColor
        ) { c ->
            bgColor = c
            drawPreview()
        }

        col.addView(sectionLabel("ЦВЕТ СВЕЧЕНИЯ"))
        swatchRow(
            col,
            listOf(
                0xFFBFD4FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF9FB8FF.toInt(),
                0xFFB78CFF.toInt(), 0xFFFF9EC4.toInt(), 0xFFFF6B6B.toInt(),
                0xFF7DFFB0.toInt(), 0xFF7FE3FF.toInt()
            ),
            accentSwatches, accent
        ) { c ->
            accent = c
            drawPreview()
        }

        col.addView(
            button("ПРИМЕНИТЬ", 0xFF131824.toInt()) { saveAndUpdate() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24); bottomMargin = dp(10) }
        )

        col.addView(button("ДОБАВИТЬ ВИДЖЕТ НА ЭКРАН", 0xFF0B0E15.toInt()) { requestPin() })

        return root
    }

    private lateinit var bgRow: LinearLayout

    private fun buildFontList(parent: LinearLayout) {
        val dip = resources.displayMetrics.density
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ClockRenderer.FONT_MAP.keys.forEach { key ->
            val name = fontNames[key] ?: key
            val border = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dip * 12
            }
            val item = TextView(this).apply {
                text = name
                textSize = 22f
                setTextColor(0xFF9AA7B8.toInt())
                typeface = resources.getFont(ClockRenderer.FONT_MAP[key]!!)
                setPadding((dip * 14).toInt(), (dip * 10).toInt(), (dip * 14).toInt(), (dip * 10).toInt())
                background = border
                setOnClickListener {
                    fontKey = key
                    highlightFontItems()
                    drawPreview()
                }
            }
            fontItems.add(item to border)
            list.addView(
                item,
                LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dip.toInt() * 8 }
            )
        }
        highlightFontItems()
        parent.addView(
            list,
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dip.toInt() * 20 }
        )
    }

    private fun highlightFontItems() {
        fontItems.forEach { (view, border) ->
            val selected = view.text == (fontNames[fontKey] ?: fontKey)
            view.setTextColor(if (selected) 0xFFE7EEF7.toInt() else 0xFF9AA7B8.toInt())
            border.setColor(0x00000000)
            border.setStroke(
                (resources.displayMetrics.density * 2).toInt(),
                if (selected) 0xFF8FA0B8.toInt() else 0x22FFFFFF.toInt()
            )
        }
    }

    private fun buildChromeList(parent: LinearLayout) {
        val dip = resources.displayMetrics.density
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ClockRenderer.CHROME_MAP.forEach { (key, name) ->
            val border = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dip * 12
                setStroke(
                    (dip * 2).toInt(),
                    if (key == chromeKey) 0xFF8FA0B8.toInt() else 0x22FFFFFF.toInt()
                )
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding((dip * 12).toInt(), (dip * 8).toInt(), (dip * 12).toInt(), (dip * 8).toInt())
                background = border
                addView(View(this@MainActivity).apply {
                    layoutParams = LinearLayout.LayoutParams((dip * 52).toInt(), (dip * 26).toInt())
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        ClockRenderer.CHROME_SWATCH[key]
                    ).apply { cornerRadius = dip * 6 }
                })
                addView(TextView(this@MainActivity).apply {
                    text = name
                    textSize = 16f
                    setTextColor(
                        if (key == chromeKey) 0xFFE7EEF7.toInt() else 0xFF9AA7B8.toInt()
                    )
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                        marginStart = (dip * 14).toInt()
                    }
                })
                setOnClickListener {
                    chromeKey = key
                    highlightChromeItems()
                    drawPreview()
                }
            }
            chromeItems.add(
                (row.getChildAt(1) as TextView) to border
            )
            list.addView(
                row,
                LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (dip * 8).toInt() }
            )
        }
        parent.addView(
            list,
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (dip * 20).toInt() }
        )
    }

    private fun highlightChromeItems() {
        chromeItems.forEach { (label, border) ->
            val selected = label.text.toString() == (ClockRenderer.CHROME_MAP[chromeKey] ?: chromeKey)
            label.setTextColor(if (selected) 0xFFE7EEF7.toInt() else 0xFF9AA7B8.toInt())
            border.setStroke(
                (resources.displayMetrics.density * 2).toInt(),
                if (selected) 0xFF8FA0B8.toInt() else 0x22FFFFFF.toInt()
            )
        }
    }

    private fun buildSizeSlider(): SeekBar {
        val dip = resources.displayMetrics.density
        val bar = SeekBar(this)
        bar.max = 100
        bar.progress = ((fontScale - 0.5f) / 1.0f * 100f).toInt().coerceIn(0, 100)
        bar.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dip * 8
            setColor(0xFF131824.toInt())
        }
        bar.thumb?.setTint(0xFF8FA0B8.toInt())
        bar.progressTintList = android.content.res.ColorStateList.valueOf(0xFF8FA0B8.toInt())
        updateSizeLabel()
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                fontScale = 0.5f + progress / 100f
                updateSizeLabel()
                drawPreview()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        return bar
    }

    private fun buildTrackingSlider(): SeekBar {
        val dip = resources.displayMetrics.density
        val bar = SeekBar(this)
        // диапазон: -30% .. +30% от размера шрифта
        bar.max = 60
        bar.progress = ((tracking + 0.3f) * 100f).toInt().coerceIn(0, 60)
        bar.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dip * 8
            setColor(0xFF131824.toInt())
        }
        bar.thumb?.setTint(0xFF8FA0B8.toInt())
        bar.progressTintList = android.content.res.ColorStateList.valueOf(0xFF8FA0B8.toInt())
        updateTrackingLabel()
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                tracking = (progress - 30) / 100f
                updateTrackingLabel()
                drawPreview()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        return bar
    }

    private fun updateTrackingLabel() {
        val pct = (tracking * 100).toInt()
        trackingLabel.text = if (pct > 0) "+$pct%" else "$pct%"
    }

    private fun updateSizeLabel() {
        sizeLabel.text = "${(fontScale * 100).toInt()}%"
    }

    private fun sectionLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        setTextColor(0xFF8FA0B8.toInt())
        textSize = 12f
        letterSpacing = 0.14f
        setPadding(0, 0, 0, (resources.displayMetrics.density * 10).toInt())
    }

    private fun radio(
        options: List<Pair<String, String>>,
        onPick: (String) -> Unit
    ): RadioGroup {
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        options.forEach { (label, value) ->
            val rb = RadioButton(this).apply {
                id = android.view.View.generateViewId()
                this.text = label
                textSize = 15f
                setTextColor(0xFFD6DEE9.toInt())
                isChecked = value == bgMode
                setOnCheckedChangeListener { _, checked -> if (checked) onPick(value) }
            }
            group.addView(rb)
        }
        return group
    }

    private fun swatchRow(
        parent: LinearLayout,
        colors: List<Int>,
        registry: MutableList<SwatchView>,
        selected: Int,
        onPick: (Int) -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        registry.clear()
        val size = (resources.displayMetrics.density * 34).toInt()
        colors.forEach { c ->
            val v = SwatchView(this, c).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    setMargins(
                        (resources.displayMetrics.density * 6).toInt(), 0,
                        (resources.displayMetrics.density * 6).toInt(), 0
                    )
                }
                setPicked(c == selected)
                setOnClickListener {
                    registry.forEach { it.setPicked(false) }
                    setPicked(true)
                    onPick(c)
                }
            }
            registry.add(v)
            row.addView(v)
        }
        parent.addView(
            row,
            LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (resources.displayMetrics.density * 18).toInt() }
        )
        return row
    }

    private fun button(label: String, bg: Int, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 14f
            letterSpacing = 0.08f
            setTextColor(0xFFE7EEF7.toInt())
            isAllCaps = false
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = resources.displayMetrics.density * 14
                setColor(bg)
                setStroke(1, 0x33FFFFFF.toInt())
            }
            setOnClickListener { onClick() }
        }

    // ---------- Действия ----------

    private fun drawPreview() {
        val width = resources.displayMetrics.widthPixels - (resources.displayMetrics.density * 40).toInt()
        val height = (resources.displayMetrics.density * 150).toInt()
        val bmp = ClockRenderer.render(this, width, height, bgMode, bgColor, accent, fontKey, fontScale, chromeKey, tracking)
        preview.setImageBitmap(bmp)
    }

    private fun saveAndUpdate() {
        WidgetPrefs.get(this).edit()
            .putString(WidgetPrefs.KEY_BG_MODE, bgMode)
            .putInt(WidgetPrefs.KEY_BG_COLOR, bgColor)
            .putInt(WidgetPrefs.KEY_ACCENT, accent)
            .putString(WidgetPrefs.KEY_FONT, fontKey)
            .putFloat(WidgetPrefs.KEY_FONT_SCALE, fontScale)
            .putString(WidgetPrefs.KEY_CHROME, chromeKey)
            .putFloat(WidgetPrefs.KEY_TRACKING, tracking)
            .apply()
        ClockWidgetProvider.updateAll(this)
        Toast.makeText(this, "Виджеты обновлены", Toast.LENGTH_SHORT).show()
    }

    private fun requestPin() {
        saveAndUpdate()
        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, ClockWidgetProvider::class.java)
        val ok = manager.isRequestPinAppWidgetSupported &&
            manager.requestPinAppWidget(provider, null, null)
        if (!ok) {
            Toast.makeText(
                this,
                "Лончер не поддерживает автодобавление — зажми на рабочем столе и выбери виджет",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
