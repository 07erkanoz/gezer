package com.erkanoz.gezer.ikon

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.erkanoz.gezer.sekme.alanAdi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sitelerin kendi simgeleri (favicon / apple-touch-icon). Alan adı başına bir PNG,
 * uygulamanın klasöründe. Simge doğrudan sitenin kendisinden indirilir; Google'ın
 * favicon servisi gibi üçüncü bir yere hangi sitelerin açıldığı bildirilmez.
 */
class Ikonlar(ctx: Context) {
    private val klasor = File(ctx.filesDir, "ikonlar").apply { mkdirs() }
    private val bellek = mutableStateMapOf<String, ImageBitmap>()
    private val boyut = HashMap<String, Int>()
    private val denendi = HashSet<String>()
    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    companion object {
        private const val YETERLI = 96
        private const val EN_BUYUK = 192
        private const val SINIR = 512 * 1024
        /**
         * Yalnız SVG simgesi olan siteler (Android SVG çözemez): simgeyi sayfanın
         * içinde 192 px tuvale çizip PNG olarak `window.__gezerIkon`a koyar.
         * Başka kökenden gelen SVG tuvali kirletir; o zaman sessizce vazgeçer.
         */
        const val SVG_BETIK = "(function(){var l=document.querySelector('link[rel~=\"icon\"][type=\"image/svg+xml\"],link[rel~=\"icon\"][href*=\".svg\"]');" +
            "if(!l)return 0;var i=new Image();i.onload=function(){try{var c=document.createElement('canvas');c.width=c.height=192;" +
            "c.getContext('2d').drawImage(i,0,0,192,192);window.__gezerIkon=c.toDataURL('image/png');}catch(e){}};i.src=l.href;return 1;})()"

        /** Sayfadaki simge bağlantıları, büyükten küçüğe. */
        const val BETIK = "(function(){var l=[];document.querySelectorAll('link[rel]').forEach(function(e){" +
            "var r=(e.getAttribute('rel')||'').toLowerCase();if(r.indexOf('icon')<0||!e.href)return;" +
            "var s=0;(e.getAttribute('sizes')||'').split(/\\s+/).forEach(function(x){var n=parseInt(x);if(n>s)s=n;});" +
            "if(!s&&r.indexOf('apple-touch')>=0)s=180;if(/\\.svg(\\?|$)/i.test(e.href))s=-1;l.push([s,e.href]);});" +
            "l.sort(function(a,b){return b[0]-a[0];});return l.map(function(x){return x[1];});})()"
    }

    private fun dosya(alan: String) = File(klasor, alan.replace(Regex("[^a-zA-Z0-9.-]"), "_") + ".png")

    /** Simge (yoksa null). İlk istekte diskten okunur. */
    fun ikon(adres: String): ImageBitmap? {
        val alan = alanAdi(adres).ifBlank { return null }
        bellek[alan]?.let { return it }
        val f = dosya(alan)
        if (!f.exists()) return null
        val b = runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull() ?: return null
        boyut[alan] = b.width
        return b.asImageBitmap().also { bellek[alan] = it }
    }

    /** Kısayol simgesi için diskteki PNG (Android Bitmap). */
    fun ikonBitmap(adres: String): Bitmap? {
        val alan = alanAdi(adres).ifBlank { return null }
        val f = dosya(alan)
        return if (f.exists()) runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull() else null
    }

    private fun yeterli(alan: String): Boolean {
        if (alan !in boyut) ikon("https://$alan/")
        return (boyut[alan] ?: 0) >= YETERLI
    }

    /** SVG'den çizilmiş simge (data:image/png;base64,...). */
    fun svgden(adres: String, veri: String) {
        val alan = alanAdi(adres).ifBlank { return }
        if ((boyut[alan] ?: 0) >= EN_BUYUK) return
        val b = runCatching {
            val bayt = android.util.Base64.decode(veri.substringAfter("base64,"), android.util.Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bayt, 0, bayt.size)
        }.getOrNull() ?: return
        if (b.width > (boyut[alan] ?: 0)) kaydet(alan, b)
    }

    /** Bu site için daha iyi simge aranmalı mı (SVG denemesi için). */
    fun eksik(adres: String): Boolean {
        val alan = alanAdi(adres).ifBlank { return false }
        return !yeterli(alan)
    }

