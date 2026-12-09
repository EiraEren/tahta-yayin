package com.eira.tahtayayin

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue

/** Tek bir kalem darbesi. Noktalar "dunya" koordinatinda (zoom 1'de tablet pikseli). */
class Cizgi(val id: Int, val renk: Int, val kal: Float, val tip: String, val duz: Boolean = false) {
    var n = FloatArray(64)
    var boy = 0
    val noktaSayisi: Int get() = boy / 2

    fun ekle(x: Float, y: Float) {
        if (boy + 2 > n.size) n = n.copyOf(n.size * 2)
        n[boy++] = x
        n[boy++] = y
    }

    fun sinir(): RectF? {
        if (boy < 2) return null
        var x0 = n[0]; var y0 = n[1]; var x1 = n[0]; var y1 = n[1]
        var i = 2
        while (i < boy) {
            val x = n[i]; val y = n[i + 1]
            if (x < x0) x0 = x; if (x > x1) x1 = x
            if (y < y0) y0 = y; if (y > y1) y1 = y
            i += 2
        }
        val p = kal / 2f
        return RectF(x0 - p, y0 - p, x1 + p, y1 + p)
    }
}

/** Sayfanin arka plan resmi (fotograf, PDF sayfasi). */
class Resim(val id: Int, val jpeg: ByteArray, val x: Float, val y: Float, val w: Float, val h: Float) {
    @Volatile private var bmp: Bitmap? = null

    fun bitmap(): Bitmap? {
        if (bmp == null) {
            bmp = try {
                BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
            } catch (_: Throwable) {
                null
            }
        }
        return bmp
    }

    fun dikdortgen() = RectF(x, y, x + w, y + h)
}

class CizimSayfasi {
    val cizgiler = ArrayList<Cizgi>()
    val ileri = ArrayList<Cizgi>()
    var temizlenen: List<Cizgi>? = null
    var resim: Resim? = null
    var z = 1f
    var tx = 0f
    var ty = 0f

    fun bosMu() = cizgiler.isEmpty() && resim == null
}

/**
 * Tahta modunun ortak modeli. Tablet cizdikce degisiklikler
 * tahtadaki (ve ogrencilerdeki) tarayicilara canli olay olarak gonderilir.
 */
object Cizim {
    val kilit = Any()
    val sayfalar = arrayListOf(CizimSayfasi())
    @Volatile var aktif = 0
    @Volatile var arka = "beyaz"
    @Volatile var w = 1600f
    @Volatile var h = 1000f
    const val IZGARA = 40f

    /** Model her degistiginde cagrilir (otomatik kayit icin). */
    @Volatile var degisti: (() -> Unit)? = null

    var sonId = 0
    var sonResimId = 0
    private val aboneler = CopyOnWriteArrayList<LinkedBlockingQueue<String>>()

    val sayfa: CizimSayfasi get() = sayfalar[aktif]

    private fun haberVer() = degisti?.invoke()

    fun hex(r: Int) = String.format("#%06X", r and 0xFFFFFF)
    fun f(v: Float): String {
        val t = Math.round(v * 100f) / 100f
        return if (t == t.toInt().toFloat()) t.toInt().toString() else t.toString()
    }

    fun cizgiJson(c: Cizgi, sb: StringBuilder) {
        sb.append("{\"i\":").append(c.id)
            .append(",\"r\":\"").append(hex(c.renk))
            .append("\",\"k\":").append(f(c.kal))
            .append(",\"p\":\"").append(c.tip).append('"')
        if (c.duz) sb.append(",\"d\":1")
        sb.append(",\"n\":[")
        for (j in 0 until c.boy) {
            if (j > 0) sb.append(',')
            sb.append(f(c.n[j]))
        }
        sb.append("]}")
    }

    fun resimJson(r: Resim?, sb: StringBuilder) {
        if (r == null) {
            sb.append("null")
            return
        }
        sb.append("{\"i\":").append(r.id).append(",\"x\":").append(f(r.x)).append(",\"y\":").append(f(r.y))
            .append(",\"w\":").append(f(r.w)).append(",\"h\":").append(f(r.h)).append('}')
    }

