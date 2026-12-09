package com.eira.tahtayayin

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Display
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/** Ekrani yakalar, JPEG'e cevirir ve sunucuya verir. */
class YayinServisi : Service() {

    companion object {
        const val DURDUR = "com.eira.tahtayayin.DURDUR"
        const val DONDUR = "com.eira.tahtayayin.DONDUR"
        const val KARART = "com.eira.tahtayayin.KARART"
        private const val KANAL = "yayin"

        /** Tahta modu: ekran yakalama yok, sadece sunucu ve canli cizim. */
        fun cizimBaslat(ctx: android.content.Context) {
            ctx.startForegroundService(
                Intent(ctx, YayinServisi::class.java).putExtra("mod", "cizim")
            )
        }
    }

    private var mod = "ekran"
    private val anaIs = Handler(Looper.getMainLooper())
    private var bosSn = 0

    /** Kimse izlemiyor ve uygulama acik degilse belli sure sonra her seyi kapatir. */
    private val bekci = object : Runnable {
        override fun run() {
            val limit = Ayarlar.otoKapanmaSn
            if (limit > 0 && Durum.izleyici.get() == 0 && Durum.onPlanda.get() == 0) bosSn += 5 else bosSn = 0
            if (limit > 0 && bosSn >= limit) {
                Durum.hata = "⏱ ${Ayarlar.otoAdi()} kullanılmadığı için yayın ve Wi-Fi kapatıldı"
                stopSelf()
                return
            }
            anaIs.postDelayed(this, 5000)
        }
    }

    /** Uygulama son uygulamalardan kaydirilip kapatilinca her seyi kapat. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        stopSelf()
    }

    private var projeksiyon: MediaProjection? = null
    private var projeksiyonGeriCagri: MediaProjection.Callback? = null
    private var sanalEkran: VirtualDisplay? = null
    private var okuyucu: ImageReader? = null
    private var sunucu: Sunucu? = null
    private var isParcacigi: HandlerThread? = null
    private var isleyici: Handler? = null

    private var gen = 0
    private var yuk = 0
    private var dpi = 0
    private var sonKodlama = 0L
    private var bekleyenVar = false
    private var tampon: Bitmap? = null
    private var kopyaTampon: ByteBuffer? = null
    private val cikti = ByteArrayOutputStream(512 * 1024)

    private val isleGorevi = Runnable {
        bekleyenVar = false
        isle()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            DURDUR -> {
                stopSelf()
                return START_NOT_STICKY
            }
            DONDUR -> {
                Durum.perdeDegistir("dondur")
                return START_NOT_STICKY
            }
            KARART -> {
                Durum.perdeDegistir("karart")
                return START_NOT_STICKY
            }
        }
        if (sunucu != null) return START_NOT_STICKY
        mod = intent?.getStringExtra("mod") ?: "ekran"

        kanalOlustur()
        val bildirim = bildirimOlustur()
        if (mod == "cizim") {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(1, bildirim, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(1, bildirim)
            }
            try {
                sunucu = Sunucu().also { it.baslat() }
                Durum.mod = if (Durum.kameraAcik) "kamera" else "cizim"
                Durum.anaMod = "cizim"
                Durum.perde = "yok"
                Durum.servis = this
                Durum.yayinda = true
                anaIs.postDelayed(bekci, 5000)
            } catch (e: Exception) {
                Durum.hata = "Yayın başlatılamadı: ${e.message}"
                stopSelf()
            }
            return START_NOT_STICKY
        }
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, bildirim, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(1, bildirim)
        }

        val kod = intent?.getIntExtra("kod", 0) ?: 0
        val veri: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra("veri", Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra("veri")
        }
        if (veri == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            val ip = HandlerThread("kodlayici").also { it.start() }
            isParcacigi = ip
            val h = Handler(ip.looper)
            isleyici = h

            val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val p = mpm.getMediaProjection(kod, veri)
            if (p == null) {
                stopSelf()
                return START_NOT_STICKY
            }
            projeksiyon = p
            val gc = object : MediaProjection.Callback() {
                override fun onStop() {
                    Handler(Looper.getMainLooper()).post { stopSelf() }
                }
            }
            projeksiyonGeriCagri = gc
            p.registerCallback(gc, h)

            boyutHesapla()
            val r = yeniOkuyucu()
            okuyucu = r
            sanalEkran = p.createVirtualDisplay(
                "TahtaYayin", gen, yuk, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                r.surface, null, h
            )

            sunucu = Sunucu().also { it.baslat() }
            Durum.mod = "ekran"
            Durum.anaMod = "ekran"
            Durum.perde = "yok"
            Durum.servis = this
            Durum.yayinda = true
            anaIs.postDelayed(bekci, 5000)
        } catch (e: Exception) {
            Durum.hata = "Yayın başlatılamadı: ${e.message}"
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // tablet dondugunde goruntuyu yeni yone gore yeniden boyutla
        isleyici?.postDelayed({ yenidenBoyutlaHemen() }, 400)
    }

    /** Kalite degisince ekrandan cagrilir. */
    fun yenidenBoyutla() {
        isleyici?.post { yenidenBoyutlaHemen() }
    }

    private fun yenidenBoyutlaHemen() {
        val ekran = sanalEkran ?: return
        val eskiG = gen
        val eskiY = yuk
        boyutHesapla()
        if (gen == eskiG && yuk == eskiY) return
        val yeni = yeniOkuyucu()
        ekran.resize(gen, yuk, dpi)
        ekran.surface = yeni.surface
        okuyucu?.close()
        okuyucu = yeni
    }

