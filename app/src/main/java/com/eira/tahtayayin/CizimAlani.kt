package com.eira.tahtayayin

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View

/** Tablette cizim yapilan tuval. Her hareket Cizim modeline ve oradan tahtaya gider. */
class CizimAlani(ctx: Context) : View(ctx) {

    var tip = "kalem"
    var renk = 0xFF111827.toInt()
    var boyutNo = 1
    var parmakAcik = true
    var degisti: (() -> Unit)? = null

    private var katman: Bitmap? = null
    private var kc: Canvas? = null
    private var aktif: Cizgi? = null

    private val silXfer = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    private val cizgiBoya = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dolguBoya = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val izgaraBoya = Paint().apply {
        color = 0xFFDBE3EE.toInt()
        strokeWidth = 1.5f
    }
    private val lazerBoya = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val tampon = FloatArray(1024)
    private class LazerNokta(val x: Float, val y: Float, val t: Long)
    private val lazerIz = ArrayDeque<LazerNokta>()

    companion object {
        private val KALEM = floatArrayOf(3f, 6f, 12f)
        private val FOSFOR = floatArrayOf(18f, 30f, 44f)
        private val SILGI = floatArrayOf(24f, 48f, 96f)
        const val LAZER_SURE = 700L

        fun arkaRengi(a: String): Int = if (a == "siyah") 0xFF0F172A.toInt() else Color.WHITE
    }

    private fun kalinlik(): Float = when (tip) {
        "fosfor" -> FOSFOR[boyutNo]
        "silgi" -> SILGI[boyutNo]
        else -> KALEM[boyutNo]
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        katman?.recycle()
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        katman = b
        kc = Canvas(b)
        Cizim.boyut(w.toFloat(), h.toFloat())
        hepsiniCiz()
    }

    /** Model degistiginde (geri al, sayfa vb.) tum katmani bastan cizer. */
    fun hepsiniCiz() {
        val c = kc ?: return
        katman?.eraseColor(Color.TRANSPARENT)
        synchronized(Cizim.kilit) {
            for (z in Cizim.sayfa.cizgiler) {
                if (z === aktif && z.tip == "fosfor") continue
                tamCiz(c, z)
            }
        }
        invalidate()
    }

    private fun stil(p: Paint, z: Cizgi) {
        p.strokeWidth = z.kal
        if (z.tip == "silgi") {
            p.xfermode = silXfer
            p.color = Color.BLACK
        } else {
            p.xfermode = null
            p.color = z.renk
            if (z.tip == "fosfor") p.alpha = 90
        }
    }

    private fun yol(z: Cizgi): Path {
        val n = z.n
        val l = z.boy
        val p = Path()
        p.moveTo(n[0], n[1])
        var i = 2
        while (i < l) {
            p.quadTo(n[i - 2], n[i - 1], (n[i - 2] + n[i]) / 2f, (n[i - 1] + n[i + 1]) / 2f)
            i += 2
        }
        p.lineTo(n[l - 2], n[l - 1])
        return p
    }

    private fun nokta(c: Canvas, z: Cizgi) {
        stil(dolguBoya, z)
        c.drawCircle(z.n[0], z.n[1], z.kal / 2f, dolguBoya)
    }

    private fun tamCiz(c: Canvas, z: Cizgi) {
        if (z.boy <= 2) {
            nokta(c, z)
            return
        }
        stil(cizgiBoya, z)
        c.drawPath(yol(z), cizgiBoya)
    }

    /** k. nokta geldiginde eklenen kucuk egri parcasi. */
    private fun parca(c: Canvas, z: Cizgi, k: Int) {
        if (k < 1) return
        val n = z.n
        val i = 2 * k
        val sx: Float
        val sy: Float
        if (k == 1) {
            sx = n[0]; sy = n[1]
        } else {
            sx = (n[i - 4] + n[i - 2]) / 2f; sy = (n[i - 3] + n[i - 1]) / 2f
        }
        val p = Path()
        p.moveTo(sx, sy)
        p.quadTo(n[i - 2], n[i - 1], (n[i - 2] + n[i]) / 2f, (n[i - 1] + n[i + 1]) / 2f)
        stil(cizgiBoya, z)
        c.drawPath(p, cizgiBoya)
    }

