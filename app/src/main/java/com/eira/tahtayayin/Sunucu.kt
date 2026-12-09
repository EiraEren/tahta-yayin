package com.eira.tahtayayin

import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Tabletin icinde calisan kucuk web sunucusu. Internet gerekmez. */
class Sunucu {
    private var soket: ServerSocket? = null
    private val havuz: ExecutorService = Executors.newCachedThreadPool()

    /** Once 80 (adres kisa olsun diye), olmazsa diger portlari dener. */
    fun baslat(): Int {
        for (p in intArrayOf(80, 8080, 8888, 9090)) {
            try {
                val s = ServerSocket()
                s.reuseAddress = true
                s.bind(InetSocketAddress(p))
                soket = s
                Durum.port = p
                thread(isDaemon = true, name = "sunucu") { dinle(s) }
                return p
            } catch (_: Exception) {
            }
        }
        throw IOException("Sunucu portu açılamadı")
    }

    fun durdur() {
        try {
            soket?.close()
        } catch (_: Exception) {
        }
        havuz.shutdownNow()
    }

    private fun dinle(s: ServerSocket) {
        while (!s.isClosed) {
            try {
                val c = s.accept()
                havuz.execute { istemci(c) }
            } catch (_: Exception) {
                if (s.isClosed) break
            }
        }
    }

    private fun istemci(c: Socket) {
        try {
            c.use { sock ->
                sock.tcpNoDelay = true
                sock.soTimeout = 10000
                val giris = BufferedReader(InputStreamReader(sock.getInputStream()))
                val ilk = giris.readLine() ?: return
                while (true) {
                    val satir = giris.readLine() ?: break
                    if (satir.isEmpty()) break
                }
                sock.soTimeout = 0
                val yol = ilk.split(" ").getOrNull(1)?.substringBefore("?") ?: "/"
                val cikis = BufferedOutputStream(sock.getOutputStream(), 64 * 1024)
                when (yol) {
                    "/", "/index.html" -> yanit(cikis, "200 OK", "text/html; charset=utf-8", Sayfa.HTML.toByteArray())
                    "/stream" -> akis(cikis)
                    "/olay" -> olaylar(cikis)
                    "/kare.jpg" -> {
                        val k = Durum.sonKare()
                        if (k != null) yanit(cikis, "200 OK", "image/jpeg", k)
                        else yanit(cikis, "503 Service Unavailable", "text/plain", "yok".toByteArray())
                    }
                    "/durum" -> yanit(
                        cikis, "200 OK", "application/json",
                        "{\"uygulama\":\"tahtayayin\",\"yayinda\":${Durum.yayinda},\"mod\":\"${Durum.mod}\",\"perde\":\"${Durum.perde}\",\"izleyici\":${Durum.izleyici.get()}}".toByteArray()
                    )
                    "/favicon.ico" -> yanit(cikis, "204 No Content", "text/plain", ByteArray(0))
                    "/ders.pdf" -> {
                        val pdf = try { PdfCikti.olustur() } catch (_: Throwable) { null }
                        if (pdf != null) yanit(
                            cikis, "200 OK", "application/pdf", pdf,
                            "Content-Disposition: attachment; filename=\"ders.pdf\"\r\n"
                        ) else yanit(cikis, "500 Internal Server Error", "text/plain", "PDF olusturulamadi".toByteArray())
                    }
                    else -> {
                        val r = if (yol.startsWith("/resim/")) yol.removePrefix("/resim/").toIntOrNull()?.let { Cizim.resimBul(it) } else null
                        if (r != null) yanit(cikis, "200 OK", "image/jpeg", r.jpeg, "Cache-Control: max-age=86400\r\n")
                        else yanit(cikis, "404 Not Found", "text/plain", "Bulunamadi".toByteArray())
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun yanit(o: OutputStream, kod: String, tur: String, govde: ByteArray, ekBaslik: String = "") {
        val onbellek = if (ekBaslik.contains("Cache-Control")) "" else "Cache-Control: no-store\r\n"
        o.write(
            ("HTTP/1.1 $kod\r\nContent-Type: $tur\r\nContent-Length: ${govde.size}\r\n" + onbellek + ekBaslik +
                "Access-Control-Allow-Origin: *\r\nConnection: close\r\n\r\n").toByteArray()
        )
        o.write(govde)
        o.flush()
    }

    /** Tahta modu: cizim olaylarini canli (Server-Sent Events) gonderir. */
    private fun olaylar(o: OutputStream) {
        val q = Cizim.abone()
        Durum.izleyici.incrementAndGet()
        try {
            o.write(
                ("HTTP/1.1 200 OK\r\nContent-Type: text/event-stream; charset=utf-8\r\n" +
                    "Cache-Control: no-cache\r\nAccess-Control-Allow-Origin: *\r\n" +
                    "Connection: keep-alive\r\n\r\nretry: 1000\n\n").toByteArray()
            )
            o.flush()
            while (Durum.yayinda) {
                val ilk = q.poll(10, TimeUnit.SECONDS)
                if (ilk == null) {
                    o.write(": ping\n\n".toByteArray())
                    o.flush()
                    continue
                }
                val sb = StringBuilder(256)
                sb.append("data: ").append(ilk).append("\n\n")
                while (true) {
                    val sonraki = q.poll() ?: break
                    sb.append("data: ").append(sonraki).append("\n\n")
                }
                o.write(sb.toString().toByteArray(Charsets.UTF_8))
                o.flush()
            }
        } catch (_: Exception) {
        } finally {
            Cizim.ayril(q)
            Durum.izleyici.decrementAndGet()
        }
    }

    /** MJPEG akisi: her yeni kare ayri bir JPEG olarak gonderilir. */
    private fun akis(o: OutputStream) {
        try {
            o.write(
                ("HTTP/1.1 200 OK\r\nContent-Type: multipart/x-mixed-replace; boundary=kare\r\n" +
                    "Cache-Control: no-cache, no-store, must-revalidate\r\nPragma: no-cache\r\n" +
                    "Access-Control-Allow-Origin: *\r\nConnection: close\r\n\r\n--kare\r\n").toByteArray()
            )
            o.flush()
            var son = -1L
            var donukGonderildi = 0L
            while (Durum.yayinda) {
                if (Durum.perde == "dondur") {
                    // donmus goruntu: yeni kare gonderme, ara ara ayni kareyi tekrarla
                    val dk = Durum.donukKare
                    val simdi = System.currentTimeMillis()
                    if (dk != null && simdi - donukGonderildi > 1500) {
                        o.write("Content-Type: image/jpeg\r\nContent-Length: ${dk.size}\r\n\r\n".toByteArray())
                        o.write(dk)
                        o.write("\r\n--kare\r\n".toByteArray())
                        o.flush()
                        donukGonderildi = simdi
                    }
                    Thread.sleep(200)
                    continue
                }
                donukGonderildi = 0L
                val r = Durum.kareBekle(son, 1500)
                val veri: ByteArray
                if (r != null) {
                    son = r.first
                    veri = r.second
                } else {
                    // ekran degismiyorsa baglanti canli kalsin diye son kareyi tekrar gonder
                    veri = Durum.sonKare() ?: continue
                }
                o.write("Content-Type: image/jpeg\r\nContent-Length: ${veri.size}\r\n\r\n".toByteArray())
                o.write(veri)
                // sinir satirini hemen yaz ki Chrome kareyi beklemeden gostersin
                o.write("\r\n--kare\r\n".toByteArray())
                o.flush()
            }
        } catch (_: Exception) {
        }
    }
}
