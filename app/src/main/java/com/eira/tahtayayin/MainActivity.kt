package com.eira.tahtayayin

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

object Renk {
    val ARKA = 0xFF0B1220.toInt()
    val KART = 0xFF151F33.toInt()
    val KART2 = 0xFF1E2A44.toInt()
    val MAVI = 0xFF3B82F6.toInt()
    val TURKUAZ = 0xFF14B8A6.toInt()
    val MOR = 0xFF8B5CF6.toInt()
    val YESIL = 0xFF22C55E.toInt()
    val KIRMIZI = 0xFFEF4444.toInt()
    val YAZI = 0xFFE5E7EB.toInt()
    val SOLUK = 0xFF94A3B8.toInt()
}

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
    private lateinit var buton: TextView
    private lateinit var butonAlt: TextView
    private lateinit var adresBaslik: TextView
    private lateinit var adresYazi: TextView
    private lateinit var qr: ImageView
    private lateinit var digerYazi: TextView
    private lateinit var kaliteDeger: TextView
    private lateinit var fpsDeger: TextView
    private var sonUrl: String? = null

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

    private fun kart() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = yuvarlak(Renk.KART, 20)
        setPadding(dp(18), dp(18), dp(18), dp(18))
    }

    private fun lp(ust: Int = 14) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(ust) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ayarlar.yukle(this)
        window.statusBarColor = Renk.ARKA
        window.navigationBarColor = Renk.ARKA
        setContentView(arayuz())
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
    }

    override fun onResume() {
        super.onResume()
        ui.post(yenileyici)
    }

    override fun onPause() {
        super.onPause()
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
            yazi("📡", 26f).apply { gravity = Gravity.CENTER; background = yuvarlak(Renk.MAVI, 16) },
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
            background = yuvarlak(Renk.KART, 18)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        nokta = View(this).apply { background = daire(Renk.SOLUK) }
        durum.addView(nokta, LinearLayout.LayoutParams(dp(12), dp(12)))
        durumYazi = yazi("Yayın kapalı", 16f, kalin = true).apply { setPadding(dp(10), 0, 0, 0) }
        durum.addView(durumYazi, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        izleyiciYazi = yazi("👁 0", 16f).apply {
            background = yuvarlak(Renk.KART2, 12)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        durum.addView(izleyiciYazi)
        kok.addView(durum, lp(22))

        // --- buyuk buton
        val butonKutu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        buton = yazi("▶", 54f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = daire(Renk.MAVI)
            elevation = dp(8).toFloat()
            setOnClickListener { butonaBasildi() }
        }
        butonKutu.addView(buton, LinearLayout.LayoutParams(dp(170), dp(170)))
        butonAlt = yazi("Yayını başlat", 18f, kalin = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }
        butonKutu.addView(butonAlt)
        kok.addView(butonKutu, lp(28))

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
        kok.addView(adres, lp(28))

        // --- kutucuklar
        val satir = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val h = kutucuk("📶", "Hotspot", "Ayarı aç", Renk.TURKUAZ) { hotspotAc() }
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
        kok.addView(satir, lp(14))

        // --- adimlar
        val adimlar = kart()
        adimlar.addView(yazi("Nasıl kullanılır?", 16f, kalin = true))
        val liste = listOf(
            "📶" to "Tabletten hotspot'u aç (internet gerekmez)",
            "🖥️" to "Akıllı tahtayı bu Wi-Fi'ye bağla",
            "▶️" to "Burada Yayını başlat'a bas",
            "🌐" to "Tahtada Chrome'u aç, yukarıdaki adresi yaz"
        )
        for ((ikon, metin) in liste) {
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            r.addView(
                yazi(ikon, 20f).apply { gravity = Gravity.CENTER; background = yuvarlak(Renk.KART2, 12) },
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
            setBackgroundColor(Renk.ARKA)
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
            background = yuvarlak(Renk.KART, 18)
            setPadding(dp(8), dp(14), dp(8), dp(14))
            isClickable = true
            setOnClickListener { tik() }
        }
        k.addView(
            yazi(ikon, 22f).apply { gravity = Gravity.CENTER; background = yuvarlak(renk, 14) },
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

    private fun butonaBasildi() {
        if (Durum.yayinda) {
            stopService(Intent(this, YayinServisi::class.java))
            ui.postDelayed({ yenile() }, 300)
            return
        }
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

    private fun qrOlustur(metin: String): Bitmap {
        val m = QRCodeWriter().encode(
            metin, BarcodeFormat.QR_CODE, 600, 600, mapOf(EncodeHintType.MARGIN to 1)
        )
        val w = m.width
        val hh = m.height
        val px = IntArray(w * hh)
        for (y in 0 until hh) for (x in 0 until w) px[y * w + x] = if (m.get(x, y)) Renk.ARKA else Color.WHITE
        return Bitmap.createBitmap(px, w, hh, Bitmap.Config.ARGB_8888)
    }

    private fun yenile() {
        val acik = Durum.yayinda
        nokta.background = daire(if (acik) Renk.YESIL else Renk.SOLUK)
        durumYazi.text = if (acik) "Yayında  •  ${Durum.kareBoyut}" else "Yayın kapalı"
        izleyiciYazi.text = "👁 ${Durum.izleyici.get()}"
        buton.text = if (acik) "■" else "▶"
        buton.background = daire(if (acik) Renk.KIRMIZI else Renk.MAVI)
        butonAlt.text = if (acik) "Yayını durdur" else "Yayını başlat"

        if (acik) {
            val liste = Ag.adresler()
            if (liste.isEmpty()) {
                adresBaslik.text = "Ağ bulunamadı"
                adresYazi.text = "Hotspot açık mı?"
                qr.visibility = View.GONE
                digerYazi.text = ""
                sonUrl = null
            } else {
                val ana = liste[0]
                val url = Ag.url(ana.ip)
                adresBaslik.text = "${ana.tur}  •  Tahtada Chrome'a bunu yaz"
                adresYazi.text = url
                if (url != sonUrl) {
                    try {
                        qr.setImageBitmap(qrOlustur(url))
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
            adresBaslik.text = "Yayını başlatınca tahtaya yazacağın adres ve QR kod burada çıkacak"
            adresYazi.text = "📺"
            qr.visibility = View.GONE
            digerYazi.text = ""
            sonUrl = null
        }

        Durum.hata?.let {
            Toast.makeText(this, it, Toast.LENGTH_LONG).show()
            Durum.hata = null
        }
    }
}