    fun durumJson(): String = synchronized(kilit) {
        val s = sayfa
        val sb = StringBuilder(4096)
        sb.append("{\"t\":\"durum\",\"w\":").append(f(w)).append(",\"h\":").append(f(h))
            .append(",\"arka\":\"").append(arka)
            .append("\",\"sayfa\":").append(aktif + 1)
            .append(",\"toplam\":").append(sayfalar.size)
            .append(",\"g\":{\"z\":").append(f(s.z)).append(",\"tx\":").append(f(s.tx)).append(",\"ty\":").append(f(s.ty)).append('}')
            .append(",\"res\":")
        resimJson(s.resim, sb)
        sb.append(",\"c\":[")
        s.cizgiler.forEachIndexed { i, c ->
            if (i > 0) sb.append(',')
            cizgiJson(c, sb)
        }
        sb.append("]}")
        sb.toString()
    }

    fun gonder(j: String) {
        for (q in aboneler) {
            if (q.size > 3000) {
                q.clear()
                q.offer(durumJson())
            } else {
                q.offer(j)
            }
        }
    }

    fun durumGonder() = gonder(durumJson())

    fun modJson() = "{\"t\":\"mod\",\"v\":\"${Durum.mod}\"}"
    fun perdeJson() = "{\"t\":\"perde\",\"v\":\"${Durum.perde}\"}"
    fun sayacJson() = "{\"t\":\"sayac\",\"kalan\":${Durum.sayacKalanMs() / 1000.0},\"top\":${Durum.sayacToplamSn}}"

    fun modGonder() = gonder(modJson())
    fun perdeGonder() = gonder(perdeJson())
    fun sayacGonder() = gonder(sayacJson())

    fun abone(): LinkedBlockingQueue<String> {
        val q = LinkedBlockingQueue<String>()
        synchronized(kilit) {
            q.offer(modJson())
            q.offer(durumJson())
            q.offer(perdeJson())
            q.offer(sayacJson())
            aboneler.add(q)
        }
        return q
    }

    fun ayril(q: LinkedBlockingQueue<String>) {
        aboneler.remove(q)
    }

    fun basla(tip: String, renk: Int, kal: Float, x: Float, y: Float, duz: Boolean = false): Cizgi = synchronized(kilit) {
        val c = Cizgi(++sonId, renk, kal, tip, duz)
        c.ekle(x, y)
        val s = sayfa
        s.cizgiler.add(c)
        s.ileri.clear()
        s.temizlenen = null
        gonder(
            "{\"t\":\"b\",\"i\":${c.id},\"r\":\"${hex(renk)}\",\"k\":${f(kal)},\"p\":\"$tip\"," +
                (if (duz) "\"d\":1," else "") +
                "\"x\":${f(x)},\"y\":${f(y)}}"
        )
        c
    }

    /** xs icindeki adet kadar (x,y) cifti ekler. */
    fun ekle(c: Cizgi, xs: FloatArray, adet: Int) {
        if (adet <= 0) return
        synchronized(kilit) {
            val sb = StringBuilder(32 + adet * 14)
            sb.append("{\"t\":\"e\",\"i\":").append(c.id).append(",\"n\":[")
            for (j in 0 until adet) {
                val x = xs[2 * j]
                val y = xs[2 * j + 1]
                c.ekle(x, y)
                if (j > 0) sb.append(',')
                sb.append(f(x)).append(',').append(f(y))
            }
            sb.append("]}")
            gonder(sb.toString())
        }
    }

    fun bitir(c: Cizgi) {
        gonder("{\"t\":\"s\",\"i\":${c.id}}")
        haberVer()
    }

    /** Yarim kalan cizgiyi siler (iki parmakla yakinlastirmaya gecilince). */
    fun iptal(c: Cizgi) {
        synchronized(kilit) {
            sayfa.cizgiler.remove(c)
            gonder("{\"t\":\"x\",\"i\":${c.id}}")
        }
    }

    /** Sekil cizerken tahtada gorunen onizleme. pts null ise onizlemeyi temizler. */
    fun onizleme(renk: Int, kal: Float, pts: FloatArray?, adet: Int) {
        if (pts == null || adet <= 0) {
            gonder("{\"t\":\"o\"}")
            return
        }
        val sb = StringBuilder(64 + adet * 14)
        sb.append("{\"t\":\"o\",\"r\":\"").append(hex(renk)).append("\",\"k\":").append(f(kal))
            .append(",\"p\":\"kalem\",\"d\":1,\"n\":[")
        for (j in 0 until adet * 2) {
            if (j > 0) sb.append(',')
            sb.append(f(pts[j]))
        }
        sb.append("]}")
        gonder(sb.toString())
    }