    private fun boyutHesapla() {
        val dm = DisplayMetrics()
        val dmy = getSystemService(DISPLAY_SERVICE) as DisplayManager
        @Suppress("DEPRECATION")
        dmy.getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(dm)
        val w = dm.widthPixels
        val hh = dm.heightPixels
        val uzun = maxOf(w, hh)
        val oran = if (uzun > Durum.maxKenar) Durum.maxKenar.toFloat() / uzun else 1f
        gen = ((w * oran).toInt() / 2) * 2
        yuk = ((hh * oran).toInt() / 2) * 2
        dpi = (dm.densityDpi * oran).toInt().coerceAtLeast(120)
        Durum.kareBoyut = "${gen}×${yuk}"
    }

    private fun yeniOkuyucu(): ImageReader {
        val r = ImageReader.newInstance(gen, yuk, PixelFormat.RGBA_8888, 2)
        r.setOnImageAvailableListener({ goruntuGeldi() }, isleyici)
        return r
    }

    /** Kare hizini sinirlar ama son kareyi asla kacirmaz. */
    private fun goruntuGeldi() {
        val h = isleyici ?: return
        val aralik = if (Durum.izleyici.get() > 0) 1000L / Durum.fps.coerceAtLeast(1) else 1000L
        val gecen = SystemClock.uptimeMillis() - sonKodlama
        if (gecen >= aralik) {
            h.removeCallbacks(isleGorevi)
            bekleyenVar = false
            isle()
        } else if (!bekleyenVar) {
            bekleyenVar = true
            h.postDelayed(isleGorevi, aralik - gecen)
        }
    }

    private fun isle() {
        val r = okuyucu ?: return
        val img = try {
            r.acquireLatestImage()
        } catch (_: Exception) {
            null
        } ?: return
        try {
            sonKodlama = SystemClock.uptimeMillis()
            val duzlem = img.planes[0]
            val pikselAdim = duzlem.pixelStride
            val satirAdim = duzlem.rowStride
            val genislik = img.width
            val yukseklik = img.height
            val tamponGen = satirAdim / pikselAdim

            var b = tampon
            if (b == null || b.width != tamponGen || b.height != yukseklik) {
                b?.recycle()
                b = Bitmap.createBitmap(tamponGen, yukseklik, Bitmap.Config.ARGB_8888)
                tampon = b
            }
            val kaynak = duzlem.buffer
            kaynak.rewind()
            val gereken = tamponGen * yukseklik * 4
            if (kaynak.remaining() >= gereken) {
                b!!.copyPixelsFromBuffer(kaynak)
            } else {
                // bazi cihazlarda son satirda dolgu eksik oluyor
                var kt = kopyaTampon
                if (kt == null || kt.capacity() < gereken) {
                    kt = ByteBuffer.allocateDirect(gereken)
                    kopyaTampon = kt
                }
                kt!!.clear()
                kt.put(kaynak)
                while (kt.position() < gereken) kt.put(0.toByte())
                kt.rewind()
                b!!.copyPixelsFromBuffer(kt)
            }

            val son = if (tamponGen != genislik) Bitmap.createBitmap(b, 0, 0, genislik, yukseklik) else b
            cikti.reset()
            son.compress(Bitmap.CompressFormat.JPEG, Durum.kalite, cikti)
            if (son !== b) son.recycle()
            Durum.kareKoy(cikti.toByteArray())
        } catch (_: Exception) {
        } finally {
            img.close()
        }
    }

    override fun onDestroy() {
        anaIs.removeCallbacks(bekci)
        Durum.perde = "yok"
        Durum.sayacIptal()
        Durum.yayinda = false
        Durum.servis = null
        Durum.temizle()
        try { sunucu?.durdur() } catch (_: Exception) {}
        try { sanalEkran?.release() } catch (_: Exception) {}
        try { okuyucu?.close() } catch (_: Exception) {}
        try {
            projeksiyonGeriCagri?.let { projeksiyon?.unregisterCallback(it) }
            projeksiyon?.stop()
        } catch (_: Exception) {}
        projeksiyon = null
        isParcacigi?.quitSafely()
        WifiAg.kapat()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun kanalOlustur() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(KANAL, "Yayın", NotificationManager.IMPORTANCE_LOW)
        )
    }

    fun bildirimGuncelle() {
        try {
            getSystemService(NotificationManager::class.java).notify(1, bildirimOlustur())
        } catch (_: Exception) {
        }
    }

    private fun bildirimOlustur(): Notification {
        val hedef = if (mod == "cizim") CizimActivity::class.java else MainActivity::class.java
        val ac = PendingIntent.getActivity(
            this, 0, Intent(this, hedef),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        fun eylem(no: Int, ad: String, islem: String) = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_bildirim), ad,
            PendingIntent.getService(
                this, no, Intent(this, YayinServisi::class.java).setAction(islem),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        ).build()
        val metin = when (Durum.perde) {
            "dondur" -> "⏸️ Tahtadaki görüntü donduruldu"
            "karart" -> "⬛ Tahta karartıldı"
            else -> if (mod == "cizim") "Tahta modu: çizimin tahtaya gidiyor" else "Ekranın tahtaya yansıtılıyor"
        }
        return Notification.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle("Tahta Yayın açık")
            .setContentText(metin)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(ac)
            .addAction(eylem(2, if (Durum.perde == "dondur") "▶️ Devam" else "⏸️ Dondur", DONDUR))
            .addAction(eylem(3, if (Durum.perde == "karart") "▶️ Göster" else "⬛ Karart", KARART))
            .addAction(eylem(1, "■ Durdur", DURDUR))
            .build()
    }

}
