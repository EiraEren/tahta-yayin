package com.eira.tahtayayin

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue

/** Tek bir kalem darbesi. Noktalar tablet tuvalinin piksel koordinatlarinda. */
class Cizgi(val id: Int, val renk: Int, val kal: Float, val tip: String) {
    var n = FloatArray(64)
    var boy = 0
    val noktaSayisi: Int get() = boy / 2

    fun ekle(x: Float, y: Float) {
        if (boy + 2 > n.size) n = n.copyOf(n.size * 2)
        n[boy++] = x
        n[boy++] = y
    }
}

class CizimSayfasi {
    val cizgiler = ArrayList<Cizgi>()
    val ileri = ArrayList<Cizgi>()
    var temizlenen: List<Cizgi>? = null
}

/**
 * Tahta modunun ortak modeli. Tablet cizdikce degisiklikler
 * tahtadaki tarayicilara canli olay olarak gonderilir.
 */
object Cizim {
    val kilit = Any()
    val sayfalar = arrayListOf(CizimSayfasi())
    @Volatile var aktif = 0
    @Volatile var arka = "beyaz"
    @Volatile var w = 1600f
    @Volatile var h = 1000f
    const val IZGARA = 40f

    private var sonId = 0
    private val aboneler = CopyOnWriteArrayList<LinkedBlockingQueue<String>>()

    val sayfa: CizimSayfasi get() = sayfalar[aktif]

    private fun hex(r: Int) = String.format("#%06X", r and 0xFFFFFF)
    private fun f(v: Float): String {
        val t = Math.round(v * 10f) / 10f
        return if (t == t.toInt().toFloat()) t.toInt().toString() else t.toString()
    }

    private fun cizgiJson(c: Cizgi, sb: StringBuilder) {
        sb.append("{\"i\":").append(c.id)
            .append(",\"r\":\"").append(hex(c.renk))
            .append("\",\"k\":").append(f(c.kal))
            .append(",\"p\":\"").append(c.tip).append("\",\"n\":[")
        for (j in 0 until c.boy) {
            if (j > 0) sb.append(',')
            sb.append(f(c.n[j]))
        }
        sb.append("]}")
    }

    fun durumJson(): String = synchronized(kilit) {
        val sb = StringBuilder(4096)
        sb.append("{\"t\":\"durum\",\"w\":").append(f(w)).append(",\"h\":").append(f(h))
            .append(",\"arka\":\"").append(arka)
            .append("\",\"sayfa\":").append(aktif + 1)
            .append(",\"toplam\":").append(sayfalar.size)
            .append(",\"c\":[")
        sayfa.cizgiler.forEachIndexed { i, c ->
            if (i > 0) sb.append(',')
            cizgiJson(c, sb)
        }
        sb.append("]}")
        sb.toString()
    }

    private fun gonder(j: String) {
        for (q in aboneler) {
            if (q.size > 3000) {
                q.clear()
                q.offer(durumJson())
            } else {
                q.offer(j)
            }
        }
    }

    private fun durumGonder() = gonder(durumJson())

    fun abone(): LinkedBlockingQueue<String> {
        val q = LinkedBlockingQueue<String>()
        synchronized(kilit) {
            q.offer(durumJson())
            aboneler.add(q)
        }
        return q
    }

    fun ayril(q: LinkedBlockingQueue<String>) {
        aboneler.remove(q)
    }

    fun basla(tip: String, renk: Int, kal: Float, x: Float, y: Float): Cizgi = synchronized(kilit) {
        val c = Cizgi(++sonId, renk, kal, tip)
        c.ekle(x, y)
        val s = sayfa
        s.cizgiler.add(c)
        s.ileri.clear()
        s.temizlenen = null
        gonder(
            "{\"t\":\"b\",\"i\":${c.id},\"r\":\"${hex(renk)}\",\"k\":${f(kal)},\"p\":\"$tip\"," +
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

    fun bitir(c: Cizgi) = gonder("{\"t\":\"s\",\"i\":${c.id}}")

    fun lazer(x: Float, y: Float) = gonder("{\"t\":\"l\",\"x\":${f(x)},\"y\":${f(y)}}")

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
        true
    }

    fun ileri(): Boolean = synchronized(kilit) {
        val s = sayfa
        if (s.ileri.isEmpty()) return@synchronized false
        s.cizgiler.add(s.ileri.removeAt(s.ileri.size - 1))
        durumGonder()
        true
    }

    fun temizle() = synchronized(kilit) {
        val s = sayfa
        if (s.cizgiler.isNotEmpty()) {
            s.temizlenen = ArrayList(s.cizgiler)
            s.cizgiler.clear()
            s.ileri.clear()
            durumGonder()
        }
    }

    fun arkaDegistir(a: String) = synchronized(kilit) {
        arka = a
        durumGonder()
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
    }

    fun sayfaGit(i: Int): Boolean = synchronized(kilit) {
        if (i < 0 || i >= sayfalar.size || i == aktif) return@synchronized false
        aktif = i
        durumGonder()
        true
    }
}
