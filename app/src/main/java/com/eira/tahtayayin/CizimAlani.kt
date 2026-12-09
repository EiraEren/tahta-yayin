package com.eira.tahtayayin

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Tablette cizim yapilan tuval.
 * - Tek parmak/kalem: cizer.  Iki parmak: yakinlastirir ve kaydirir (sonsuz tahta).
 * - Her hareket Cizim modeline ve oradan tahtaya gider.
 */
class CizimAlani(ctx: Context) : View(ctx) {

    var tip = "kalem"
    var renk = 0xFF111827.toInt()
    var boyutNo = 1
    var parmakAcik = true
    var degisti: (() -> Unit)? = null
    var gorunumDegisti: (() -> Unit)? = null

    private var katman: Bitmap? = null
    private var kc: Canvas? = null
    private var aktif: Cizgi? = null
    private val m = Matrix()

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
    private val resimBoya = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val lazerBoya = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val tampon = FloatArray(1024)
    private class LazerNokta(val x: Float, val y: Float, val t: Long)
    private val lazerIz = ArrayDeque<LazerNokta>()

    // sekil
    private var sekilX = 0f
    private var sekilY = 0f
    private var sekilVar = false
    private var sekilNok = FloatArray(0)
    private var sekilAdet = 0
    private var sonOnizleme = 0L

    // jestler
    private var jest = false
    private var jestBitti = false
    private var kaydir = false
    private var j0Span = 1f
    private var j0Fx = 0f
    private var j0Fy = 0f
    private var j0Z = 1f
    private var j0Tx = 0f
    private var j0Ty = 0f
    private var sonGorunum = 0L
    private var baslamaZamani = 0L

