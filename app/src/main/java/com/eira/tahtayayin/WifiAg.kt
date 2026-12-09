package com.eira.tahtayayin

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.provider.Settings
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * SIM'siz tabletler icin: Wi-Fi Direct ile uygulamanin kendi Wi-Fi agini kurar.
 * Tahta, bilgisayar ve telefonlar bu aga normal bir Wi-Fi gibi baglanir.
 * Tabletin adresi bu agda her zaman 192.168.49.1 olur.
 */
object WifiAg {
    const val AD = "DIRECT-TY-TahtaYayin"
    const val SIFRE = "tahtayayin"

    @Volatile var acik = false
    @Volatile var sonHata: String? = null
    @Volatile var gercekAd: String = AD
    @Volatile var gercekSifre: String = SIFRE

    private var yonetici: WifiP2pManager? = null
    private var kanal: WifiP2pManager.Channel? = null
    private val ana = Handler(Looper.getMainLooper())

    private fun hazirla(ctx: Context): Boolean {
        if (yonetici != null && kanal != null) return true
        val m = ctx.applicationContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager ?: return false
        val k = m.initialize(ctx.applicationContext, Looper.getMainLooper()) {
            acik = false
            kanal = null
        } ?: return false
        yonetici = m
        kanal = k
        return true
    }

    private fun nedenMetni(kod: Int): String = when (kod) {
        WifiP2pManager.P2P_UNSUPPORTED -> "Bu tablet Wi-Fi Direct desteklemiyor"
        WifiP2pManager.BUSY -> "Tablet Wi-Fi'ı meşgul, kendi ağ kurulamadı"
        else -> "Kendi Wi-Fi ağı kurulamadı (Wi-Fi ve Konum açık mı?)"
    }

    /** Android 12 ve oncesinde Wi-Fi Direct icin Konum anahtari acik olmali. */
    fun konumGerekli(): Boolean = Build.VERSION.SDK_INT < 33

    fun konumAcik(ctx: Context): Boolean {
        if (!konumGerekli()) return true
        return try {
            if (Build.VERSION.SDK_INT >= 28) {
                val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                lm.isLocationEnabled
            } else {
                @Suppress("DEPRECATION")
                Settings.Secure.getInt(ctx.contentResolver, Settings.Secure.LOCATION_MODE) != Settings.Secure.LOCATION_MODE_OFF
            }
        } catch (_: Exception) {
            true
        }
    }

    /** Wi-Fi anahtari acik mi? (Bir aga bagli olmak GEREKMEZ.) */
    fun radyoAcik(ctx: Context): Boolean {
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return true
        return wm.isWifiEnabled
    }

    /** Android 9 ve oncesinde Wi-Fi anahtarini uygulama kendisi acabilir. */
    @Suppress("DEPRECATION")
    fun radyoyuAcmayiDene(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 29) return false
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return false
        return try { wm.setWifiEnabled(true) } catch (_: Exception) { false }
    }

    /** Agi kurar; mesgulse birkac kez tekrar dener. */
    fun ac(ctx: Context, sonuc: (Boolean, String?) -> Unit) = acDene(ctx, 3, sonuc)

    @SuppressLint("MissingPermission")
    private fun acDene(ctx: Context, kalanDeneme: Int, sonuc: (Boolean, String?) -> Unit) {
        if (!hazirla(ctx)) {
            sonuc(false, "Bu tablet Wi-Fi Direct desteklemiyor")
            return
        }
        val m = yonetici!!
        val k = kanal!!
        val dinleyici = object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                acik = true
                sonHata = null
                bilgiAl(3)
                sonuc(true, null)
            }

            override fun onFailure(reason: Int) {
                acik = false
                if (reason != WifiP2pManager.P2P_UNSUPPORTED && kalanDeneme > 1) {
                    // Wi-Fi yeni acildiysa bir sure mesgul olur: biraz bekleyip tekrar dene
                    ana.postDelayed({ acDene(ctx, kalanDeneme - 1, sonuc) }, 1500)
                } else {
                    sonHata = nedenMetni(reason)
                    sonuc(false, sonHata)
                }
            }
        }
        val olustur = {
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    val ayar = WifiP2pConfig.Builder()
                        .setNetworkName(AD)
                        .setPassphrase(SIFRE)
                        .setGroupOperatingBand(WifiP2pConfig.GROUP_OWNER_BAND_2GHZ)
                        .build()
                    m.createGroup(k, ayar, dinleyici)
                } else {
                    m.createGroup(k, dinleyici)
                }
            } catch (e: Exception) {
                sonHata = "Wi-Fi ağı kurulamadı: ${e.message}"
                sonuc(false, sonHata)
            }
        }
        // onceden kalmis bir grup varsa once kaldir
        try {
            m.removeGroup(k, object : WifiP2pManager.ActionListener {
                override fun onSuccess() { ana.postDelayed({ olustur() }, 300) }
                override fun onFailure(reason: Int) { olustur() }
            })
        } catch (_: Exception) {
            olustur()
        }
    }

    /** Eski Android'lerde ad/sifre rastgele olur; gercek degerleri ogren. */
    @SuppressLint("MissingPermission")
    private fun bilgiAl(deneme: Int) {
        val m = yonetici ?: return
        val k = kanal ?: return
        ana.postDelayed({
            try {
                m.requestGroupInfo(k) { g ->
                    if (g != null) {
                        g.networkName?.let { gercekAd = it }
                        g.passphrase?.let { gercekSifre = it }
                    } else if (deneme > 0) {
                        bilgiAl(deneme - 1)
                    }
                }
            } catch (_: Exception) {
            }
        }, 800)
    }

    fun kapat() {
        val m = yonetici ?: return
        val k = kanal ?: return
        try {
            m.removeGroup(k, null)
        } catch (_: Exception) {
        }
        acik = false
    }

    /** Telefon kamerasiyla okutulunca aga otomatik baglatan QR metni. */
    fun qrMetni(): String {
        fun kac(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:").replace("\"", "\\\"")
        return "WIFI:T:WPA;S:${kac(gercekAd)};P:${kac(gercekSifre)};;"
    }
}
