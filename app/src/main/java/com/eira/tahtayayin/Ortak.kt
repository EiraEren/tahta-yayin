package com.eira.tahtayayin

import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/** Ana ekran ve cizim ekraninin ortak kullandigi pencereler ve islemler. */
object Ortak {
    private fun d(a: Activity) = a.resources.displayMetrics.density
    private fun dp(a: Activity, v: Int) = (v * d(a)).toInt()

    private fun yazi(a: Activity, t: String, sp: Float, renk: Int = Renk.YAZI, kalin: Boolean = false) =
        TextView(a).apply {
            text = t
            textSize = sp
            setTextColor(renk)
            gravity = Gravity.CENTER
            if (kalin) typeface = Typeface.DEFAULT_BOLD
        }

    /** Temaya uygun, ikonlu kutucuklardan olusan bir pencere. */
    fun izgaraPenceresi(
        a: Activity,
        baslik: String,
        ogeler: List<Triple<String, String, Int>>,
        sutun: Int = 4,
        tik: (Int, Dialog) -> Unit
    ): Dialog {
        val dlg = Dialog(a)
        val kutu = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = Tema.kart(d(a), 26, Renk.ARKA)
            setPadding(dp(a, 18), dp(a, 18), dp(a, 18), dp(a, 18))
        }
        kutu.addView(yazi(a, baslik, 18f, kalin = true), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        val izgara = GridLayout(a).apply { columnCount = sutun }
        ogeler.forEachIndexed { i, (ikon, ad, renk) ->
            val k = LinearLayout(a).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = Tema.kart(d(a), 18, Renk.KART)
                setPadding(dp(a, 6), dp(a, 12), dp(a, 6), dp(a, 10))
                isClickable = true
                setOnClickListener { tik(i, dlg) }
            }
            k.addView(
                yazi(a, ikon, 24f).apply { background = Tema.ikon(d(a), renk) },
                LinearLayout.LayoutParams(dp(a, 50), dp(a, 50))
            )
            k.addView(yazi(a, ad, 13f, kalin = true).apply { setPadding(0, dp(a, 6), 0, 0) })
            izgara.addView(k, GridLayout.LayoutParams().apply {
                width = dp(a, 112)
                height = ViewGroup.LayoutParams.WRAP_CONTENT
                setMargins(dp(a, 5), dp(a, 5), dp(a, 5), dp(a, 5))
            })
        }
        kutu.addView(izgara, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(a, 12); gravity = Gravity.CENTER_HORIZONTAL })
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dlg.setContentView(kutu)
        dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dlg.show()
        return dlg
    }

    // ---------------- sayac

    fun sayacMetni(): String? {
        if (Durum.sayacToplamSn == 0) return null
        val kalan = Durum.sayacKalanMs()
        if (kalan <= 0) return "⏰ Süre doldu"
        val sn = ((kalan + 999) / 1000).toInt()
        return String.format(Locale.US, "⏲️ %d:%02d", sn / 60, sn % 60)
    }

    fun sayacPenceresi(a: Activity) {
        val dakikalar = listOf(1, 2, 3, 5, 10, 15, 20, 30)
        val ogeler = ArrayList<Triple<String, String, Int>>()
        for (dk in dakikalar) ogeler.add(Triple("⏲️", "$dk dk", Renk.SARI))
        if (Durum.sayacToplamSn != 0) ogeler.add(Triple("⏹️", "Sayacı kapat", Renk.KIRMIZI))
        izgaraPenceresi(a, "Tahtada geri sayım", ogeler) { i, dlg ->
            dlg.dismiss()
            if (i < dakikalar.size) {
                if (!Durum.yayinda) {
                    Toast.makeText(a, "Önce yayını başlat", Toast.LENGTH_SHORT).show()
                } else {
                    Durum.sayacBaslat(dakikalar[i] * 60)
                    Toast.makeText(a, "⏲️ ${dakikalar[i]} dakika sayaç tahtada", Toast.LENGTH_SHORT).show()
                }
            } else {
                Durum.sayacIptal()
            }
        }
    }

    // ---------------- PDF

    /** Dersi PDF yapar, Indirilenler/TahtaYayin'a kaydeder ve paylasma menusunu acar. */
    fun pdfPaylas(a: Activity, sonra: (() -> Unit)? = null) {
        Toast.makeText(a, "📄 PDF hazırlanıyor…", Toast.LENGTH_SHORT).show()
        thread {
            try {
                Kayit.simdiKaydet()
                val pdf = PdfCikti.olustur()
                val ad = "Ders_" + SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date()) + ".pdf"
                File(DosyaSaglayici.klasor(a), ad).writeBytes(pdf)
                var kayitYeri = ""
                if (Build.VERSION.SDK_INT >= 29) {
                    try {
                        val cv = ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME, ad)
                            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/TahtaYayin")
                        }
                        val uri = a.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
                        if (uri != null) {
                            a.contentResolver.openOutputStream(uri)?.use { it.write(pdf) }
                            kayitYeri = "İndirilenler/TahtaYayin klasörüne kaydedildi"
                        }
                    } catch (_: Exception) {
                    }
                }
                a.runOnUiThread {
                    if (kayitYeri.isNotEmpty()) Toast.makeText(a, "✅ $kayitYeri", Toast.LENGTH_LONG).show()
                    val u = DosyaSaglayici.uri(ad)
                    val gonder = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, u)
                        putExtra(Intent.EXTRA_SUBJECT, ad)
                        clipData = ClipData.newRawUri(ad, u)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    try {
                        a.startActivity(Intent.createChooser(gonder, "Ders PDF'ini paylaş").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                    } catch (_: Exception) {
                    }
                    sonra?.invoke()
                }
            } catch (e: Throwable) {
                a.runOnUiThread { Toast.makeText(a, "PDF oluşturulamadı: ${e.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    fun gorunurMu(v: View) = v.visibility == View.VISIBLE
}
