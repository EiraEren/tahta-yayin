package com.eira.tahtayayin

import android.content.Context
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.atomic.AtomicInteger

/** Uygulamanin ortak durumu: servis, sunucu ve ekran buradan haberlesir. */
object Durum {
    @Volatile var yayinda = false
    @Volatile var port = 8080
    @Volatile var kalite = 70
    @Volatile var maxKenar = 1280
    @Volatile var fps = 30
    @Volatile var mod = "ekran"
    @Volatile var kareBoyut = ""
    @Volatile var hata: String? = null
    @Volatile var servis: YayinServisi? = null
    val izleyici = AtomicInteger(0)
    /** Perde: "yok" | "dondur" | "karart" */
    @Volatile var perde = "yok"
    @Volatile var donukKare: ByteArray? = null
    @Volatile var sayacBitis = 0L
    @Volatile var sayacToplamSn = 0
    /** Yayin baslarken secilen mod (kamera kapaninca buna donulur). */
    @Volatile var anaMod = "ekran"
    @Volatile var kameraAcik = false

    fun sayacKalanMs(): Long =
        if (sayacToplamSn == 0) 0L else maxOf(0L, sayacBitis - android.os.SystemClock.elapsedRealtime())

    fun perdeAyarla(v: String) {
        if (v == "dondur") donukKare = sonKare()
        perde = v
        Cizim.perdeGonder()
        if (v == "yok") Cizim.durumGonder()
        servis?.bildirimGuncelle()
    }

    fun perdeDegistir(v: String) = perdeAyarla(if (perde == v) "yok" else v)

    fun sayacBaslat(sn: Int) {
        sayacToplamSn = sn
        sayacBitis = android.os.SystemClock.elapsedRealtime() + sn * 1000L
        Cizim.sayacGonder()
    }

    fun sayacIptal() {
        sayacToplamSn = 0
        sayacBitis = 0
        Cizim.sayacGonder()
    }

    fun modDegistir(m: String) {
        mod = m
        Cizim.modGonder()
    }

    /** Uygulamanin ekranlarindan biri acik mi (sayac). */
    val onPlanda = AtomicInteger(0)

    @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
    private val kilit = java.lang.Object()
    private var kare: ByteArray? = null
    private var surum = 0L

    fun kareKoy(veri: ByteArray) {
        synchronized(kilit) {
            kare = veri
            surum++
            kilit.notifyAll()
        }
    }

    /** sonSurum'den yeni bir kare gelene kadar bekler. Zaman asiminda null doner. */
    fun kareBekle(sonSurum: Long, zamanAsimiMs: Long): Pair<Long, ByteArray>? {
        synchronized(kilit) {
            val bitis = System.currentTimeMillis() + zamanAsimiMs
            while (kare == null || surum == sonSurum) {
                val kalan = bitis - System.currentTimeMillis()
                if (kalan <= 0) return null
                kilit.wait(kalan)
            }
            return Pair(surum, kare!!)
        }
    }

    fun sonKare(): ByteArray? = synchronized(kilit) { kare }

    fun temizle() {
        synchronized(kilit) {
            kare = null
            surum++
            kilit.notifyAll()
        }
    }
}

object Ayarlar {
    private val kaliteler = listOf(
        Triple("Düşük", 960, 55),
        Triple("Orta", 1280, 70),
        Triple("Yüksek", 1920, 85)
    )
    private val fpsler = listOf(15, 30, 45, 60)
    private val agModlari = listOf("oto", "her", "kapali")
    private val agAdlari = mapOf("oto" to "Otomatik", "her" to "Her zaman", "kapali" to "Kapalı")
    var agModu = "oto"
        private set

    private val otoSureler = listOf(60, 300, 0)
    var otoKapanmaSn = 60
        private set

    fun otoAdi(): String = when (otoKapanmaSn) {
        0 -> "Kapalı"
        60 -> "1 dk"
        else -> "${otoKapanmaSn / 60} dk"
    }

    fun otoDegistir(c: Context) {
        otoKapanmaSn = otoSureler[(otoSureler.indexOf(otoKapanmaSn) + 1) % otoSureler.size]
        kaydet(c)
    }

    fun agAdi(): String = agAdlari[agModu] ?: agModu

    fun agDegistir(c: Context) {
        agModu = agModlari[(agModlari.indexOf(agModu) + 1) % agModlari.size]
        kaydet(c)
    }
    private var kaliteNo = 1

    fun yukle(c: Context) {
        val p = c.getSharedPreferences("ayar", Context.MODE_PRIVATE)
        kaliteNo = p.getInt("kalite", 1).coerceIn(0, kaliteler.size - 1)
        uygula()
        Durum.fps = p.getInt("fps", 30).let { if (it in fpsler) it else 30 }
        agModu = p.getString("ag", "oto")?.takeIf { it in agModlari } ?: "oto"
        otoKapanmaSn = p.getInt("oto", 60).let { if (it in otoSureler) it else 60 }
    }

    private fun uygula() {
        val k = kaliteler[kaliteNo]
        Durum.maxKenar = k.second
        Durum.kalite = k.third
    }

    fun kaliteAdi(): String = kaliteler[kaliteNo].first

    fun kaliteDegistir(c: Context) {
        kaliteNo = (kaliteNo + 1) % kaliteler.size
        uygula()
        kaydet(c)
    }

    fun fpsDegistir(c: Context) {
        Durum.fps = fpsler[(fpsler.indexOf(Durum.fps) + 1) % fpsler.size]
        kaydet(c)
    }

    private fun kaydet(c: Context) {
        c.getSharedPreferences("ayar", Context.MODE_PRIVATE).edit()
            .putInt("kalite", kaliteNo)
            .putInt("fps", Durum.fps)
            .putString("ag", agModu)
            .putInt("oto", otoKapanmaSn)
            .apply()
    }
}

object Ag {
    data class Adres(val arayuz: String, val ip: String, val tur: String)

    private fun oncelik(ad: String): Int = when {
        ad.startsWith("p2p") -> if (WifiAg.acik) -1 else 3
        ad.startsWith("ap") || ad.startsWith("swlan") || ad.contains("softap") -> 0
        ad.startsWith("wlan") -> 1
        ad.startsWith("eth") -> 2
        else -> 5
    }

    private fun tur(ad: String): String = when {
        ad.startsWith("p2p") -> "Tahta Wi-Fi"
        ad.startsWith("ap") || ad.startsWith("swlan") || ad.contains("softap") -> "Hotspot"
        ad.startsWith("wlan") -> "Wi-Fi"
        ad.startsWith("eth") -> "Kablo"
        else -> ad
    }

    private val atla = listOf("rmnet", "ccmni", "dummy", "tun", "lo", "rev_rmnet", "v4-")

    fun adresler(): List<Adres> {
        val sonuc = ArrayList<Adres>()
        try {
            val arayuzler = NetworkInterface.getNetworkInterfaces() ?: return sonuc
            for (ni in arayuzler.toList()) {
                if (!ni.isUp || ni.isLoopback) continue
                val ad = ni.name ?: continue
                if (atla.any { ad.startsWith(it) }) continue
                for (a in ni.inetAddresses.toList()) {
                    if (a is Inet4Address && !a.isLoopbackAddress) {
                        sonuc.add(Adres(ad, a.hostAddress ?: continue, tur(ad)))
                    }
                }
            }
        } catch (_: Exception) {
        }
        return sonuc.sortedBy { oncelik(it.arayuz) }
    }

    fun url(ip: String): String = if (Durum.port == 80) "http://$ip" else "http://$ip:${Durum.port}"
}