    /** Hazir noktalardan duz cizgili bir sekil ekler. */
    fun sekilEkle(renk: Int, kal: Float, pts: FloatArray, adet: Int): Cizgi {
        val c = basla("kalem", renk, kal, pts[0], pts[1], true)
        if (adet > 1) {
            val geri = FloatArray((adet - 1) * 2)
            System.arraycopy(pts, 2, geri, 0, geri.size)
            ekle(c, geri, adet - 1)
        }
        bitir(c)
        return c
    }

    fun lazer(x: Float, y: Float) = gonder("{\"t\":\"l\",\"x\":${f(x)},\"y\":${f(y)}}")

    /** Yakinlastirma/kaydirma. gonder=false ise sadece tablette uygulanir. */
    fun gorunum(z: Float, tx: Float, ty: Float, yayinla: Boolean = true) {
        synchronized(kilit) {
            val s = sayfa
            s.z = z; s.tx = tx; s.ty = ty
        }
        if (yayinla) gonder("{\"t\":\"g\",\"z\":${f(z)},\"tx\":${f(tx)},\"ty\":${f(ty)}}")
    }

    fun geri(): Boolean = synchronized(kilit) {
        val s = sayfa
        when {
            s.cizgiler.isNotEmpty() -> s.ileri.add(s.cizgiler.removeAt(s.cizgiler.size - 1))
            s.temizlenen != null -> {
                s.cizgiler.addAll(s.temizlenen!!)
                s.temizlenen = null
            }
            else -> return@synchronized false
        }
        durumGonder()
        haberVer()
        true
    }

    fun ileri(): Boolean = synchronized(kilit) {
        val s = sayfa
        if (s.ileri.isEmpty()) return@synchronized false
        s.cizgiler.add(s.ileri.removeAt(s.ileri.size - 1))
        durumGonder()
        haberVer()
        true
    }

    fun temizle() = synchronized(kilit) {
        val s = sayfa
        if (s.cizgiler.isNotEmpty()) {
            s.temizlenen = ArrayList(s.cizgiler)
            s.cizgiler.clear()
            s.ileri.clear()
            durumGonder()
            haberVer()
        }
    }

    fun arkaDegistir(a: String) = synchronized(kilit) {
        arka = a
        durumGonder()
        haberVer()
    }

    fun boyut(yeniW: Float, yeniH: Float) = synchronized(kilit) {
        w = yeniW
        h = yeniH
        durumGonder()
    }

    fun yeniSayfa() = synchronized(kilit) {
        sayfalar.add(aktif + 1, CizimSayfasi())
        aktif++
        durumGonder()
        haberVer()
    }

    fun sayfaGit(i: Int): Boolean = synchronized(kilit) {
        if (i < 0 || i >= sayfalar.size || i == aktif) return@synchronized false
        aktif = i
        durumGonder()
        haberVer()
        true
    }

    /** Resmi tuvale sigdirarak sayfanin arka planina koyar. */
    fun resimEkle(jpeg: ByteArray, bw: Int, bh: Int, yeniSayfaAc: Boolean): Resim = synchronized(kilit) {
        if (yeniSayfaAc && !sayfa.bosMu()) {
            sayfalar.add(aktif + 1, CizimSayfasi())
            aktif++
        }
        val olcek = minOf(w / bw, h / bh)
        val rw = bw * olcek
        val rh = bh * olcek
        val r = Resim(++sonResimId, jpeg, (w - rw) / 2f, (h - rh) / 2f, rw, rh)
        val s = sayfa
        s.resim = r
        s.z = 1f; s.tx = 0f; s.ty = 0f
        durumGonder()
        haberVer()
        r
    }

    fun resimKaldir() = synchronized(kilit) {
        sayfa.resim = null
        durumGonder()
        haberVer()
    }

    fun resimBul(id: Int): Resim? = synchronized(kilit) {
        for (s in sayfalar) if (s.resim?.id == id) return@synchronized s.resim
        null
    }

    /** Tum dersi siler, bos tek sayfa birakir. */
    fun yeniDers() = synchronized(kilit) {
        sayfalar.clear()
        sayfalar.add(CizimSayfasi())
        aktif = 0
        durumGonder()
        haberVer()
    }
}
