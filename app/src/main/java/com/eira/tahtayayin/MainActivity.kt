package com.eira.tahtayayin

import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast


class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private val yenileyici = object : Runnable {
        override fun run() {
            yenile()
            ui.postDelayed(this, 1000)
        }
    }

    private lateinit var nokta: View
    private lateinit var durumYazi: TextView
    private lateinit var izleyiciYazi: TextView
    private lateinit var modKutu: LinearLayout
    private lateinit var calisKutu: LinearLayout
    private lateinit var cizimeDon: TextView
    private lateinit var kontrolSatiri: LinearLayout
    private lateinit var dondurHap: TextView
    private lateinit var karartHap: TextView
    private lateinit var sayacHap: TextView
    private lateinit var adresBaslik: TextView
    private lateinit var adresYazi: TextView
    private lateinit var qr: ImageView
    private lateinit var digerYazi: TextView
    private lateinit var kaliteDeger: TextView
    private lateinit var fpsDeger: TextView
    private var sonUrl: String? = null
    private lateinit var agKart: LinearLayout
    private lateinit var agAdYazi: TextView
    private lateinit var agQr: ImageView
    private lateinit var agDeger: TextView
    private lateinit var otoDeger: TextView
    private var sonAgQr: String? = null
    private lateinit var agTekrar: TextView
    private var bekleyenIs: (() -> Unit)? = null
    private val izinSatirlari = ArrayList<Triple<String, TextView, TextView>>() // izin, durum, buton

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun yuvarlak(renk: Int, r: Int) = GradientDrawable().apply {
        setColor(renk)
        cornerRadius = dp(r).toFloat()
    }

    private fun daire(renk: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(renk)
    }

    private fun yazi(t: String, sp: Float, renk: Int = Renk.YAZI, kalin: Boolean = false) =
        TextView(this).apply {
            text = t
            textSize = sp
            setTextColor(renk)
            if (kalin) typeface = Typeface.DEFAULT_BOLD
        }

    private val yog: Float get() = resources.displayMetrics.density

    private fun kart() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = Tema.kart(yog)
        setPadding(dp(18), dp(18), dp(18), dp(18))
    }

    private fun lp(ust: Int = 14) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(ust) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ayarlar.yukle(this)
        Kayit.baslat(this)
        window.statusBarColor = Renk.ARKA
        window.navigationBarColor = Renk.ARKA
        setContentView(arayuz())
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            getSharedPreferences("ayar", MODE_PRIVATE).edit()
                .putBoolean("soruldu_${Manifest.permission.POST_NOTIFICATIONS}", true).apply()
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
    }

    override fun onResume() {
        super.onResume()
        Durum.onPlanda.incrementAndGet()
        val bk = bekleyenKonum
        if (bk != null) {
            bekleyenKonum = null
            if (WifiAg.konumAcik(this)) {
                ui.postDelayed({ bk() }, 600)
            } else {
                Toast.makeText(this, "Konum anahtarı hâlâ kapalı", Toast.LENGTH_SHORT).show()
            }
        }
        val bw = bekleyenWifi
        if (bw != null) {
            bekleyenWifi = null
            if (WifiAg.radyoAcik(this)) {
                ui.postDelayed({ bw() }, 1200)
            } else {
                Toast.makeText(this, "Wi-Fi anahtarı hâlâ kapalı", Toast.LENGTH_SHORT).show()
            }
        }
        ui.post(yenileyici)
    }

    override fun onPause() {
        super.onPause()
        Durum.onPlanda.decrementAndGet()
        ui.removeCallbacks(yenileyici)
    }

    private fun arayuz(): View {
        val kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(32))
        }

        // --- baslik
        val baslik = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        baslik.addView(
            yazi("📡", 26f).apply { gravity = Gravity.CENTER; background = Tema.gecis(yog, 16) },
            LinearLayout.LayoutParams(dp(52), dp(52))
        )
        val baslikMetin = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), 0, 0, 0)
        }
        baslikMetin.addView(yazi("Tahta Yayın", 24f, kalin = true))
        baslikMetin.addView(yazi("İnternetsiz ekran yansıtma", 14f, Renk.SOLUK))
        baslik.addView(baslikMetin, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        kok.addView(baslik)

        // --- durum cubugu
        val durum = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Tema.kart(yog, 18)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        nokta = View(this).apply { background = daire(Renk.SOLUK) }
        durum.addView(nokta, LinearLayout.LayoutParams(dp(12), dp(12)))
        durumYazi = yazi("Yayın kapalı", 16f, kalin = true).apply { setPadding(dp(10), 0, 0, 0) }
        durum.addView(durumYazi, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        izleyiciYazi = yazi("👁 0", 16f).apply {
            background = Tema.ikon(yog, Renk.MAVI, 12)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        durum.addView(izleyiciYazi)
        kok.addView(durum, lp(22))

        // --- yayin kapaliyken: tek buyuk baslat dugmesi
        modKutu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        modKutu.addView(
            yazi("▶", 54f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                background = Tema.gecis(yog, oval = true)
                elevation = dp(10).toFloat()
                setOnClickListener { secimGoster() }
            },
            LinearLayout.LayoutParams(dp(170), dp(170))
        )
        modKutu.addView(yazi("Yayını başlat", 18f, kalin = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        })
        kok.addView(modKutu, lp(28))

        // --- yayin acikken
        calisKutu = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        calisKutu.addView(
            hap("■  Yayını durdur", Renk.KIRMIZI) { durdur() },
            LinearLayout.LayoutParams(0, dp(60), 1f)
        )
        cizimeDon = hap("✏️  Tahtaya geç", Renk.MAVI) { startActivity(Intent(this, CizimActivity::class.java)) }
        calisKutu.addView(cizimeDon, LinearLayout.LayoutParams(0, dp(60), 1f).apply { leftMargin = dp(12) })
        kok.addView(calisKutu, lp(22))

        // --- yayin acikken: dondur / karart / sayac / PDF
        kontrolSatiri = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        dondurHap = hap("⏸️ Dondur", Renk.SARI) { Durum.perdeDegistir("dondur"); yenile() }
        karartHap = hap("⬛ Karart", Renk.SOLUK) { Durum.perdeDegistir("karart"); yenile() }
        sayacHap = hap("⏲️ Sayaç", Renk.SARI) { Ortak.sayacPenceresi(this) }
        val pdfHap = hap("💾 PDF", Renk.YESIL) { Ortak.pdfPaylas(this) }
        listOf(dondurHap, karartHap, sayacHap, pdfHap).forEachIndexed { i, v ->
            v.textSize = 15f
            kontrolSatiri.addView(v, LinearLayout.LayoutParams(0, dp(50), 1f).apply { if (i > 0) leftMargin = dp(10) })
        }
        kok.addView(kontrolSatiri, lp(12))

        // --- adres karti
        val adres = kart().apply { gravity = Gravity.CENTER_HORIZONTAL }
        adresBaslik = yazi("", 14f, Renk.SOLUK).apply { gravity = Gravity.CENTER }
        adres.addView(adresBaslik)
        adresYazi = yazi("", 22f, Color.WHITE).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(0, dp(8), 0, dp(4))
        }
        adres.addView(adresYazi)
        qr = ImageView(this).apply {
            background = yuvarlak(Color.WHITE, 16)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            visibility = View.GONE
        }
        adres.addView(qr, LinearLayout.LayoutParams(dp(220), dp(220)).apply { topMargin = dp(10) })
        digerYazi = yazi("", 13f, Renk.SOLUK).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }
        adres.addView(digerYazi)
        agTekrar = hap("📡  Kendi Wi-Fi'ı kur", Renk.TURKUAZ) { agiYenidenKur() }.apply { visibility = View.GONE }
        adres.addView(agTekrar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)).apply { topMargin = dp(14) })

        // --- uygulamanin kendi Wi-Fi agi (SIM'siz tabletler icin)
        agKart = kart().apply { gravity = Gravity.CENTER_HORIZONTAL; visibility = View.GONE }
        agKart.addView(yazi("① 📶  Tahtayı bu Wi-Fi'ye bağla", 15f, Renk.SOLUK).apply { gravity = Gravity.CENTER })
        agAdYazi = yazi("", 18f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, 0) }
        agKart.addView(agAdYazi)
        agQr = ImageView(this).apply {
            background = yuvarlak(Color.WHITE, 16)
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        agKart.addView(agQr, LinearLayout.LayoutParams(dp(220), dp(220)).apply { topMargin = dp(10) })
        agKart.addView(yazi("Telefonla okutunca Wi-Fi'ye kendiliğinden bağlanır", 12f, Renk.SOLUK).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(8), 0, 0)
        })
        // genis ekranda (tablet) Wi-Fi QR'i ile adres QR'i yan yana
        val genis = resources.configuration.screenWidthDp >= 600
        val qrSatir = LinearLayout(this).apply {
            orientation = if (genis) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        }
        if (genis) {
            qrSatir.addView(agKart, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { rightMargin = dp(7) })
            qrSatir.addView(adres, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { leftMargin = dp(7) })
        } else {
            qrSatir.addView(agKart, lp(0))
            qrSatir.addView(adres, lp(14))
        }
        kok.addView(qrSatir, lp(28))

        // --- kutucuklar
        val satir = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val h = kutucuk("📡", "Kendi Wi-Fi'ı", Ayarlar.agAdi(), Renk.TURKUAZ) {
            Ayarlar.agDegistir(this)
            agDeger.text = Ayarlar.agAdi()
            val aciklama = when (Ayarlar.agModu) {
                "oto" -> "Tablet hiçbir ağda değilse kendi Wi-Fi'ını kurar"
                "her" -> "Her yayında kendi Wi-Fi'ını kurar"
                else -> "Kendi Wi-Fi kapalı: hotspot ya da ortak Wi-Fi kullanılır"
            }
            Toast.makeText(this, aciklama, Toast.LENGTH_SHORT).show()
        }
        agDeger = h.second
        h.first.setOnLongClickListener { hotspotAc(); true }
        satir.addView(h.first, kutuLp(false))
        val k = kutucuk("🎨", "Kalite", Ayarlar.kaliteAdi(), Renk.MOR) {
            Ayarlar.kaliteDegistir(this)
            kaliteDeger.text = Ayarlar.kaliteAdi()
            Durum.servis?.yenidenBoyutla()
        }
        kaliteDeger = k.second
        satir.addView(k.first, kutuLp(true))
        val f = kutucuk("⚡", "Akıcılık", "${Durum.fps} fps", Renk.MAVI) {
            Ayarlar.fpsDegistir(this)
            fpsDeger.text = "${Durum.fps} fps"
        }
        fpsDeger = f.second
        satir.addView(f.first, kutuLp(true))
        val o = kutucuk("⏱️", "Oto kapanma", Ayarlar.otoAdi(), Renk.SARI) {
            Ayarlar.otoDegistir(this)
            otoDeger.text = Ayarlar.otoAdi()
            Toast.makeText(
                this,
                if (Ayarlar.otoKapanmaSn == 0) "Otomatik kapanma kapalı"
                else "Kimse izlemiyor ve uygulama ${Ayarlar.otoAdi()} açılmazsa yayın ve Wi-Fi kapanır",
                Toast.LENGTH_LONG
            ).show()
        }
        otoDeger = o.second
        satir.addView(o.first, kutuLp(true))
        kok.addView(satir, lp(14))

        // --- izinler
        val izinKart = kart()
        izinKart.addView(yazi("🔐  İzinler", 16f, kalin = true))
        for ((izin, ikon, ad, aciklama) in izinListesi()) {
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            r.addView(
                yazi(ikon, 20f).apply { gravity = Gravity.CENTER; background = Tema.ikon(yog, Renk.MAVI, 12) },
                LinearLayout.LayoutParams(dp(42), dp(42))
            )
            val metin = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(8), 0)
            }
            metin.addView(yazi(ad, 15f, kalin = true))
            val durumT = yazi(aciklama, 12f, Renk.SOLUK)
            metin.addView(durumT)
            r.addView(metin, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val btn = yazi("", 14f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener { izinIste(izin) }
            }
            r.addView(btn)
            r.setOnClickListener { izinIste(izin) }
            izinSatirlari.add(Triple(izin, durumT, btn))
            izinKart.addView(r, lp(12))
        }
        izinKart.addView(
            yazi("⚙️  Uygulama ayarlarını aç", 14f, Renk.MAVI, true).apply {
                setPadding(0, dp(6), 0, 0)
                setOnClickListener { ayarlariAc() }
            },
            lp(12)
        )
        kok.addView(izinKart, lp(14))

        // --- adimlar
        val adimlar = kart()
        adimlar.addView(yazi("Nasıl kullanılır?", 16f, kalin = true))
        val liste = listOf(
            "📡" to "Uygulama kendi Wi-Fi'ını kurar (SIM ve internet gerekmez)",
            "🖥️" to "Tahtayı ${WifiAg.AD} ağına bağla, şifre: ${WifiAg.SIFRE}",
            "▶️" to "Burada bir mod seç: Ekranı paylaş ya da Tahta modu",
            "🌐" to "Tahtada Chrome'u aç, yukarıdaki adresi yaz",
            "✌️" to "Tahta modunda iki parmakla yakınlaştır ve kaydır",
            "👥" to "Öğrenciler aynı Wi-Fi'den telefonla izleyebilir, 📥 ile notları indirebilir"
        )
        for ((ikon, metin) in liste) {
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            r.addView(
                yazi(ikon, 20f).apply { gravity = Gravity.CENTER; background = Tema.ikon(yog, Renk.MAVI, 12) },
                LinearLayout.LayoutParams(dp(42), dp(42))
            )
            r.addView(
                yazi(metin, 15f).apply { setPadding(dp(12), 0, 0, 0) },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            adimlar.addView(r, lp(12))
        }
        kok.addView(adimlar, lp(14))

        return ScrollView(this).apply {
            background = Tema.zemin(yog)
            isFillViewport = true
            addView(kok)
        }
    }

    private fun kutuLp(bosluk: Boolean) =
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            if (bosluk) leftMargin = dp(10)
        }

    private fun kutucuk(ikon: String, ad: String, deger: String, renk: Int, tik: () -> Unit): Pair<View, TextView> {
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = Tema.kart(yog, 20)
            setPadding(dp(8), dp(14), dp(8), dp(14))
            isClickable = true
            setOnClickListener { tik() }
        }
        k.addView(
            yazi(ikon, 22f).apply { gravity = Gravity.CENTER; background = Tema.ikon(yog, renk) },
            LinearLayout.LayoutParams(dp(46), dp(46))
        )
        k.addView(yazi(ad, 14f, kalin = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, 0) })
        val d = yazi(deger, 12f, Renk.SOLUK).apply { gravity = Gravity.CENTER }
        k.addView(d)
        return Pair(k, d)
    }

    private fun hotspotAc() {
        val denenecekler = listOf(
            Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings"),
            Intent().setClassName("com.android.settings", "com.android.settings.Settings\$TetherSettingsActivity"),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        )
        for (i in denenecekler) {
            try {
                startActivity(i)
                return
            } catch (_: Exception) {
            }
        }
        Toast.makeText(this, "Hotspot'u ayarlardan açabilirsin", Toast.LENGTH_SHORT).show()
    }

    private fun modKarti(ikon: String, ad: String, aciklama: String, renk: Int, tik: () -> Unit): View {
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = Tema.kart(yog, 22, Renk.PANEL2)
            setPadding(dp(14), dp(22), dp(14), dp(20))
            isClickable = true
            setOnClickListener { tik() }
        }
        k.addView(
            yazi(ikon, 34f).apply { gravity = Gravity.CENTER; background = Tema.ikon(yog, renk, 26) },
            LinearLayout.LayoutParams(dp(84), dp(84))
        )
        k.addView(yazi(ad, 18f, kalin = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(4)) })
        k.addView(yazi(aciklama, 13f, Renk.SOLUK).apply { gravity = Gravity.CENTER })
        return k
    }

    private fun pdfGoster(goster: Boolean) {
        if (kontrolSatiri.childCount > 3) kontrolSatiri.getChildAt(3).visibility = if (goster) View.VISIBLE else View.GONE
    }

    private fun hap(metin: String, renk: Int, tik: () -> Unit) = yazi(metin, 17f, Color.WHITE, true).apply {
        gravity = Gravity.CENTER
        background = when (renk) {
            Renk.MAVI -> Tema.gecis(yog)
            Renk.MOR -> Tema.gecis(yog, renkler = intArrayOf(Renk.MAVI_KOYU, Renk.MOR))
            else -> Tema.ikon(yog, renk, 30)
        }
        setOnClickListener { tik() }
    }

    private fun durdur() {
        stopService(Intent(this, YayinServisi::class.java))
        ui.postDelayed({ yenile() }, 300)
    }

    /** Gerekirse uygulamanin kendi Wi-Fi agini kurar, sonra devam eder. */
    private fun agHazirla(sonra: () -> Unit) {
        val baskaAgVar = Ag.adresler().any { !it.arayuz.startsWith("p2p") }
        val gerek = when (Ayarlar.agModu) {
            "kapali" -> false
            "her" -> true
            else -> !baskaAgVar
        }
        if (!gerek || WifiAg.acik) {
            sonra()
            return
        }
        izinliyse { konumHazir { wifiAnahtariHazir { agiKur(sonra) } } }
    }

    private var bekleyenWifi: (() -> Unit)? = null
    private var bekleyenKonum: (() -> Unit)? = null

    /** Android 12 ve oncesi: Wi-Fi Direct icin Konum anahtari acik olmali (GPS kullanilmaz). */
    private fun konumHazir(sonra: () -> Unit) {
        if (WifiAg.konumAcik(this)) {
            sonra()
            return
        }
        bekleyenKonum = sonra
        Toast.makeText(
            this,
            "📍 Konum anahtarını aç. Android bu sürümde Wi-Fi ağı kurmak için istiyor, GPS kullanılmaz. Sonra geri dön",
            Toast.LENGTH_LONG
        ).show()
        konumAyariAc()
    }

    private fun konumAyariAc() {
        try {
            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        } catch (_: Exception) {
            ayarlariAc()
        }
    }

    private fun agiYenidenKur() {
        WifiAg.sonHata = null
        izinliyse { konumHazir { wifiAnahtariHazir { agiKur {} } } }
    }

    /** Wi-Fi'ye BAGLANMAK gerekmez; sadece anahtarin acik olmasi gerekir. */
    private fun wifiAnahtariHazir(sonra: () -> Unit) {
        if (WifiAg.radyoAcik(this)) {
            sonra()
            return
        }
        if (WifiAg.radyoyuAcmayiDene(this)) {
            Toast.makeText(this, "📶 Wi-Fi anahtarı açılıyor…", Toast.LENGTH_SHORT).show()
            ui.postDelayed({ sonra() }, 2500)
            return
        }
        bekleyenWifi = sonra
        Toast.makeText(
            this,
            "📶 Sadece Wi-Fi anahtarını aç. Hiçbir ağa bağlanma, sonra geri dön",
            Toast.LENGTH_LONG
        ).show()
        try {
            startActivity(Intent(Settings.Panel.ACTION_WIFI))
        } catch (_: Exception) {
            try { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) } catch (_: Exception) {}
        }
    }

    private fun agiKur(sonra: () -> Unit) {
        Toast.makeText(this, "📡 Kendi Wi-Fi ağı kuruluyor…", Toast.LENGTH_SHORT).show()
        WifiAg.ac(this) { tamam, mesaj ->
            if (!tamam) {
                // ag kurulamasa da yayini engelleme (hotspot vb. ile kullanilabilir)
                Toast.makeText(
                    this,
                    "${mesaj ?: "Kendi Wi-Fi ağı kurulamadı"}. Yayın yine de başlıyor; istersen hotspot kullan",
                    Toast.LENGTH_LONG
                ).show()
            }
            sonra()
            ui.postDelayed({ yenile() }, 1500)
        }
    }

    private data class IzinBilgi(val izin: String, val ikon: String, val ad: String, val aciklama: String)

    private fun izinListesi(): List<IzinBilgi> {
        val l = ArrayList<IzinBilgi>()
        if (Build.VERSION.SDK_INT >= 33) {
            l.add(IzinBilgi(Manifest.permission.NEARBY_WIFI_DEVICES, "📡", "Yakındaki cihazlar", "Kendi Wi-Fi ağını kurmak için"))
            l.add(IzinBilgi(Manifest.permission.POST_NOTIFICATIONS, "🔔", "Bildirimler", "Yayın açıkken bildirimden durdurmak için"))
        } else {
            l.add(IzinBilgi(Manifest.permission.ACCESS_FINE_LOCATION, "📍", "Konum izni (Wi-Fi için)", "Eski Android'de kendi Wi-Fi ağını kurmak için"))
            l.add(IzinBilgi(KONUM_ANAHTARI, "🛰️", "Konum anahtarı", "Açık olmalı (Android kuralı, GPS kullanılmaz)"))
        }
        return l
    }

    private val KONUM_ANAHTARI = "konum_anahtari"

    private fun izinVar(izin: String) =
        if (izin == KONUM_ANAHTARI) WifiAg.konumAcik(this)
        else checkSelfPermission(izin) == PackageManager.PERMISSION_GRANTED

    private fun izinIste(izin: String) {
        if (izin == KONUM_ANAHTARI) {
            if (izinVar(izin)) Toast.makeText(this, "Konum zaten açık ✅", Toast.LENGTH_SHORT).show()
            else konumAyariAc()
            return
        }
        if (izinVar(izin)) {
            Toast.makeText(this, "Bu izin zaten açık ✅", Toast.LENGTH_SHORT).show()
            return
        }
        val p = getSharedPreferences("ayar", MODE_PRIVATE)
        val dahaOnceSoruldu = p.getBoolean("soruldu_$izin", false)
        // Android ikinci retten sonra pencereyi gostermez: dogrudan ayarlara git
        if (dahaOnceSoruldu && !shouldShowRequestPermissionRationale(izin)) {
            Toast.makeText(this, "Ayarlar → İzinler kısmından açabilirsin", Toast.LENGTH_LONG).show()
            ayarlariAc()
            return
        }
        p.edit().putBoolean("soruldu_$izin", true).apply()
        requestPermissions(arrayOf(izin), 9)
    }

    private fun ayarlariAc() {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName"))
            )
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun izinleriGuncelle() {
        for ((izin, durumT, btn) in izinSatirlari) {
            val var_ = izinVar(izin)
            btn.text = if (var_) "✅ Açık" else "Aç"
            btn.background = if (var_) Tema.ikon(yog, Renk.YESIL, 20) else Tema.gecis(yog, 20)
            durumT.setTextColor(if (var_) Renk.SOLUK else Renk.KIRMIZI)
        }
    }

    private fun izinliyse(is_: () -> Unit) {
        val gerekli = if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (gerekli.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
            is_()
        } else {
            bekleyenIs = is_
            val p = getSharedPreferences("ayar", MODE_PRIVATE).edit()
            for (g in gerekli) p.putBoolean("soruldu_$g", true)
            p.apply()
            requestPermissions(gerekli, 8)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        izinleriGuncelle()
        if (requestCode != 8) return
        val is_ = bekleyenIs
        bekleyenIs = null
        if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            is_?.invoke()
        } else {
            Toast.makeText(this, "Yakındaki cihazlar izni olmadan kendi Wi-Fi'ı kurulamaz. Aşağıdaki İzinler kısmından açabilirsin", Toast.LENGTH_LONG).show()
        }
    }

    /** Yayini baslatir ama tahtaya girmez: once adres/QR gorunsun. */
    private fun cizimBaslat() {
        if (!Durum.yayinda) YayinServisi.cizimBaslat(this)
        ui.postDelayed({ yenile() }, 400)
    }

    private fun secimGoster() {
        val dlg = Dialog(this)
        val kutu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Tema.kart(yog, 26, Renk.ARKA)
            setPadding(dp(20), dp(22), dp(20), dp(20))
        }
        kutu.addView(yazi("Nasıl yayın yapalım?", 20f, kalin = true).apply { gravity = Gravity.CENTER })
        val satir = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        satir.addView(
            modKarti("✏️", "Tahtadan çiz", "Uygulamanın kendi çizim tahtası, gecikmesiz", Renk.MOR) {
                dlg.dismiss(); agHazirla { cizimBaslat() }
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        satir.addView(
            modKarti("📱", "Ekranı paylaş", "Tabletteki herhangi bir uygulamayı yansıt", Renk.MAVI) {
                dlg.dismiss(); agHazirla { ekranBaslat() }
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(12) }
        )
        satir.addView(
            modKarti("📷", "Belge kamerası", "Kitabı, defteri, deneyi kamerayla tahtaya yansıt", Renk.TURKUAZ) {
                dlg.dismiss(); agHazirla { cizimBaslat(); startActivity(Intent(this, KameraActivity::class.java)) }
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(12) }
        )
        kutu.addView(satir, lp(18))
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.setContentView(kutu)
        dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dlg.window?.setLayout(
            (minOf(resources.displayMetrics.widthPixels, dp(760)) * 0.94f).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dlg.show()
    }

    private fun ekranBaslat() {
        val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        try {
            startActivityForResult(mpm.createScreenCaptureIntent(), 42)
        } catch (e: Exception) {
            Toast.makeText(this, "Ekran paylaşımı açılamadı", Toast.LENGTH_LONG).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 42) return
        if (resultCode != RESULT_OK || data == null) {
            if (!Durum.yayinda) WifiAg.kapat()
            Toast.makeText(this, "Ekran paylaşımına izin verilmedi", Toast.LENGTH_SHORT).show()
            return
        }
        startForegroundService(
            Intent(this, YayinServisi::class.java)
                .putExtra("kod", resultCode)
                .putExtra("veri", data)
        )
        ui.postDelayed({ yenile() }, 600)
    }

    private fun yenile() {
        val acik = Durum.yayinda
        nokta.background = daire(if (acik) Renk.YESIL else Renk.SOLUK)
        val cizimde = acik && Durum.anaMod == "cizim"
        durumYazi.text = when {
            !acik -> "Yayın kapalı"
            Durum.perde == "dondur" -> "⏸️ Tahta donduruldu"
            Durum.perde == "karart" -> "⬛ Tahta karartıldı"
            Durum.mod == "kamera" -> "Yayında  •  📷 Belge kamerası"
            cizimde -> "Yayında  •  Tahta modu"
            else -> "Yayında  •  Ekran ${Durum.kareBoyut}"
        } + (Ortak.sayacMetni()?.let { "   $it" } ?: "")
        kontrolSatiri.visibility = if (acik) View.VISIBLE else View.GONE
        dondurHap.text = if (Durum.perde == "dondur") "▶️ Devam" else "⏸️ Dondur"
        karartHap.text = if (Durum.perde == "karart") "▶️ Göster" else "⬛ Karart"
        sayacHap.text = Ortak.sayacMetni() ?: "⏲️ Sayaç"
        pdfGoster(cizimde)
        izleyiciYazi.text = "👁 ${Durum.izleyici.get()}"
        modKutu.visibility = if (acik) View.GONE else View.VISIBLE
        calisKutu.visibility = if (acik) View.VISIBLE else View.GONE
        cizimeDon.visibility = if (cizimde) View.VISIBLE else View.GONE

        if (acik) {
            val liste = Ag.adresler()
            if (liste.isEmpty()) {
                adresBaslik.text = "Tahtanın bağlanacağı bir ağ yok"
                adresYazi.text = "📡❌"
                qr.visibility = View.GONE
                val neden = WifiAg.sonHata
                digerYazi.text = buildString {
                    if (neden != null) append("Sebep: ").append(neden).append("\n")
                    if (!WifiAg.konumAcik(this@MainActivity)) append("📍 Konum anahtarı kapalı, aşağıdaki İzinler'den aç\n")
                    if (!WifiAg.radyoAcik(this@MainActivity)) append("📶 Wi-Fi anahtarı kapalı (bağlanman gerekmez, sadece aç)\n")
                    append("Aşağıdaki düğmeyle kendi Wi-Fi'ını kur ya da hotspot aç")
                }
                agTekrar.visibility = View.VISIBLE
                sonUrl = null
            } else {
                agTekrar.visibility = View.GONE
                val ana = liste[0]
                val url = Ag.url(ana.ip)
                adresBaslik.text = (if (WifiAg.acik) "② 🌐  " else "🌐  ") + "Tahtada Chrome'a bunu yaz  •  ${ana.tur}"
                adresYazi.text = url
                if (url != sonUrl) {
                    try {
                        qr.setImageBitmap(Qr.olustur(url))
                    } catch (_: Exception) {
                    }
                    sonUrl = url
                }
                qr.visibility = View.VISIBLE
                digerYazi.text = if (liste.size > 1) {
                    "Diğer adresler:\n" + liste.drop(1).joinToString("\n") { "${it.tur}: ${Ag.url(it.ip)}" }
                } else {
                    "Telefon kamerasıyla QR'ı okutarak da açabilirsin"
                }
            }
        } else {
            agTekrar.visibility = View.GONE
            adresBaslik.text = "Bir mod seçince tahtaya yazacağın adres ve QR kod burada çıkacak"
            adresYazi.text = "📺"
            qr.visibility = View.GONE
            digerYazi.text = ""
            sonUrl = null
        }

        if (WifiAg.acik) {
            agKart.visibility = View.VISIBLE
            agAdYazi.text = "${WifiAg.gercekAd}\n🔑 ${WifiAg.gercekSifre}"
            val q = WifiAg.qrMetni()
            if (q != sonAgQr) {
                try { agQr.setImageBitmap(Qr.olustur(q)) } catch (_: Exception) {}
                sonAgQr = q
            }
        } else {
            agKart.visibility = View.GONE
            sonAgQr = null
        }

        izinleriGuncelle()

        Durum.hata?.let {
            Toast.makeText(this, it, Toast.LENGTH_LONG).show()
            Durum.hata = null
        }
    }
}