    /** WebView'in verdiği simge: daha iyisi yoksa geçici olarak kullanılır. */
    fun webViewIkonu(adres: String, b: Bitmap) {
        val alan = alanAdi(adres).ifBlank { return }
        if ((boyut[alan] ?: 0) >= b.width || yeterli(alan)) return
        kaydet(alan, b)
    }

    /** Sayfa yüklendi: sayfanın bildirdiği simgelerden en iyisini indir (gerekirse). */
    fun sayfadan(adres: String, adaylar: List<String>) {
        val alan = alanAdi(adres).ifBlank { return }
        if (yeterli(alan) || !denendi.add(alan)) return
        kapsam.launch { indir(alan, adaylar + varsayilanlar(adres)) }
    }

    /** Hiç açılmamış site (ör. yeni kısayol): ana sayfadaki simge bağlantılarına bakılır. */
    fun siteIcin(adres: String) {
        val alan = alanAdi(adres).ifBlank { return }
        if (!adres.startsWith("http") || yeterli(alan) || !denendi.add(alan)) return
        kapsam.launch {
            val adaylar = withContext(Dispatchers.IO) { runCatching { htmlSimgeleri(adres) }.getOrDefault(emptyList()) }
            indir(alan, adaylar + varsayilanlar(adres))
        }
    }

    private fun varsayilanlar(adres: String): List<String> {
        val u = Uri.parse(adres)
        val kok = "${u.scheme}://${u.authority}"
        return listOf("$kok/apple-touch-icon.png", "$kok/favicon.ico")
    }

    private suspend fun indir(alan: String, adaylar: List<String>) {
        val en = withContext(Dispatchers.IO) {
            var enIyi: Bitmap? = null
            for (a in adaylar.distinct().filter { it.startsWith("http") }.take(6)) {
                val b = runCatching { getir(a)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } }.getOrNull() ?: continue
                if (b.width < 16) continue
                if (enIyi == null || b.width > enIyi.width) enIyi = b
                if (b.width >= YETERLI) break
            }
            enIyi
        } ?: return
        if (en.width > (boyut[alan] ?: 0)) kaydet(alan, en)
    }

    private fun kaydet(alan: String, b: Bitmap) {
        val kare = if (b.width > EN_BUYUK) Bitmap.createScaledBitmap(b, EN_BUYUK, EN_BUYUK * b.height / b.width.coerceAtLeast(1), true) else b
        boyut[alan] = kare.width
        bellek[alan] = kare.asImageBitmap()
        kapsam.launch(Dispatchers.IO) { runCatching { dosya(alan).outputStream().use { kare.compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    }

    private fun getir(adres: String, sinir: Int = SINIR): ByteArray? {
        val c = URL(adres).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 8000; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36")
        return try {
            if (c.responseCode !in 200..299) return null
            c.inputStream.use { g ->
                val cikti = java.io.ByteArrayOutputStream()
                val tampon = ByteArray(16 * 1024)
                while (true) {
                    val n = g.read(tampon); if (n < 0) break
                    cikti.write(tampon, 0, n)
                    if (cikti.size() > sinir) return null
                }
                cikti.toByteArray()
            }
        } finally { c.disconnect() }
    }

    /** Ana sayfanın <head>'indeki simge bağlantıları, büyükten küçüğe (SVG hariç). */
    private fun htmlSimgeleri(adres: String): List<String> {
        val html = getir(adres, 400 * 1024)?.toString(Charsets.UTF_8) ?: return emptyList()
        val taban = URL(adres)
        return Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html).mapNotNull { m ->
            val t = m.value
            fun oz(ad: String) = Regex("$ad\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(t)?.groupValues?.get(1)
            val rel = oz("rel")?.lowercase() ?: return@mapNotNull null
            if (!rel.contains("icon")) return@mapNotNull null
            val href = oz("href")?.replace("&amp;", "&")?.takeIf { it.isNotBlank() && !it.contains(".svg") } ?: return@mapNotNull null
            val s = oz("sizes")?.split(Regex("\\s+"))?.mapNotNull { it.substringBefore('x').toIntOrNull() }?.maxOrNull()
                ?: if (rel.contains("apple-touch")) 180 else 0
            s to runCatching { URL(taban, href).toString() }.getOrNull()
        }.filter { it.second != null }.sortedByDescending { it.first }.map { it.second!! }.toList()
    }
}
