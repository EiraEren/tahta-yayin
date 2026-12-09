package com.eira.tahtayayin

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Tahta modu: tabletin kendi cizim tahtasi. */
class CizimActivity : Activity() {

    private lateinit var alan: CizimAlani
    private val ui = Handler(Looper.getMainLooper())
    private val araclar = LinkedHashMap<String, TextView>()
    private val renkler = ArrayList<Pair<Int, View>>()
    private val boyutlar = ArrayList<View>()
    private lateinit var sayfaYazi: TextView
    private lateinit var arkaYazi: TextView
    private lateinit var parmakBtn: TextView
    private lateinit var durumYazi: TextView

    private val RENKLER = intArrayOf(
        0xFF111827.toInt(), 0xFFFFFFFF.toInt(), 0xFF2563EB.toInt(), 0xFFDC2626.toInt(),
        0xFF16A34A.toInt(), 0xFF7C3AED.toInt(), 0xFFEAB308.toInt(), 0xFFEC4899.toInt()
    )
    private val ARKALAR = listOf("beyaz", "kareli", "cizgili", "siyah")
    private val ARKA_AD = mapOf("beyaz" to "Beyaz", "kareli" to "Kareli", "cizgili" to "Çizgili", "siyah" to "Siyah")

    private val yenileyici = object : Runnable {
        override fun run() {
            durumGuncelle()
            ui.postDelayed(this, 1000)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun yuvarlak(renk: Int, r: Int) = GradientDrawable().apply { setColor(renk); cornerRadius = dp(r).toFloat() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Renk.ARKA
        window.navigationBarColor = Renk.ARKA
        tamEkran()

        alan = CizimAlani(this)
        alan.degisti = { sayfaGuncelle() }

        val kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Renk.ARKA)
        }
        kok.addView(aracCubugu(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)))
        kok.addView(alan, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(kok)

        aracSec("kalem")
        renkSec(alan.renk)
        boyutSec(1)
        sayfaGuncelle()
    }

