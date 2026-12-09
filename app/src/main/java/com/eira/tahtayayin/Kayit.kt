package com.eira.tahtayayin

import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/** Dersi (tum sayfalar, cizgiler, resimler) tablete otomatik kaydeder ve geri yukler. */
object Kayit {
    private var ctx: Context? = null
    private val ana = Handler(Looper.getMainLooper())
    private val isci = Executors.newSingleThreadExecutor()
    private val gorev = Runnable { kaydet() }

    fun baslat(c: Context) {
        if (ctx != null) return
        ctx = c.applicationContext
        try {
            yukle()
        } catch (_: Throwable) {
        }
        Cizim.degisti = {
            ana.removeCallbacks(gorev)
            ana.postDelayed(gorev, 1500)
        }
    }

    fun simdiKaydet() {
        ana.removeCallbacks(gorev)
        kaydet()
    }

    private fun klasor(): File? = ctx?.let { File(it.filesDir, "ders").apply { mkdirs() } }

    private fun kaydet() {
        val k = klasor() ?: return
        val resimler = ArrayList<Resim>()
        val json = synchronized(Cizim.kilit) {
            val sb = StringBuilder(64 * 1024)
            sb.append("{\"v\":1,\"arka\":\"").append(Cizim.arka)
                .append("\",\"aktif\":").append(Cizim.aktif)
                .append(",\"sonId\":").append(Cizim.sonId)
                .append(",\"sonResimId\":").append(Cizim.sonResimId)
                .append(",\"sayfalar\":[")
            Cizim.sayfalar.forEachIndexed { i, s ->
                if (i > 0) sb.append(',')
                sb.append("{\"z\":").append(Cizim.f(s.z)).append(",\"tx\":").append(Cizim.f(s.tx))
                    .append(",\"ty\":").append(Cizim.f(s.ty)).append(",\"res\":")
                Cizim.resimJson(s.resim, sb)
                s.resim?.let { resimler.add(it) }
                sb.append(",\"c\":[")
                s.cizgiler.forEachIndexed { j, c ->
                    if (j > 0) sb.append(',')
                    Cizim.cizgiJson(c, sb)
                }
                sb.append("]}")
            }
            sb.append("]}")
            sb.toString()
        }
        isci.execute {
            try {
                val kullanilan = HashSet<String>()
                for (r in resimler) {
                    val ad = "res_${r.id}.jpg"
                    kullanilan.add(ad)
                    val f = File(k, ad)
                    if (!f.exists()) f.writeBytes(r.jpeg)
                }
                val gecici = File(k, "ders.json.tmp")
                gecici.writeText(json)
                gecici.renameTo(File(k, "ders.json"))
                k.listFiles()?.forEach { f ->
                    if (f.name.startsWith("res_") && f.name !in kullanilan) f.delete()
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun yukle() {
        val k = klasor() ?: return
        val f = File(k, "ders.json")
        if (!f.exists()) return
        val j = JSONObject(f.readText())
        val sayfalar = j.getJSONArray("sayfalar")
        synchronized(Cizim.kilit) {
            Cizim.sayfalar.clear()
            for (i in 0 until sayfalar.length()) {
                val so = sayfalar.getJSONObject(i)
                val s = CizimSayfasi()
                s.z = so.optDouble("z", 1.0).toFloat()
                s.tx = so.optDouble("tx", 0.0).toFloat()
                s.ty = so.optDouble("ty", 0.0).toFloat()
                val ro = so.optJSONObject("res")
                if (ro != null) {
                    val rf = File(k, "res_${ro.getInt("i")}.jpg")
                    if (rf.exists()) {
                        s.resim = Resim(
                            ro.getInt("i"), rf.readBytes(),
                            ro.getDouble("x").toFloat(), ro.getDouble("y").toFloat(),
                            ro.getDouble("w").toFloat(), ro.getDouble("h").toFloat()
                        )
                    }
                }
                val ca = so.getJSONArray("c")
                for (q in 0 until ca.length()) {
                    val co = ca.getJSONObject(q)
                    val c = Cizgi(
                        co.getInt("i"),
                        Color.parseColor(co.getString("r")) or 0xFF000000.toInt(),
                        co.getDouble("k").toFloat(),
                        co.getString("p"),
                        co.optInt("d", 0) == 1
                    )
                    val n = co.getJSONArray("n")
                    var t = 0
                    while (t + 1 < n.length()) {
                        c.ekle(n.getDouble(t).toFloat(), n.getDouble(t + 1).toFloat())
                        t += 2
                    }
                    if (c.boy >= 2) s.cizgiler.add(c)
                }
                Cizim.sayfalar.add(s)
            }
            if (Cizim.sayfalar.isEmpty()) Cizim.sayfalar.add(CizimSayfasi())
            Cizim.aktif = j.optInt("aktif", 0).coerceIn(0, Cizim.sayfalar.size - 1)
            Cizim.arka = j.optString("arka", "beyaz")
            Cizim.sonId = j.optInt("sonId", 0)
            Cizim.sonResimId = j.optInt("sonResimId", 0)
        }
    }
}
