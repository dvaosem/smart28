package com.dvaosem.smart28.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*

/** Settings of one Hala widget (opens when adding it and on long-press → settings). */
class HalaConfigActivity : Activity() {
    private var wid = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var st: HalaStyle
    private lateinit var preview: ImageView
    private var bg = 0; private var color = 0; private var size = 0; private var font = 0; private var value = 0

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setResult(RESULT_CANCELED)
        wid = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (wid == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        st = HalaStyle.load(this, wid)
        bg = st.bg; color = st.color; size = st.size; font = st.font; value = st.value

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(20), dp(20), dp(20)) }
        val sv = ScrollView(this).apply { addView(root) }
        setContentView(sv)

        fun label(t: String) = TextView(this).apply { text = t; textSize = 13f; setTextColor(0xFF9D9489.toInt()); setPadding(0, dp(16), 0, dp(4)) }
        fun title(t: String) = TextView(this).apply { text = t; textSize = 20f; setTextColor(0xFFECE6DD.toInt()) }

        root.addView(title("Widget Hala"))

        val pvBox = FrameLayout(this).apply { setBackgroundColor(0xFF6B655D.toInt()); setPadding(dp(8), dp(8), dp(8), dp(8)) }
        preview = ImageView(this).apply { adjustViewBounds = true; scaleType = ImageView.ScaleType.CENTER_INSIDE }
        pvBox.addView(preview, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(130), Gravity.CENTER))
        root.addView(pvBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })

        // value shown
        root.addView(label("Zobraziť"))
        val rgV = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        HalaStyle.VALUES.forEachIndexed { i, n -> rgV.addView(RadioButton(this).apply { text = n; id = 100 + i; setTextColor(0xFFECE6DD.toInt()) }) }
        rgV.check(100 + value)
        rgV.setOnCheckedChangeListener { _, cid -> value = cid - 100; draw() }
        root.addView(rgV)

        // font
        root.addView(label("Písmo"))
        val spF = Spinner(this)
        spF.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, HalaStyle.FONTS.map { it.first })
        spF.setSelection(font)
        spF.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { font = pos; draw() }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        root.addView(spF)

        // size
        root.addView(label("Veľkosť"))
        val sbS = SeekBar(this).apply { max = 120 - 16; progress = size - 16 }
        sbS.setOnSeekBarChangeListener(seek { size = it + 16; draw() })
        root.addView(sbS)

        // colour
        root.addView(label("Farba"))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val dots = ArrayList<View>()
        fun mark() { dots.forEachIndexed { i, d -> (d.background as GradientDrawable).setStroke(dp(3), if (HalaStyle.COLORS[i] == color) 0xFFFFFFFF.toInt() else 0xFF4A433C.toInt()) } }
        HalaStyle.COLORS.forEach { col ->
            val d = View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(col) }
                setOnClickListener { color = col; mark(); draw() }
            }
            dots.add(d)
            row.addView(d, LinearLayout.LayoutParams(dp(34), dp(34)).apply { rightMargin = dp(8) })
        }
        mark()
        root.addView(HorizontalScrollView(this).apply { addView(row) })

        // background opacity
        root.addView(label("Priehľadnosť pozadia (0 % = bez pozadia)"))
        val sbB = SeekBar(this).apply { max = 100; progress = bg }
        sbB.setOnSeekBarChangeListener(seek { bg = it; draw() })
        root.addView(sbB)

        val ok = Button(this).apply { text = "Hotovo"; setOnClickListener { save() } }
        root.addView(ok, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(24) })
        draw()
    }

    private fun seek(f: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { f(p) }
        override fun onStartTrackingTouch(s: SeekBar?) {}
        override fun onStopTrackingTouch(s: SeekBar?) {}
    }

    private fun current() = HalaStyle(bg, color, size, font, value)

    private fun draw() {
        val s = current()
        preview.setImageBitmap(HalaStyle.bitmap(this, HalaStyle.valueText(this, s), s))
    }

    private fun save() {
        getSharedPreferences("s28hala_style", MODE_PRIVATE).edit()
            .putInt("bg_$wid", bg).putInt("col_$wid", color).putInt("size_$wid", size)
            .putInt("font_$wid", font).putInt("val_$wid", value).apply()
        HalaWidget.render(this, AppWidgetManager.getInstance(this), wid)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
        finish()
    }
}