    @Suppress("DEPRECATION")
    private fun tamEkran() {
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) tamEkran()
    }

    override fun onResume() {
        super.onResume()
        Durum.onPlanda.incrementAndGet()
        ui.post(yenileyici)
        alan.hepsiniCiz()
    }

    override fun onPause() {
        super.onPause()
        Durum.onPlanda.decrementAndGet()
        ui.removeCallbacks(yenileyici)
    }

    // ---------- arac cubugu

    private fun dugme(metin: String, sp: Float = 22f, tik: () -> Unit): TextView =
        TextView(this).apply {
            text = metin
            textSize = sp
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = yuvarlak(Renk.KART2, 14)
            setOnClickListener { tik() }
        }

    private fun ekle(grup: LinearLayout, v: View, gen: Int = 48) {
        grup.addView(v, LinearLayout.LayoutParams(dp(gen), dp(48)).apply { leftMargin = dp(6) })
    }

    private fun ayrac(grup: LinearLayout) {
        grup.addView(View(this).apply { setBackgroundColor(Renk.CIZGI) },
            LinearLayout.LayoutParams(dp(2), dp(32)).apply { leftMargin = dp(10); rightMargin = dp(4) })
    }

    private fun aracCubugu(): View {
        val g = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), 0, dp(12), 0)
        }

        ekle(g, dugme("🏠") { finish() })
        ekle(g, dugme("🔗") { adresGoster() })
        ayrac(g)

        for ((ad, ikon) in listOf("kalem" to "✏️", "fosfor" to "🖍️", "silgi" to "🧽", "lazer" to "🔴")) {
            val b = dugme(ikon) { aracSec(ad) }
            araclar[ad] = b
            ekle(g, b)
        }
        ayrac(g)

        for (r in RENKLER) {
            val v = View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(r) }
                setOnClickListener { renkSec(r) }
            }
            renkler.add(Pair(r, v))
            g.addView(v, LinearLayout.LayoutParams(dp(34), dp(34)).apply { leftMargin = dp(8) })
        }
        ayrac(g)

        for (i in 0..2) {
            val kutu = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                background = yuvarlak(Renk.KART2, 14)
                setOnClickListener { boyutSec(i) }
            }
            val nokta = View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
            }
            val s = dp(6 + i * 6)
            kutu.addView(nokta, LinearLayout.LayoutParams(s, s))
            boyutlar.add(kutu)
            ekle(g, kutu)
        }
        ayrac(g)

        ekle(g, dugme("↩️") { if (Cizim.geri()) { alan.hepsiniCiz(); sayfaGuncelle() } })
        ekle(g, dugme("↪️") { if (Cizim.ileri()) { alan.hepsiniCiz(); sayfaGuncelle() } })
        ekle(g, dugme("🗑️") {
            Cizim.temizle()
            alan.hepsiniCiz()
            Toast.makeText(this, "Temizlendi (↩️ ile geri alabilirsin)", Toast.LENGTH_SHORT).show()
        })
        ayrac(g)

        arkaYazi = dugme("📄 Beyaz", 15f) { arkaDegistir() }
        ekle(g, arkaYazi, 110)
        ayrac(g)

        ekle(g, dugme("◀️") { if (Cizim.sayfaGit(Cizim.aktif - 1)) { alan.hepsiniCiz(); sayfaGuncelle() } })
        sayfaYazi = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Renk.YAZI)
        }
        ekle(g, sayfaYazi, 56)
        ekle(g, dugme("▶️") { if (Cizim.sayfaGit(Cizim.aktif + 1)) { alan.hepsiniCiz(); sayfaGuncelle() } })
        ekle(g, dugme("➕") { Cizim.yeniSayfa(); alan.hepsiniCiz(); sayfaGuncelle() })
        ayrac(g)

        parmakBtn = dugme("✋") {
            alan.parmakAcik = !alan.parmakAcik
            parmakBtn.background = yuvarlak(if (alan.parmakAcik) Renk.TURKUAZ else Renk.KART2, 14)
            Toast.makeText(
                this,
                if (alan.parmakAcik) "Parmakla çizim açık" else "Sadece kalem çizer (avuç içi dokunuşu yok sayılır)",
                Toast.LENGTH_SHORT
            ).show()
        }
        parmakBtn.background = yuvarlak(Renk.TURKUAZ, 14)
        ekle(g, parmakBtn)

        durumYazi = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener {
                if (!Durum.yayinda) {
                    YayinServisi.cizimBaslat(this@CizimActivity)
                    ui.postDelayed({ adresGoster() }, 600)
                } else {
                    adresGoster()
                }
            }
        }
        g.addView(durumYazi, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)).apply { leftMargin = dp(10) })

        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Renk.KART)
            addView(g, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
    }

    /** Tahtaya yazilacak adresi ve QR kodu gosterir. */
    private fun adresGoster() {
        val dlg = Dialog(this)
        val kutu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = Tema.kart(resources.displayMetrics.density, 26, Renk.ARKA)
            setPadding(dp(24), dp(22), dp(24), dp(22))
        }
        fun yz(t: String, sp: Float, r: Int, kalin: Boolean = false) = TextView(this).apply {
            text = t; textSize = sp; setTextColor(r); gravity = Gravity.CENTER
            if (kalin) typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val liste = Ag.adresler()
        if (!Durum.yayinda) {
            kutu.addView(yz("Yayın kapalı", 20f, Color.WHITE))
            kutu.addView(yz("Üstteki kırmızı düğmeye basıp yayını başlat", 14f, Renk.SOLUK))
        } else if (liste.isEmpty()) {
            kutu.addView(yz("Ağ bulunamadı", 20f, Color.WHITE))
            kutu.addView(yz("Hotspot açık mı?", 14f, Renk.SOLUK))
        } else {
            val url = Ag.url(liste[0].ip)
            kutu.addView(yz("Tahtada Chrome'a bunu yaz", 14f, Renk.SOLUK))
            kutu.addView(yz(url, 24f, Color.WHITE, true).apply { setPadding(0, dp(8), 0, dp(12)) })
            kutu.addView(ImageView(this).apply {
                background = yuvarlak(Color.WHITE, 16)
                setPadding(dp(10), dp(10), dp(10), dp(10))
                setImageBitmap(Qr.olustur(url))
            }, LinearLayout.LayoutParams(dp(240), dp(240)))
        }
        kutu.setOnClickListener { dlg.dismiss() }
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.setContentView(kutu)
        dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dlg.setOnDismissListener { tamEkran() }
        dlg.show()
    }

    private fun aracSec(ad: String) {
        alan.tip = ad
        for ((k, v) in araclar) v.background = yuvarlak(if (k == ad) Renk.MAVI else Renk.KART2, 14)
    }

    private fun renkSec(r: Int) {
        alan.renk = r
        if (alan.tip == "silgi" || alan.tip == "lazer") aracSec("kalem")
        for ((rr, v) in renkler) {
            val d = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(rr)
                if (rr == r) setStroke(dp(4), Renk.MAVI) else setStroke(dp(1), 0xFF475569.toInt())
            }
            v.background = d
        }
    }

    private fun boyutSec(i: Int) {
        alan.boyutNo = i
        boyutlar.forEachIndexed { j, v -> v.background = yuvarlak(if (j == i) Renk.MAVI else Renk.KART2, 14) }
    }

    private fun arkaDegistir() {
        val yeni = ARKALAR[(ARKALAR.indexOf(Cizim.arka) + 1) % ARKALAR.size]
        Cizim.arkaDegistir(yeni)
        // koyu zeminde siyah kalem gorunmez: otomatik beyaza gec (tersi de)
        if (yeni == "siyah" && alan.renk == RENKLER[0]) renkSec(RENKLER[1])
        if (yeni != "siyah" && alan.renk == RENKLER[1]) renkSec(RENKLER[0])
        sayfaGuncelle()
        alan.invalidate()
    }

    private fun sayfaGuncelle() {
        sayfaYazi.text = "${Cizim.aktif + 1}/${Cizim.sayfalar.size}"
        arkaYazi.text = "📄 ${ARKA_AD[Cizim.arka] ?: Cizim.arka}"
    }

    private fun durumGuncelle() {
        if (Durum.yayinda) {
            durumYazi.text = "🟢 Yayında  👁 ${Durum.izleyici.get()}"
            durumYazi.background = Tema.ikon(resources.displayMetrics.density, Renk.YESIL, 14)
        } else {
            durumYazi.text = "⚪ Yayın kapalı – başlat"
            durumYazi.background = Tema.ikon(resources.displayMetrics.density, Renk.KIRMIZI, 14)
        }
    }
}