    companion object {
        private val KALEM = floatArrayOf(3f, 6f, 12f)
        private val FOSFOR = floatArrayOf(18f, 30f, 44f)
        private val SILGI = floatArrayOf(24f, 48f, 96f)
        const val LAZER_SURE = 700L
        val SEKILLER = setOf("cizgi", "ok", "dikdortgen", "elips")

        fun arkaRengi(a: String): Int = if (a == "siyah") 0xFF0F172A.toInt() else Color.WHITE

        // ---- ortak cizim yardimcilari (PDF ciktisi da kullanir)
        fun stil(p: Paint, z: Cizgi, silXfer: PorterDuffXfermode) {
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

        fun yol(z: Cizgi): Path {
            val n = z.n
            val l = z.boy
            val p = Path()
            p.moveTo(n[0], n[1])
            if (z.duz) {
                var i = 2
                while (i < l) {
                    p.lineTo(n[i], n[i + 1])
                    i += 2
                }
                return p
            }
            var i = 2
            while (i < l) {
                p.quadTo(n[i - 2], n[i - 1], (n[i - 2] + n[i]) / 2f, (n[i - 1] + n[i + 1]) / 2f)
                i += 2
            }
            p.lineTo(n[l - 2], n[l - 1])
            return p
        }

        fun tamCiz(c: Canvas, z: Cizgi, cizgi: Paint, dolgu: Paint, silXfer: PorterDuffXfermode) {
            if (z.boy <= 2) {
                stil(dolgu, z, silXfer)
                c.drawCircle(z.n[0], z.n[1], z.kal / 2f, dolgu)
                return
            }
            stil(cizgi, z, silXfer)
            c.drawPath(yol(z), cizgi)
        }

        /** Iki noktadan sekil noktalari uretir. */
        fun sekilNoktalari(tip: String, x0: Float, y0: Float, x1: Float, y1: Float, kal: Float): FloatArray {
            return when (tip) {
                "cizgi" -> floatArrayOf(x0, y0, x1, y1)
                "ok" -> {
                    val a = atan2(y1 - y0, x1 - x0)
                    val uz = hypot(x1 - x0, y1 - y0)
                    val bas = minOf(maxOf(kal * 4f, uz * 0.25f), kal * 4f + 40f)
                    floatArrayOf(
                        x0, y0, x1, y1,
                        x1 - bas * cos(a - 0.5f), y1 - bas * sin(a - 0.5f),
                        x1, y1,
                        x1 - bas * cos(a + 0.5f), y1 - bas * sin(a + 0.5f)
                    )
                }
                "dikdortgen" -> floatArrayOf(x0, y0, x1, y0, x1, y1, x0, y1, x0, y0)
                else -> { // elips
                    val cx = (x0 + x1) / 2f
                    val cy = (y0 + y1) / 2f
                    val rx = Math.abs(x1 - x0) / 2f
                    val ry = Math.abs(y1 - y0) / 2f
                    val adet = 73
                    val r = FloatArray(adet * 2)
                    for (i in 0 until adet) {
                        val t = (i * 2.0 * Math.PI / (adet - 1)).toFloat()
                        r[2 * i] = cx + rx * cos(t)
                        r[2 * i + 1] = cy + ry * sin(t)
                    }
                    r
                }
            }
        }
    }

    private fun kalinlik(): Float = when (tip) {
        "fosfor" -> FOSFOR[boyutNo]
        "silgi" -> SILGI[boyutNo]
        else -> KALEM[boyutNo]
    }

    private fun matrisGuncelle() {
        val s = Cizim.sayfa
        m.setScale(s.z, s.z)
        m.postTranslate(s.tx, s.ty)
    }

    private fun dunyaX(x: Float) = (x - Cizim.sayfa.tx) / Cizim.sayfa.z
    private fun dunyaY(y: Float) = (y - Cizim.sayfa.ty) / Cizim.sayfa.z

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

    private inline fun dunyada(c: Canvas, blok: (Canvas) -> Unit) {
        c.save()
        c.concat(m)
        blok(c)
        c.restore()
    }

    /** Model degistiginde (geri al, sayfa, zoom vb.) tum katmani bastan cizer. */
    fun hepsiniCiz() {
        val c = kc ?: return
        katman?.eraseColor(Color.TRANSPARENT)
        matrisGuncelle()
        dunyada(c) { cc ->
            synchronized(Cizim.kilit) {
                for (z in Cizim.sayfa.cizgiler) {
                    if (z === aktif && z.tip == "fosfor") continue
                    tamCiz(cc, z, cizgiBoya, dolguBoya, silXfer)
                }
            }
        }
        invalidate()
    }

    private fun nokta(c: Canvas, z: Cizgi) {
        dunyada(c) {
            stil(dolguBoya, z, silXfer)
            it.drawCircle(z.n[0], z.n[1], z.kal / 2f, dolguBoya)
        }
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
        dunyada(c) {
            stil(cizgiBoya, z, silXfer)
            it.drawPath(p, cizgiBoya)
        }
    }

    private fun son(c: Canvas, z: Cizgi) {
        val n = z.n
        val l = z.boy
        if (l < 4) return
        dunyada(c) {
            stil(cizgiBoya, z, silXfer)
            it.drawLine((n[l - 4] + n[l - 2]) / 2f, (n[l - 3] + n[l - 1]) / 2f, n[l - 2], n[l - 1], cizgiBoya)
        }
    }

    private fun izgaraCiz(canvas: Canvas) {
        val a = Cizim.arka
        if (a != "kareli" && a != "cizgili") return
        val s = Cizim.sayfa
        val g = Cizim.IZGARA * s.z
        if (g < 6f) return
        var y = s.ty % g
        if (y < 0) y += g
        while (y < height) {
            canvas.drawLine(0f, y, width.toFloat(), y, izgaraBoya)
            y += g
        }
        if (a == "kareli") {
            var x = s.tx % g
            if (x < 0) x += g
            while (x < width) {
                canvas.drawLine(x, 0f, x, height.toFloat(), izgaraBoya)
                x += g
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(arkaRengi(Cizim.arka))
        izgaraCiz(canvas)
        matrisGuncelle()
        val r = Cizim.sayfa.resim
        val rb = r?.bitmap()
        if (r != null && rb != null) {
            dunyada(canvas) { it.drawBitmap(rb, null, r.dikdortgen(), resimBoya) }
        }
        katman?.let { canvas.drawBitmap(it, 0f, 0f, null) }

        dunyada(canvas) { c ->
            val a = aktif
            if (a != null && a.tip == "fosfor" && a.boy > 2) {
                stil(cizgiBoya, a, silXfer)
                c.drawPath(yol(a), cizgiBoya)
            }
            if (sekilVar && sekilAdet > 1) {
                cizgiBoya.xfermode = null
                cizgiBoya.color = renk
                cizgiBoya.strokeWidth = KALEM[boyutNo] / Cizim.sayfa.z
                val p = Path()
                p.moveTo(sekilNok[0], sekilNok[1])
                for (i in 1 until sekilAdet) p.lineTo(sekilNok[2 * i], sekilNok[2 * i + 1])
                c.drawPath(p, cizgiBoya)
            }
            if (lazerIz.isNotEmpty()) {
                val simdi = SystemClock.uptimeMillis()
                while (lazerIz.isNotEmpty() && simdi - lazerIz.first().t > LAZER_SURE) lazerIz.removeFirst()
                val zz = Cizim.sayfa.z
                for (p in lazerIz) {
                    val oran = 1f - (simdi - p.t) / LAZER_SURE.toFloat()
                    lazerBoya.color = 0xFFEF4444.toInt()
                    lazerBoya.alpha = (oran * 200).toInt().coerceIn(0, 255)
                    c.drawCircle(p.x, p.y, (4f + 6f * oran) / zz, lazerBoya)
                }
            }
        }
        if (lazerIz.isNotEmpty()) postInvalidateOnAnimation()
    }

    private fun lazerEkle(x: Float, y: Float) {
        lazerIz.addLast(LazerNokta(x, y, SystemClock.uptimeMillis()))
        Cizim.lazer(x, y)
    }

    /** Gorunumu 1:1'e dondurur. */
    fun gorunumuSifirla() {
        Cizim.gorunum(1f, 0f, 0f)
        hepsiniCiz()
        gorunumDegisti?.invoke()
    }

    // ---------------- dokunma

    private fun bas(x: Float, y: Float) {
        val wx = dunyaX(x)
        val wy = dunyaY(y)
        baslamaZamani = SystemClock.uptimeMillis()
        when {
            tip == "lazer" -> lazerEkle(wx, wy)
            tip in SEKILLER -> {
                sekilVar = true
                sekilX = wx
                sekilY = wy
                sekilAdet = 0
            }
            else -> {
                val z = Cizim.basla(tip, renk, kalinlik() / Cizim.sayfa.z, wx, wy)
                aktif = z
                if (z.tip != "fosfor") kc?.let { nokta(it, z) }
            }
        }
        invalidate()
    }

    private fun hareket(e: MotionEvent) {
        val zoom = Cizim.sayfa.z
        if (tip == "lazer") {
            lazerEkle(dunyaX(e.getX(0)), dunyaY(e.getY(0)))
            invalidate()
            return
        }
        if (sekilVar) {
            val x1 = dunyaX(e.getX(0))
            val y1 = dunyaY(e.getY(0))
            sekilNok = sekilNoktalari(tip, sekilX, sekilY, x1, y1, KALEM[boyutNo] / zoom)
            sekilAdet = sekilNok.size / 2
            val simdi = SystemClock.uptimeMillis()
            if (simdi - sonOnizleme > 40) {
                Cizim.onizleme(renk, KALEM[boyutNo] / zoom, sekilNok, sekilAdet)
                sonOnizleme = simdi
            }
            invalidate()
            return
        }
        val z = aktif ?: return
        var adet = 0
        var sonX = z.n[z.boy - 2]
        var sonY = z.n[z.boy - 1]
        val esik = 1f / zoom
        val tarih = e.historySize
        for (hh in 0..tarih) {
            val sx = if (hh < tarih) e.getHistoricalX(0, hh) else e.getX(0)
            val sy = if (hh < tarih) e.getHistoricalY(0, hh) else e.getY(0)
            val x = dunyaX(sx)
            val y = dunyaY(sy)
            if (Math.abs(x - sonX) < esik && Math.abs(y - sonY) < esik) continue
            if (adet * 2 + 2 > tampon.size) break
            tampon[adet * 2] = x
            tampon[adet * 2 + 1] = y
            adet++
            sonX = x
            sonY = y
        }
        if (adet > 0) {
            val once = z.noktaSayisi
            Cizim.ekle(z, tampon, adet)
            if (z.tip != "fosfor") {
                val c = kc
                if (c != null) for (k in once until z.noktaSayisi) parca(c, z, k)
            }
        }
        invalidate()
    }

    private fun birak() {
        val z = aktif
        if (z != null) {
            Cizim.bitir(z)
            val c = kc
            if (c != null) {
                if (z.tip == "fosfor") dunyada(c) { tamCiz(it, z, cizgiBoya, dolguBoya, silXfer) } else son(c, z)
            }
            aktif = null
            degisti?.invoke()
        }
        if (sekilVar) {
            sekilVar = false
            if (sekilAdet > 1) {
                val zoom = Cizim.sayfa.z
                val yeni = Cizim.sekilEkle(renk, KALEM[boyutNo] / zoom, sekilNok, sekilAdet)
                kc?.let { c -> dunyada(c) { tamCiz(it, yeni, cizgiBoya, dolguBoya, silXfer) } }
                degisti?.invoke()
            }
            Cizim.onizleme(0, 0f, null, 0)
            sekilAdet = 0
        }
        invalidate()
    }

    /** Yarim kalan cizimi birakir (iki parmaga gecildiginde). */
    private fun yarimBirak() {
        val z = aktif
        if (z != null) {
            // kisa ve yeni basladiysa iptal et, uzunsa bitmis say
            if (z.noktaSayisi < 25 && SystemClock.uptimeMillis() - baslamaZamani < 400) {
                Cizim.iptal(z)
                aktif = null
                hepsiniCiz()
            } else {
                birak()
            }
        }
        if (sekilVar) {
            sekilVar = false
            sekilAdet = 0
            Cizim.onizleme(0, 0f, null, 0)
        }
    }

    private fun jestBaslat(e: MotionEvent) {
        val s = Cizim.sayfa
        j0Fx = (e.getX(0) + e.getX(1)) / 2f
        j0Fy = (e.getY(0) + e.getY(1)) / 2f
        j0Span = maxOf(1f, hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)))
        j0Z = s.z
        j0Tx = s.tx
        j0Ty = s.ty
    }

    private fun jestHareket(e: MotionEvent) {
        if (e.pointerCount < 2) return
        val fx = (e.getX(0) + e.getX(1)) / 2f
        val fy = (e.getY(0) + e.getY(1)) / 2f
        val span = maxOf(1f, hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)))
        val z = (j0Z * span / j0Span).coerceIn(0.25f, 6f)
        val wx = (j0Fx - j0Tx) / j0Z
        val wy = (j0Fy - j0Ty) / j0Z
        gorunumUygula(z, fx - wx * z, fy - wy * z)
    }

    private fun gorunumUygula(z: Float, tx: Float, ty: Float, zorla: Boolean = false) {
        val simdi = SystemClock.uptimeMillis()
        val yayinla = zorla || simdi - sonGorunum > 40
        if (yayinla) sonGorunum = simdi
        Cizim.gorunum(z, tx, ty, yayinla)
        hepsiniCiz()
        gorunumDegisti?.invoke()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                jest = false
                jestBitti = false
                kaydir = false
                val parmak = e.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER
                if (parmak && !parmakAcik) {
                    // sadece-kalem modunda tek parmak tahtayi kaydirir
                    kaydir = true
                    val s = Cizim.sayfa
                    j0Fx = e.x
                    j0Fy = e.y
                    j0Tx = s.tx
                    j0Ty = s.ty
                    return true
                }
                bas(e.x, e.y)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // kalemle cizerken avuc ici degerse yok say
                if (!parmakAcik && e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS) return true
                if (e.pointerCount == 2) {
                    yarimBirak()
                    kaydir = false
                    jest = true
                    jestBaslat(e)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                when {
                    jest -> jestHareket(e)
                    jestBitti -> {}
                    kaydir -> {
                        val s = Cizim.sayfa
                        gorunumUygula(s.z, j0Tx + (e.x - j0Fx), j0Ty + (e.y - j0Fy))
                    }
                    else -> hareket(e)
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (jest && e.pointerCount - 1 < 2) {
                    jest = false
                    jestBitti = true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (jest || jestBitti || kaydir) {
                    jest = false
                    jestBitti = false
                    kaydir = false
                    val s = Cizim.sayfa
                    gorunumUygula(s.z, s.tx, s.ty, true)
                    Cizim.degisti?.invoke()
                } else {
                    birak()
                }
            }
        }
        return true
    }
}
