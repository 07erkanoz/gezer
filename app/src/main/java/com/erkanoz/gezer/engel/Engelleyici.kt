package com.erkanoz.gezer.engel

import android.content.Context
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Reklam ve izleyici engelleyici: alan adı listeleri (assets/engel.txt — Gezer'in kendi
 * listesi — ve assets/engel-genis.txt — HaGeZi Multi LIGHT, ~88 bin alan).
 * Bir istek, alan adı ya da üst alanlarından biri listedeyse ve SAYFANIN
 * KENDİ SİTESİNE ait değilse boş yanıtla kesilir. Sayfa daha az indirir,
 * daha hızlı açılır. Liste uygulamayla gelir; internetten bir şey indirilmez.
 *
 * Bellek: alan adları metin olarak değil, 64 bit özetleri sıralı bir dizide tutulur
 * (~700 KB; HashSet<String> ~9 MB tutardı). Arama ikili aramayla, nesne üretmeden.
 * Liste arka planda yüklenir; yüklenmeden gelen istek (zaten arka plan iş parçacığında)
 * kısa bir süre bekler.
 */
class Engelleyici(ctx: Context) {
    @Volatile private var ozetler = LongArray(0)
    private val hazir = CountDownLatch(1)

    /** Listedeki alan adı sayısı (yüklenmediyse 0). */
    @Volatile var sayi: Int = 0
        private set

    init {
        val uyg = ctx.applicationContext
        Thread({
            runCatching {
                var dizi = LongArray(100_000)
                var n = 0
                for (dosya in listOf("engel.txt", "engel-genis.txt")) {
                    runCatching {
                        uyg.assets.open(dosya).bufferedReader().useLines { satirlar ->
                            for (ham in satirlar) {
                                val a = ham.trim()
                                if (a.isEmpty() || a[0] == '#') continue
                                if (n == dizi.size) dizi = dizi.copyOf(n * 2)
                                dizi[n++] = ozet(a.lowercase(), 0)
                            }
                        }
                    }
                }
                dizi = dizi.copyOf(n)
                dizi.sort()
                // Tekrarları at (iki listede ortak olanlar).
                var t = 0
                for (i in 0 until n) if (t == 0 || dizi[t - 1] != dizi[i]) dizi[t++] = dizi[i]
                ozetler = if (t == n) dizi else dizi.copyOf(t)
                sayi = t
            }
            hazir.countDown()
        }, "GezerEngel").apply { priority = Thread.NORM_PRIORITY - 1 }.start()
    }

    /** `host` ya da üst alanlarından biri listede mi. Ana iş parçacığından çağrılmamalı (ilk yüklemede bekler). */
    fun engelliMi(host: String): Boolean {
        if (hazir.count > 0L) hazir.await(3, TimeUnit.SECONDS)
        val d = ozetler
        if (d.isEmpty()) return false
        val h = host.lowercase().trimEnd('.')
        var bas = 0
        while (true) {
            if (d.binarySearch(ozet(h, bas)) >= 0) return true
            val nokta = h.indexOf('.', bas)
            if (nokta < 0 || h.indexOf('.', nokta + 1) < 0) return false // en üst iki parçaya gelindi
            bas = nokta + 1
        }
    }

    /** Sayfanın sitesiyle aynı kayıtlı alan mı (ör. www.x.com ile cdn.x.com). Kaba ama güvenli tarafta. */
    fun ayniSite(a: String, b: String): Boolean = kok(a) == kok(b)

    private fun kok(h: String): String {
        val p = h.lowercase().trimEnd('.').split('.')
        if (p.size <= 2) return p.joinToString(".")
        // com.tr, gov.tr, co.uk gibi iki parçalı uzantılar.
        val ikili = p[p.size - 2] in setOf("com", "gov", "org", "net", "edu", "co", "gen", "av", "bel", "k12", "web", "ac")
        return p.takeLast(if (ikili) 3 else 2).joinToString(".")
    }

    fun bosYanit() = WebResourceResponse("text/plain", "utf-8", 204, "Engellendi",
        mapOf("Access-Control-Allow-Origin" to "*"), ByteArrayInputStream(ByteArray(0)))

    private companion object {
        /** FNV-1a 64: `m`in `bas`tan sonuna kadarki kısmının özeti (alt dizi kopyalamadan). */
        fun ozet(m: String, bas: Int): Long {
            var h = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
            for (i in bas until m.length) {
                h = h xor m[i].code.toLong()
                h *= 0x100000001b3L
            }
            return h
        }
    }
}
