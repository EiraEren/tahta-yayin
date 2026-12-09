package com.eira.tahtayayin

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.Image
import android.media.ImageReader
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean

/** Belge kamerasi: tabletin kamerasi tahtaya canli yansir. */
class KameraActivity : Activity() {

    private lateinit var goruntu: ImageView
    private lateinit var durumYazi: TextView
    private lateinit var fenerBtn: TextView
    private lateinit var dondurBtn: TextView

    private var kamera: CameraDevice? = null
    private var oturum: CameraCaptureSession? = null
    private var okuyucu: ImageReader? = null
    private var isParcacigi: HandlerThread? = null
    private var arka: Handler? = null
    private val ui = Handler(Looper.getMainLooper())

    private var onKamera = false
    private var fener = false
    private var ekDonus = 0
    private var sensorYon = 90
    private var sonIslem = 0L
    private val gosteriliyor = AtomicBoolean(false)

    @Volatile private var sonJpeg: ByteArray? = null
    @Volatile private var sonW = 0
    @Volatile private var sonH = 0
    @Volatile private var ekranDerece = 0

    private val yog: Float get() = resources.displayMetrics.density
    private fun dp(v: Int) = (v * yog).toInt()

    private val yenileyici = object : Runnable {
        override fun run() {
            durumGuncelle()
            ui.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN)

        val kok = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        goruntu = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        kok.addView(goruntu, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val cubuk = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = Tema.kart(yog, 22)
            setPadding(dp(8), dp(10), dp(8), dp(10))
        }
        fun dugme(ikon: String, renk: Int, tik: () -> Unit) = TextView(this).apply {
            text = ikon
            textSize = 24f
            gravity = Gravity.CENTER
            background = Tema.ikon(yog, renk, 14)
            setOnClickListener { tik() }
        }
        fun ekle(v: View) = cubuk.addView(v, LinearLayout.LayoutParams(dp(56), dp(56)).apply { topMargin = dp(6) })
        ekle(dugme("🏠", Renk.MAVI) { finish() })
        ekle(dugme("📸", Renk.YESIL) { sayfayaEkle() })
        ekle(dugme("🔄", Renk.MOR) {
            ekDonus = (ekDonus + 90) % 360
            Toast.makeText(this, "Görüntü 90° döndürüldü", Toast.LENGTH_SHORT).show()
        })
        ekle(dugme("🔁", Renk.TURKUAZ) {
            onKamera = !onKamera
            kapat()
            ac()
        })
        fenerBtn = dugme("🔦", Renk.SOLUK) {
            fener = !fener
            fenerBtn.background = Tema.ikon(yog, if (fener) Renk.SARI else Renk.SOLUK, 14)
            tekrarla()
        }
        ekle(fenerBtn)
        dondurBtn = dugme("⏸️", Renk.SOLUK) {
            Durum.perdeDegistir("dondur")
            durumGuncelle()
        }
        ekle(dondurBtn)
        kok.addView(cubuk, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            leftMargin = dp(14)
        })