    private fun son(c: Canvas, z: Cizgi) {
        val n = z.n
        val l = z.boy
        if (l < 4) return
        stil(cizgiBoya, z)
        c.drawLine((n[l - 4] + n[l - 2]) / 2f, (n[l - 3] + n[l - 1]) / 2f, n[l - 2], n[l - 1], cizgiBoya)
    }

    private fun arkaCiz(canvas: Canvas) {
        val a = Cizim.arka
        canvas.drawColor(arkaRengi(a))
        if (a == "kareli" || a == "cizgili") {
            val g = Cizim.IZGARA
            var y = g
            while (y < height) {
                canvas.drawLine(0f, y, width.toFloat(), y, izgaraBoya)
                y += g
            }
            if (a == "kareli") {
                var x = g
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height.toFloat(), izgaraBoya)
                    x += g
                }
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        arkaCiz(canvas)
        katman?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        val a = aktif
        if (a != null && a.tip == "fosfor" && a.boy > 2) {
            stil(cizgiBoya, a)
            canvas.drawPath(yol(a), cizgiBoya)
        }
        if (lazerIz.isNotEmpty()) {
            val simdi = SystemClock.uptimeMillis()
            while (lazerIz.isNotEmpty() && simdi - lazerIz.first().t > LAZER_SURE) lazerIz.removeFirst()
            for (p in lazerIz) {
                val oran = 1f - (simdi - p.t) / LAZER_SURE.toFloat()
                lazerBoya.color = 0xFFEF4444.toInt()
                lazerBoya.alpha = (oran * 200).toInt().coerceIn(0, 255)
                canvas.drawCircle(p.x, p.y, 4f + 6f * oran, lazerBoya)
            }
            if (lazerIz.isNotEmpty()) postInvalidateOnAnimation()
        }
    }

    private fun lazerEkle(x: Float, y: Float) {
        lazerIz.addLast(LazerNokta(x, y, SystemClock.uptimeMillis()))
        Cizim.lazer(x, y)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val arac = e.getToolType(0)
        if (!parmakAcik && arac == MotionEvent.TOOL_TYPE_FINGER && aktif == null) return true

        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = e.x
                val y = e.y
                if (tip == "lazer") {
                    lazerEkle(x, y)
                } else {
                    val z = Cizim.basla(tip, renk, kalinlik(), x, y)
                    aktif = z
                    if (z.tip != "fosfor") kc?.let { nokta(it, z) }
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (e.pointerCount > 1 && tip != "lazer" && aktif == null) return true
                var adet = 0
                val z = aktif
                var sonX = if (z != null) z.n[z.boy - 2] else Float.NaN
                var sonY = if (z != null) z.n[z.boy - 1] else Float.NaN
                val tarih = e.historySize
                for (hh in 0..tarih) {
                    val x = if (hh < tarih) e.getHistoricalX(0, hh) else e.getX(0)
                    val y = if (hh < tarih) e.getHistoricalY(0, hh) else e.getY(0)
                    if (tip == "lazer") {
                        if (hh == tarih) lazerEkle(x, y)
                        continue
                    }
                    // cok yakin noktalari atla (veri azalsin)
                    if (!sonX.isNaN() && Math.abs(x - sonX) < 1f && Math.abs(y - sonY) < 1f) continue
                    if (adet * 2 + 2 > tampon.size) break
                    tampon[adet * 2] = x
                    tampon[adet * 2 + 1] = y
                    adet++
                    sonX = x
                    sonY = y
                }
                if (z != null && adet > 0) {
                    val once = z.noktaSayisi
                    Cizim.ekle(z, tampon, adet)
                    if (z.tip != "fosfor") {
                        val c = kc
                        if (c != null) for (k in once until z.noktaSayisi) parca(c, z, k)
                    }
                }
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val z = aktif
                if (z != null) {
                    Cizim.bitir(z)
                    val c = kc
                    if (c != null) {
                        if (z.tip == "fosfor") tamCiz(c, z) else son(c, z)
                    }
                    aktif = null
                    degisti?.invoke()
                }
                invalidate()
            }
        }
        return true
    }
}
