package com.erkanoz.gezer.engel

import android.content.Context
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

/**
 * Reklam ve izleyici engelleyici: alan adı listesi (assets/engel.txt).
 * Bir istek, alan adı ya da üst alanlarından biri listedeyse ve SAYFANIN
 * KENDİ SİTESİNE ait değilse boş yanıtla kesilir. Sayfa daha az indirir,
 * daha hızlı açılır. Liste uygulamayla gelir; internetten bir şey indirilmez.
 */
class Engelleyici(ctx: Context) {
    private val alanlar: Set<String> = runCatching {
        ctx.assets.open("engel.txt").bufferedReader().useLines { satirlar ->
            satirlar.map { it.trim().lowercase() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toHashSet()
        }
    }.getOrDefault(emptySet())

    val sayi: Int get() = alanlar.size

    /** `host` ya da üst alanlarından biri listede mi. */
    fun engelliMi(host: String): Boolean {
        var h = host.lowercase().trimEnd('.')
        while (true) {
            if (h in alanlar) return true
            val nokta = h.indexOf('.')
            if (nokta < 0 || h.indexOf('.', nokta + 1) < 0) return false // en üst iki parçaya gelindi
            h = h.substring(nokta + 1)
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
}
