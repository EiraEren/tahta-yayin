package com.eira.tahtayayin

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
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
import java.io.ByteArrayOutputStream
import kotlin.concurrent.thread

/** Tahta modu: tabletin kendi cizim tahtasi. */
class CizimActivity : Activity() {

    private lateinit var alan: CizimAlani
    private val ui = Handler(Looper.getMainLooper())
    private val araclar = LinkedHashMap<String, TextView>()
    private val renkler = ArrayList<Pair<Int, View>>()
    private val boyutlar = ArrayList<View>()
    private lateinit var sayfaYazi: TextView
    private lateinit var zoomYazi: TextView
    private lateinit var parmakBtn: TextView
    private lateinit var dondurBtn: TextView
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

    private val yog: Float get() = resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * yog).toInt()
    private fun yuvarlak(renk: Int, r: Int) = GradientDrawable().apply { setColor(renk); cornerRadius = dp(r).toFloat() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Kayit.baslat(this)
        window.statusBarColor = Renk.ARKA
        window.navigationBarColor = Renk.ARKA
        tamEkran()

        alan = CizimAlani(this)
        alan.degisti = { sayfaGuncelle() }
        alan.gorunumDegisti = { zoomGuncelle() }

        val kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Renk.ARKA)
        }
        kok.addView(aracCubugu(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)))
        kok.addView(alan, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(kok)

        aracSec("kalem")
        renkSec(if (Cizim.arka == "siyah") RENKLER[1] else RENKLER[0])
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
        sayfaGuncelle()
    }

    override fun onPause() {
        super.onPause()
        Durum.onPlanda.decrementAndGet()
        ui.removeCallbacks(yenileyici)
        Kayit.simdiKaydet()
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
        ekle(g, dugme("☰") { menuAc() })
        ayrac(g)

        val aracListesi = listOf(
            "kalem" to "✏️", "fosfor" to "🖍️", "silgi" to "🧽", "lazer" to "🔴",
            "cizgi" to "📏", "ok" to "➡️", "dikdortgen" to "⬜", "elips" to "⭕"
        )
        for ((i, ar) in aracListesi.withIndex()) {
            if (i == 4) ayrac(g)
            val b = dugme(ar.second) { aracSec(ar.first) }
            araclar[ar.first] = b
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

        ekle(g, dugme("◀️") { if (Cizim.sayfaGit(Cizim.aktif - 1)) sayfaDegisti() })
        sayfaYazi = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Renk.YAZI)
        }
        ekle(g, sayfaYazi, 56)
        ekle(g, dugme("▶️") { if (Cizim.sayfaGit(Cizim.aktif + 1)) sayfaDegisti() })
        ekle(g, dugme("➕") { Cizim.yeniSayfa(); sayfaDegisti() })
        ayrac(g)

        zoomYazi = dugme("🔍 100%", 14f) { alan.gorunumuSifirla() }
        ekle(g, zoomYazi, 92)
        dondurBtn = dugme("⏸️") { Durum.perdeDegistir("dondur"); durumGuncelle() }
        ekle(g, dondurBtn)
        parmakBtn = dugme("✋") {
            alan.parmakAcik = !alan.parmakAcik
            parmakBtn.background = Tema.ikon(yog, if (alan.parmakAcik) Renk.TURKUAZ else Renk.SOLUK, 14)
            Toast.makeText(
                this,
                if (alan.parmakAcik) "Parmakla çizim açık (iki parmak: yakınlaştır)"
                else "Sadece kalem çizer. Parmakla tahtayı kaydırırsın",
                Toast.LENGTH_SHORT
            ).show()
        }
        parmakBtn.background = Tema.ikon(yog, Renk.TURKUAZ, 14)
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
            background = Tema.kart(yog, 0)
            addView(g, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
    }

    private fun sayfaDegisti() {
        alan.hepsiniCiz()
        sayfaGuncelle()
        zoomGuncelle()
    }

    // ---------- menu

    private fun menuAc() {
        val karartik = Durum.perde == "karart"
        val ogeler = listOf(
            Triple("🖼️", "Resim / PDF", Renk.MAVI),
            Triple("📷", "Belge kamerası", Renk.TURKUAZ),
            Triple("⏲️", "Sayaç", Renk.SARI),
            Triple(if (karartik) "▶️" else "⬛", if (karartik) "Tahtayı göster" else "Karart", Renk.SOLUK),
            Triple("📄", "Zemin: ${ARKA_AD[Cizim.arka]}", Renk.MOR),
            Triple("🧹", "Resmi kaldır", Renk.KIRMIZI),
            Triple("💾", "PDF kaydet", Renk.YESIL),
            Triple("🗂️", "Yeni ders", Renk.KIRMIZI),
            Triple("🔗", "Adres / QR", Renk.MAVI)
        )
        Ortak.izgaraPenceresi(this, "Menü", ogeler, 3) { i, dlg ->
            dlg.dismiss()
            when (i) {
                0 -> dosyaSec()
                1 -> startActivity(Intent(this, KameraActivity::class.java))
                2 -> Ortak.sayacPenceresi(this)
                3 -> {
                    Durum.perdeDegistir("karart")
                    durumGuncelle()
                }
                4 -> arkaDegistir()
                5 -> {
                    if (Cizim.sayfa.resim != null) {
                        Cizim.resimKaldir()
                        alan.hepsiniCiz()
                    } else {
                        Toast.makeText(this, "Bu sayfada resim yok", Toast.LENGTH_SHORT).show()
                    }
                }
                6 -> Ortak.pdfPaylas(this)
                7 -> yeniDersSor()
                8 -> adresGoster()
            }
        }
    }

    private fun yeniDersSor() {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Yeni ders başlasın mı?")
            .setMessage("Bütün sayfalar silinecek.")
            .setPositiveButton("💾 Önce PDF kaydet") { _, _ ->
                Ortak.pdfPaylas(this) {
                    Cizim.yeniDers()
                    sayfaDegisti()
                }
            }
            .setNegativeButton("🗑️ Kaydetmeden sil") { _, _ ->
                Cizim.yeniDers()
                sayfaDegisti()
            }
            .setNeutralButton("Vazgeç", null)
            .show()
    }

    // ---------- resim / PDF ice aktarma

    private fun dosyaSec() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "application/pdf"))
        }
        try {
            startActivityForResult(i, 21)
        } catch (_: Exception) {
            Toast.makeText(this, "Dosya seçici açılamadı", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 21 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val pdf = (contentResolver.getType(uri) ?: "").contains("pdf") || uri.toString().lowercase().endsWith(".pdf")
        Toast.makeText(this, if (pdf) "📄 PDF sayfaları ekleniyor…" else "🖼️ Resim ekleniyor…", Toast.LENGTH_SHORT).show()
        thread {
            val sonuc = try {
                if (pdf) {
                    pdfAktar(uri)
                } else {
                    resimAktar(uri)
                    "Resim yeni sayfaya eklendi"
                }
            } catch (e: Throwable) {
                "Eklenemedi: ${e.message}"
            }
            runOnUiThread {
                sayfaDegisti()
                Toast.makeText(this, sonuc, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun jpeg(b: Bitmap, kalite: Int = 88): ByteArray {
        val o = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.JPEG, kalite, o)
        return o.toByteArray()
    }

    private fun pdfAktar(uri: Uri): String {
        val fd = contentResolver.openFileDescriptor(uri, "r") ?: return "PDF açılamadı"
        val r = PdfRenderer(fd)
        try {
            val adet = minOf(r.pageCount, 60)
            for (i in 0 until adet) {
                val p = r.openPage(i)
                try {
                    val olcek = 1800f / maxOf(p.width, p.height)
                    val bw = maxOf(1, (p.width * olcek).toInt())
                    val bh = maxOf(1, (p.height * olcek).toInt())
                    val b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                    b.eraseColor(Color.WHITE)
                    p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    Cizim.resimEkle(jpeg(b, 85), bw, bh, true)
                    b.recycle()
                } finally {
                    p.close()
                }
            }
            return if (r.pageCount > adet) "İlk $adet sayfa eklendi" else "$adet sayfa eklendi"
        } finally {
            r.close()
        }
    }

    private fun resimAktar(uri: Uri) {
        val sinir = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, sinir) }
        var ornek = 1
        while (maxOf(sinir.outWidth, sinir.outHeight) / ornek > 2400) ornek *= 2
        var b = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = ornek })
        } ?: throw IllegalStateException("Resim okunamadı")
        // fotograf yan cekildiyse duzelt
        val yon = try {
            contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val aci = when (yon) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (aci != 0f) {
            val m = Matrix().apply { postRotate(aci) }
            b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
        }
        Cizim.resimEkle(jpeg(b), b.width, b.height, true)
    }

    // ---------- adres

    /** Tahtaya yazilacak adresi ve QR kodu gosterir. */
    private fun adresGoster() {
        val dlg = Dialog(this)
        val kutu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = Tema.kart(yog, 26, Renk.ARKA)
            setPadding(dp(24), dp(22), dp(24), dp(22))
        }
        fun yz(t: String, sp: Float, r: Int, kalin: Boolean = false) = TextView(this).apply {
            text = t
            textSize = sp
            setTextColor(r)
            gravity = Gravity.CENTER
            if (kalin) typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val liste = Ag.adresler()
        if (!Durum.yayinda) {
            kutu.addView(yz("Yayın kapalı", 20f, Color.WHITE))
            kutu.addView(yz("Üstteki kırmızı düğmeye basıp yayını başlat", 14f, Renk.SOLUK))
        } else if (liste.isEmpty()) {
            kutu.addView(yz("Ağ bulunamadı", 20f, Color.WHITE))
            kutu.addView(yz("Ana ekrandan kendi Wi-Fi'ını kur", 14f, Renk.SOLUK))
        } else {
            val url = Ag.url(liste[0].ip)
            kutu.addView(yz("Tahtada Chrome'a bunu yaz", 14f, Renk.SOLUK))
            kutu.addView(yz(url, 24f, Color.WHITE, true).apply { setPadding(0, dp(8), 0, dp(12)) })
            kutu.addView(ImageView(this).apply {
                background = yuvarlak(Color.WHITE, 16)
                setPadding(dp(10), dp(10), dp(10), dp(10))
                setImageBitmap(Qr.olustur(url))
            }, LinearLayout.LayoutParams(dp(240), dp(240)))
            kutu.addView(yz("Öğrenciler de telefonla okutup izleyebilir", 13f, Renk.SOLUK).apply { setPadding(0, dp(10), 0, 0) })
        }
        kutu.setOnClickListener { dlg.dismiss() }
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.setContentView(kutu)
        dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dlg.setOnDismissListener { tamEkran() }
        dlg.show()
    }

    // ---------- secimler

    private fun aracSec(ad: String) {
        alan.tip = ad
        for ((k, v) in araclar) v.background = if (k == ad) Tema.gecis(yog, 14) else yuvarlak(Renk.KART2, 14)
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
        boyutlar.forEachIndexed { j, v -> v.background = if (j == i) Tema.gecis(yog, 14) else yuvarlak(Renk.KART2, 14) }
    }

    private fun arkaDegistir() {
        val yeni = ARKALAR[(ARKALAR.indexOf(Cizim.arka) + 1) % ARKALAR.size]
        Cizim.arkaDegistir(yeni)
        // koyu zeminde siyah kalem gorunmez: otomatik beyaza gec (tersi de)
        if (yeni == "siyah" && alan.renk == RENKLER[0]) renkSec(RENKLER[1])
        if (yeni != "siyah" && alan.renk == RENKLER[1]) renkSec(RENKLER[0])
        sayfaGuncelle()
        alan.invalidate()
        Toast.makeText(this, "📄 Zemin: ${ARKA_AD[yeni]}", Toast.LENGTH_SHORT).show()
    }

    private fun sayfaGuncelle() {
        sayfaYazi.text = "${Cizim.aktif + 1}/${Cizim.sayfalar.size}"
    }

    private fun zoomGuncelle() {
        zoomYazi.text = "🔍 ${Math.round(Cizim.sayfa.z * 100)}%"
    }

    private fun durumGuncelle() {
        val sayac = Ortak.sayacMetni()
        val perde = when (Durum.perde) {
            "dondur" -> "⏸️ Donduruldu"
            "karart" -> "⬛ Karartıldı"
            else -> null
        }
        if (Durum.yayinda) {
            val parcalar = listOfNotNull(perde ?: "🟢 Yayında  👁 ${Durum.izleyici.get()}", sayac)
            durumYazi.text = parcalar.joinToString("   ")
            durumYazi.background = Tema.ikon(yog, if (perde != null) Renk.SARI else Renk.YESIL, 14)
        } else {
            durumYazi.text = "⚪ Yayın kapalı – başlat"
            durumYazi.background = Tema.ikon(yog, Renk.KIRMIZI, 14)
        }
        dondurBtn.text = if (Durum.perde == "dondur") "▶️" else "⏸️"
        dondurBtn.background = if (Durum.perde == "dondur") Tema.ikon(yog, Renk.SARI, 14) else yuvarlak(Renk.KART2, 14)
        zoomGuncelle()
    }
}