        durumYazi = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = Tema.ikon(yog, Renk.YESIL, 16)
        }
        kok.addView(durumYazi, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = dp(14)
            rightMargin = dp(14)
        })
        setContentView(kok)

        isParcacigi = HandlerThread("kamera").also { it.start() }
        arka = Handler(isParcacigi!!.looper)

        // yayin acik degilse tahta modunda baslat
        if (!Durum.yayinda) YayinServisi.cizimBaslat(this)
    }

    override fun onResume() {
        super.onResume()
        Durum.onPlanda.incrementAndGet()
        Durum.kameraAcik = true
        Durum.temizle()
        Durum.modDegistir("kamera")
        @Suppress("DEPRECATION")
        ekranDerece = when (windowManager.defaultDisplay.rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            ac()
        } else {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 11)
        }
        ui.post(yenileyici)
    }

    override fun onPause() {
        super.onPause()
        Durum.onPlanda.decrementAndGet()
        ui.removeCallbacks(yenileyici)
        kapat()
        Durum.kameraAcik = false
        if (Durum.mod == "kamera") Durum.modDegistir(Durum.anaMod)
    }

    override fun onDestroy() {
        super.onDestroy()
        isParcacigi?.quitSafely()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 11) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                ac()
            } else {
                Toast.makeText(this, "Kamera izni olmadan belge kamerası çalışmaz", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    // ---------------- kamera

    @SuppressLint("MissingPermission")
    private fun ac() {
        if (kamera != null) return
        val h = arka ?: return
        try {
            val cm = getSystemService(CAMERA_SERVICE) as CameraManager
            val istenen = if (onKamera) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            val id = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == istenen
            } ?: cm.cameraIdList.firstOrNull()
            if (id == null) {
                Toast.makeText(this, "Kamera bulunamadı", Toast.LENGTH_LONG).show()
                return
            }
            val ozellik = cm.getCameraCharacteristics(id)
            sensorYon = ozellik.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
            val harita = ozellik.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return
            val boyutlar = harita.getOutputSizes(ImageFormat.YUV_420_888) ?: return
            val secilen = boyutlar.filter { it.width <= 1920 && it.height <= 1080 }
                .minByOrNull { Math.abs(it.width * it.height - 1280 * 720) } ?: boyutlar[0]
            val r = ImageReader.newInstance(secilen.width, secilen.height, ImageFormat.YUV_420_888, 3)
            r.setOnImageAvailableListener({ kareGeldi(it) }, h)
            okuyucu = r
            cm.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(d: CameraDevice) {
                    kamera = d
                    oturumKur()
                }

                override fun onDisconnected(d: CameraDevice) {
                    d.close()
                    kamera = null
                }

                override fun onError(d: CameraDevice, error: Int) {
                    d.close()
                    kamera = null
                    ui.post { Toast.makeText(this@KameraActivity, "Kamera açılamadı ($error)", Toast.LENGTH_LONG).show() }
                }
            }, h)
        } catch (e: Exception) {
            Toast.makeText(this, "Kamera açılamadı: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun oturumKur() {
        val k = kamera ?: return
        val r = okuyucu ?: return
        try {
            k.createCaptureSession(listOf(r.surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(s: CameraCaptureSession) {
                    oturum = s
                    tekrarla()
                }

                override fun onConfigureFailed(s: CameraCaptureSession) {
                    ui.post { Toast.makeText(this@KameraActivity, "Kamera ayarlanamadı", Toast.LENGTH_LONG).show() }
                }
            }, arka)
        } catch (_: Exception) {
        }
    }

    private fun tekrarla() {
        val k = kamera ?: return
        val s = oturum ?: return
        val r = okuyucu ?: return
        try {
            val b = k.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            b.addTarget(r.surface)
            b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            b.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            b.set(CaptureRequest.FLASH_MODE, if (fener) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF)
            s.setRepeatingRequest(b.build(), null, arka)
        } catch (_: Exception) {
        }
    }

    private fun kapat() {
        try { oturum?.close() } catch (_: Exception) {}
        try { kamera?.close() } catch (_: Exception) {}
        try { okuyucu?.close() } catch (_: Exception) {}
        oturum = null
        kamera = null
        okuyucu = null
    }

    private fun donus(): Int {
        val temel = if (onKamera) (sensorYon + ekranDerece) % 360 else (sensorYon - ekranDerece + 360) % 360
        return (temel + ekDonus) % 360
    }

    private fun kareGeldi(r: ImageReader) {
        val img = try { r.acquireLatestImage() } catch (_: Exception) { null } ?: return
        try {
            val simdi = SystemClock.uptimeMillis()
            if (simdi - sonIslem < 1000L / minOf(Durum.fps, 30)) return
            sonIslem = simdi
            var w = img.width
            var h = img.height
            var nv = nv21(img)
            val d = donus()
            if (d != 0) {
                nv = dondur(nv, w, h, d)
                if (d == 90 || d == 270) {
                    val t = w; w = h; h = t
                }
            }
            val o = ByteArrayOutputStream(256 * 1024)
            YuvImage(nv, ImageFormat.NV21, w, h, null).compressToJpeg(Rect(0, 0, w, h), Durum.kalite, o)
            val jpeg = o.toByteArray()
            sonJpeg = jpeg
            sonW = w
            sonH = h
            Durum.kareKoy(jpeg)
            if (gosteriliyor.compareAndSet(false, true)) {
                val bmp = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
                ui.post {
                    goruntu.setImageBitmap(bmp)
                    gosteriliyor.set(false)
                }
            }
        } catch (_: Exception) {
        } finally {
            img.close()
        }
    }

    /** YUV_420_888 -> NV21 */
    private fun nv21(img: Image): ByteArray {
        val w = img.width
        val h = img.height
        val cikti = ByteArray(w * h * 3 / 2)
        val yP = img.planes[0]
        val yB = yP.buffer
        val yRs = yP.rowStride
        var p = 0
        if (yRs == w) {
            yB.position(0)
            yB.get(cikti, 0, w * h)
            p = w * h
        } else {
            for (satir in 0 until h) {
                yB.position(satir * yRs)
                yB.get(cikti, p, w)
                p += w
            }
        }
        val uP = img.planes[1]
        val vP = img.planes[2]
        val uB = uP.buffer
        val vB = vP.buffer
        val uRs = uP.rowStride
        val uPs = uP.pixelStride
        val vRs = vP.rowStride
        val vPs = vP.pixelStride
        for (satir in 0 until h / 2) {
            for (sut in 0 until w / 2) {
                cikti[p++] = vB.get(satir * vRs + sut * vPs)
                cikti[p++] = uB.get(satir * uRs + sut * uPs)
            }
        }
        return cikti
    }

    /** NV21 goruntuyu saat yonunde dondurur. */
    private fun dondur(d: ByteArray, w: Int, h: Int, aci: Int): ByteArray {
        val o = ByteArray(d.size)
        val fs = w * h
        when (aci) {
            90 -> {
                var i = 0
                for (x in 0 until w) for (y in h - 1 downTo 0) o[i++] = d[y * w + x]
                i = fs
                for (x in 0 until w step 2) for (y in h / 2 - 1 downTo 0) {
                    o[i++] = d[fs + y * w + x]
                    o[i++] = d[fs + y * w + x + 1]
                }
            }
            180 -> {
                for (j in 0 until fs) o[j] = d[fs - 1 - j]
                var i = fs
                var k = d.size - 2
                while (k >= fs) {
                    o[i++] = d[k]
                    o[i++] = d[k + 1]
                    k -= 2
                }
            }
            270 -> {
                var i = 0
                for (x in w - 1 downTo 0) for (y in 0 until h) o[i++] = d[y * w + x]
                i = fs
                for (x in w - 2 downTo 0 step 2) for (y in 0 until h / 2) {
                    o[i++] = d[fs + y * w + x]
                    o[i++] = d[fs + y * w + x + 1]
                }
            }
            else -> return d
        }
        return o
    }

    /** Anlik kareyi tahtaya yeni sayfa olarak koyar ve cizim ekranina gecer. */
    private fun sayfayaEkle() {
        val j = sonJpeg
        if (j == null || sonW == 0) {
            Toast.makeText(this, "Kamera henüz hazır değil", Toast.LENGTH_SHORT).show()
            return
        }
        Cizim.resimEkle(j, sonW, sonH, true)
        Toast.makeText(this, "📸 Fotoğraf yeni sayfaya eklendi, üstüne çizebilirsin", Toast.LENGTH_LONG).show()
        startActivity(Intent(this, CizimActivity::class.java))
        finish()
    }

    private fun durumGuncelle() {
        val sayac = Ortak.sayacMetni()
        val perde = when (Durum.perde) {
            "dondur" -> "⏸️ Donduruldu"
            "karart" -> "⬛ Karartıldı"
            else -> "📷 Kamera tahtada  👁 ${Durum.izleyici.get()}"
        }
        durumYazi.text = listOfNotNull(perde, sayac).joinToString("   ")
        durumYazi.background = Tema.ikon(yog, if (Durum.perde != "yok") Renk.SARI else Renk.YESIL, 16)
        dondurBtn.text = if (Durum.perde == "dondur") "▶️" else "⏸️"
        dondurBtn.background = Tema.ikon(yog, if (Durum.perde == "dondur") Renk.SARI else Renk.SOLUK, 14)
    }
}
