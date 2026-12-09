package com.eira.tahtayayin

import android.graphics.drawable.GradientDrawable

/** Elektrik Ofisi / "Eren'in Odasi" paneliyle ayni tema. */
object Renk {
    val ARKA = 0xFF080B26.toInt()
    val ARKA_ISIK = 0xFF141C5E.toInt()
    val KART = 0xFF141947.toInt()
    val PANEL2 = 0xFF1B2160.toInt()
    val KART2 = 0xFF232A6B.toInt()
    val CIZGI = 0xFF2C3577.toInt()
    val MAVI = 0xFF7FA6FF.toInt()
    val MAVI_KOYU = 0xFF3B5BDB.toInt()
    val TURKUAZ = 0xFF38BDF8.toInt()
    val MOR = 0xFFA78BFA.toInt()
    val YESIL = 0xFF4ADE80.toInt()
    val KIRMIZI = 0xFFF87171.toInt()
    val SARI = 0xFFFACC15.toInt()
    val YAZI = 0xFFEEF1FF.toInt()
    val SOLUK = 0xFFA7B0E2.toInt()
}

object Tema {
    fun alfa(renk: Int, a: Int): Int = (renk and 0x00FFFFFF) or (a shl 24)

    /** Ince cerceveli koyu kart. */
    fun kart(d: Float, r: Int = 20, renk: Int = Renk.KART) = GradientDrawable().apply {
        setColor(renk)
        cornerRadius = r * d
        setStroke(maxOf(1, d.toInt()), Renk.CIZGI)
    }

    /** Renkli ama yumusak ikon kutusu (renk tonlu zemin + cerceve). */
    fun ikon(d: Float, renk: Int, r: Int = 14, oval: Boolean = false) = GradientDrawable().apply {
        if (oval) shape = GradientDrawable.OVAL else cornerRadius = r * d
        setColor(alfa(renk, 0x3A))
        setStroke(maxOf(1, d.toInt()), alfa(renk, 0x90))
    }

    /** Mavi gecisli ana dugme. */
    fun gecis(d: Float, r: Int = 30, oval: Boolean = false, renkler: IntArray = intArrayOf(Renk.MAVI_KOYU, Renk.MAVI)) =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, renkler).apply {
            if (oval) shape = GradientDrawable.OVAL else cornerRadius = r * d
        }

    /** Sayfa zemini: sol ustte hafif isikli lacivert. */
    fun zemin(d: Float) = GradientDrawable().apply {
        gradientType = GradientDrawable.RADIAL_GRADIENT
        colors = intArrayOf(Renk.ARKA_ISIK, Renk.ARKA)
        gradientRadius = 700f * d
        setGradientCenter(0.25f, 0.12f)
    }
}
