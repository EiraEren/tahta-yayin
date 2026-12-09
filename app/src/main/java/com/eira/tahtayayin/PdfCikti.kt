package com.eira.tahtayayin

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/** Dersin tum sayfalarini tek PDF yapar (tahtadan da /ders.pdf ile indirilir). */
object PdfCikti {
    private const val MAX_PIKSEL = 2000f

    fun olustur(): ByteArray {
        // modelin bir kopyasini al (cizim devam ederken guvenli olsun)
        class Kopya(val cizgiler: List<Cizgi>, val resim: Resim?)
        val (kopyalar, arka, w, h) = synchronized(Cizim.kilit) {
            Dortlu(Cizim.sayfalar.map { Kopya(ArrayList(it.cizgiler), it.resim) }, Cizim.arka, Cizim.w, Cizim.h)
        }
        val doc = PdfDocument()
        val silXfer = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        val cizgiBoya = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dolguBoya = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val izgara = Paint().apply { color = 0xFFDBE3EE.toInt() }
        val resimBoya = Paint(Paint.FILTER_BITMAP_FLAG)

        kopyalar.forEachIndexed { no, s ->
            // sayfa alani: ilk tuval + disariya tasan her sey
            val alan = RectF(0f, 0f, w, h)
            for (c in s.cizgiler) c.sinir()?.let { alan.union(it) }
            s.resim?.let { alan.union(it.dikdortgen()) }
            alan.inset(-16f, -16f)

            val olcek = minOf(2f, MAX_PIKSEL / maxOf(alan.width(), alan.height()))
            val bw = maxOf(1, (alan.width() * olcek).toInt())
            val bh = maxOf(1, (alan.height() * olcek).toInt())
            val tam = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val c = Canvas(tam)
            c.drawColor(CizimAlani.arkaRengi(arka))
            c.save()
            c.scale(olcek, olcek)
            c.translate(-alan.left, -alan.top)
            if (arka == "kareli" || arka == "cizgili") {
                izgara.strokeWidth = 1.5f
                val g = Cizim.IZGARA
                var y = Math.floor((alan.top / g).toDouble()).toFloat() * g
                while (y < alan.bottom) {
                    c.drawLine(alan.left, y, alan.right, y, izgara); y += g
                }
                if (arka == "kareli") {
                    var x = Math.floor((alan.left / g).toDouble()).toFloat() * g
                    while (x < alan.right) {
                        c.drawLine(x, alan.top, x, alan.bottom, izgara); x += g
                    }
                }
            }
            val rs = s.resim
            val rb = rs?.bitmap()
            if (rs != null && rb != null) c.drawBitmap(rb, null, rs.dikdortgen(), resimBoya)
            c.restore()

            // cizgiler ayri katmanda (silgi sadece cizgileri silsin)
            val katman = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val kc = Canvas(katman)
            kc.scale(olcek, olcek)
            kc.translate(-alan.left, -alan.top)
            for (z in s.cizgiler) CizimAlani.tamCiz(kc, z, cizgiBoya, dolguBoya, silXfer)
            c.drawBitmap(katman, 0f, 0f, null)
            katman.recycle()

            // PDF sayfasi: uzun kenar 842 pt (A4 yatay genisligi)
            val pw: Int
            val ph: Int
            if (bw >= bh) {
                pw = 842; ph = maxOf(1, (842f * bh / bw).toInt())
            } else {
                ph = 842; pw = maxOf(1, (842f * bw / bh).toInt())
            }
            val sayfa = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, no + 1).create())
            sayfa.canvas.drawColor(Color.WHITE)
            sayfa.canvas.drawBitmap(tam, Rect(0, 0, bw, bh), Rect(0, 0, pw, ph), Paint(Paint.FILTER_BITMAP_FLAG))
            doc.finishPage(sayfa)
            tam.recycle()
        }
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    private data class Dortlu<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
