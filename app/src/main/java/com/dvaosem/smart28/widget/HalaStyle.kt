package com.dvaosem.smart28.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface

/** Per-widget look of the Hala widget (set in HalaConfigActivity): background opacity, colour, size, font, shown value. */
data class HalaStyle(val bg: Int, val color: Int, val size: Int, val font: Int, val value: Int) {
    companion object {
        val FONTS = listOf(
            "Štandardný" to Typeface.create("sans-serif", Typeface.NORMAL),
            "Tenký" to Typeface.create("sans-serif-thin", Typeface.NORMAL),
            "Svetlý" to Typeface.create("sans-serif-light", Typeface.NORMAL),
            "Tučný" to Typeface.create("sans-serif", Typeface.BOLD),
            "Zúžený" to Typeface.create("sans-serif-condensed", Typeface.NORMAL),
            "Serif" to Typeface.create("serif", Typeface.NORMAL),
            "Monospace" to Typeface.create("monospace", Typeface.NORMAL)
        )
        val COLORS = intArrayOf(0xFFECE6DD.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFE8A04C.toInt(),
            0xFF8FB58A.toInt(), 0xFF6FA8DC.toInt(), 0xFFE06666.toInt(), 0xFFF2D16B.toInt())
        /** Index = uložená hodnota: 0 doma (teplomer, inak vzduch v Hale), 1 podlaha, 2 cieľ, 3 vzduch pri termostate Hala. */
        val VALUES = listOf("Doma (teplomer)", "Podlaha", "Cieľ", "Hala – vzduch")

        private fun sp(c: Context) = c.getSharedPreferences("s28hala_style", Context.MODE_PRIVATE)

        fun load(c: Context, id: Int): HalaStyle {
            val p = sp(c)
            return HalaStyle(p.getInt("bg_$id", 93), p.getInt("col_$id", COLORS[0]), p.getInt("size_$id", 56),
                p.getInt("font_$id", 0), p.getInt("val_$id", 0))
        }

        fun delete(c: Context, ids: IntArray) {
            val e = sp(c).edit()
            for (id in ids) for (k in listOf("bg_", "col_", "size_", "font_", "val_")) e.remove(k + id)
            e.apply()
        }

        /** Draws [text] as a transparent bitmap with the chosen font/size/colour. */
        fun bitmap(c: Context, text: String, st: HalaStyle, alpha: Int = 255): Bitmap {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.typeface = FONTS[st.font.coerceIn(0, FONTS.size - 1)].second
            paint.textSize = st.size * c.resources.displayMetrics.scaledDensity
            paint.color = (st.color and 0x00FFFFFF) or (alpha shl 24)
            val fm = paint.fontMetrics
            val w = Math.ceil(paint.measureText(text).toDouble()).toInt() + 8
            val h = Math.ceil((fm.descent - fm.ascent).toDouble()).toInt() + 4
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            Canvas(bmp).drawText(text, 4f, 2f - fm.ascent, paint)
            return bmp
        }

        fun valueText(c: Context, st: HalaStyle): String {
            val s = Hala.snapshot(c) ?: return "–"
            val key = when (st.value) { 1 -> "floor"; 2 -> "set"; 3 -> "cur"; else -> if (s.has("home")) "home" else "cur" }
            return if (s.has(key)) Hala.fmt(s.getDouble(key)) + "°" else "–"
        }
    }
}
