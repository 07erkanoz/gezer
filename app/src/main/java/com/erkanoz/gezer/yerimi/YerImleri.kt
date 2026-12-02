package com.erkanoz.gezer.yerimi

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class YerImi(val baslik: String, val adres: String, val klasor: String = "")

/**
 * Yer imleri (sık kullanılanlar) ve Chrome'dan aktarım.
 *
 * Chrome masaüstü yer imlerini "Yer işaretlerini dışa aktar" ile
 * `bookmarks_*.html` (Netscape biçimi) olarak verir; Chrome'un Android sürümü
 * dışa aktaramaz ama yer imleri hesapla eşitlendiği için bilgisayardaki
 * dosya aynıdır. Edge, Firefox, Samsung Internet ve Opera da bu biçimi verir.
 */
class YerImleri(ctx: Context) {
    private val dosya = File(ctx.filesDir, "yerimleri.json")
    val liste = mutableStateListOf<YerImi>()

    init {
        runCatching {
            val d = JSONArray(dosya.readText())
            for (i in 0 until d.length()) {
                val o = d.getJSONObject(i)
                liste.add(YerImi(o.getString("baslik"), o.getString("adres"), o.optString("klasor")))
            }
        }
        // İlk açılışta (güncellemeyle gelenlere de bir kez) hazır kısayollar.
        val t = ctx.getSharedPreferences("gezer", Context.MODE_PRIVATE)
        if (!t.getBoolean("hazirKisayollar1", false)) {
            HAZIR.reversed().forEach { (b, a) -> if (!kayitli(a)) liste.add(0, YerImi(b, a)) }
            yaz()
            t.edit().putBoolean("hazirKisayollar1", true).apply()
        }
    }

    companion object {
        val HAZIR = listOf("LifeOS" to "https://lifeos.com.tr/", "Kira Tahsil" to "https://kiratahsil.com/")
    }

    /** Kısayolu düzenle: ad ve adres değişebilir, yeri aynı kalır. */
    fun duzenle(eskiAdres: String, baslik: String, adres: String) {
        val i = liste.indexOfFirst { it.adres == eskiAdres }
        if (i < 0 || !adres.startsWith("http")) return
        if (adres != eskiAdres && kayitli(adres)) return
        liste[i] = liste[i].copy(baslik = baslik.ifBlank { adres }, adres = adres)
        yaz()
    }

    fun kayitli(adres: String) = liste.any { it.adres == adres }

    fun ekle(baslik: String, adres: String) {
        if (kayitli(adres) || !adres.startsWith("http")) return
        liste.add(0, YerImi(baslik.ifBlank { adres }, adres))
        yaz()
    }

    fun cikar(adres: String) { liste.removeAll { it.adres == adres }; yaz() }

    /** Döner: kaç yeni yer imi eklendi. */
    fun aktar(html: String): Int {
        val mevcut = liste.map { it.adres }.toMutableSet()
        val yeni = NetscapeYerImleri.coz(html).filter { mevcut.add(it.adres) }
        liste.addAll(yeni)
        yaz()
        return yeni.size
    }

    private fun yaz() {
        val d = JSONArray()
        liste.forEach { d.put(JSONObject().put("baslik", it.baslik).put("adres", it.adres).put("klasor", it.klasor)) }
        runCatching { dosya.writeText(d.toString()) }
    }
}

/** Netscape yer imi dosyası çözücüsü. Saf Kotlin: JVM testi var. */
object NetscapeYerImleri {
    private val belirtec = Regex(
        "<H3[^>]*>(.*?)</H3>|<A\\s[^>]*?HREF=\"([^\"]*)\"[^>]*>(.*?)</A>|</DL>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    fun coz(html: String): List<YerImi> {
        val sonuc = mutableListOf<YerImi>()
        val klasorler = ArrayDeque<String>()
        for (m in belirtec.findAll(html)) {
            val h3 = m.groups[1]
            val href = m.groups[2]
            when {
                h3 != null -> klasorler.addLast(varlik(h3.value).trim())
                href != null -> {
                    val adres = varlik(href.value).trim()
                    if (!adres.startsWith("http://") && !adres.startsWith("https://")) continue
                    val baslik = varlik(m.groups[3]?.value.orEmpty()).replace(Regex("<[^>]+>"), "").trim()
                    sonuc.add(YerImi(baslik.ifBlank { adres }, adres, klasorler.joinToString(" / ")))
                }
                else -> klasorler.removeLastOrNull()
            }
        }
        return sonuc
    }

    private fun varlik(s: String) = s
        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
        .replace("&#39;", "'").replace("&#x27;", "'").replace("&amp;", "&")
}
