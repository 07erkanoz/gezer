package com.erkanoz.gezer.yerimi

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import com.erkanoz.gezer.esitleme.Sifre
import com.erkanoz.gezer.esitleme.SyncYerImi
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** `id` ve `guncel` (Unix saniyesi) eşitleme içindir. */
data class YerImi(
    val baslik: String, val adres: String, val klasor: String = "", val id: String = yeniKimlik(), val guncel: Long = simdiSn(),
    /** Klasör içindeki sıra (Linux'tan); 0 = sırasız. `ek`: eşitlemede tanınmayan alanlar, aynen korunur. */
    val pos: Double = 0.0, val ek: String = "",
)

private fun yeniKimlik() = com.erkanoz.gezer.esitleme.Sifre.rastgeleKimlik()
private fun simdiSn() = System.currentTimeMillis() / 1000

/** Silinen yer iminin izi: eşitlemede silme diğer cihazlara böyle gider. */
data class SilinenYerImi(val adres: String, val id: String, val guncel: Long)

/**
 * Yer imleri (sık kullanılanlar) ve Chrome'dan aktarım.
 *
 * Chrome masaüstü yer imlerini "Yer işaretlerini dışa aktar" ile
 * `bookmarks_*.html` (Netscape biçimi) olarak verir; Chrome'un Android sürümü
 * dışa aktaramaz ama yer imleri hesapla eşitlendiği için bilgisayardaki
 * dosya aynıdır. Edge, Firefox, Samsung Internet ve Opera da bu biçimi verir.
 */
class YerImleri(private val dosya: File, hazirlariEkle: () -> Boolean = { false }) {
    /** İlk açılışta (güncellemeyle gelenlere de bir kez) hazır kısayollar eklenir. */
    constructor(ctx: Context) : this(File(ctx.filesDir, "yerimleri.json"), {
        val t = ctx.getSharedPreferences("gezer", Context.MODE_PRIVATE)
        !t.getBoolean("hazirKisayollar1", false).also { if (!it) t.edit().putBoolean("hazirKisayollar1", true).apply() }
    })
    val liste = mutableStateListOf<YerImi>()
    /** Anahtar: adres. Kalıcı; dosyada `silindi: true` kayıtları. */
    private val silinenler = LinkedHashMap<String, SilinenYerImi>()
    /** Kullanıcı bir şeyi değiştirince (eşitleme birleştirmesi hariç). */
    var degisti: () -> Unit = {}

    init {
        runCatching {
            val d = JSONArray(dosya.readText())
            for (i in 0 until d.length()) {
                val o = d.getJSONObject(i)
                val adres = o.getString("adres")
                // Eski kayıtlarda kimlik ve zaman yok: 0 → ilk eşitlemede uzaktaki her sürüm kazanır.
                val id = o.optString("id").ifEmpty { yeniKimlik() }
                val guncel = o.optLong("guncel", 0)
                if (o.optBoolean("silindi")) silinenler[adres] = SilinenYerImi(adres, id, guncel)
                else liste.add(YerImi(o.optString("baslik"), adres, o.optString("klasor"), id, guncel, o.optDouble("pos", 0.0), o.optString("ek")))
            }
        }
        if (hazirlariEkle()) {
            HAZIR.reversed().forEach { (b, a) -> if (!kayitli(a)) liste.add(0, YerImi(b, a)) }
            yaz()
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
        val eski = liste[i]
        if (adres != eskiAdres) { silinenler[eskiAdres] = SilinenYerImi(eskiAdres, eski.id, simdiSn()); silinenler.remove(adres) }
        liste[i] = eski.copy(baslik = baslik.ifBlank { adres }, adres = adres,
            id = if (adres != eskiAdres) yeniKimlik() else eski.id, guncel = simdiSn())
        yaz()
    }

    fun kayitli(adres: String) = liste.any { it.adres == adres }

    fun ekle(baslik: String, adres: String) {
        if (kayitli(adres) || !adres.startsWith("http")) return
        silinenler.remove(adres)
        liste.add(0, YerImi(baslik.ifBlank { adres }, adres))
        yaz()
    }

    fun cikar(adres: String) {
        val s = simdiSn()
        liste.filter { it.adres == adres }.forEach { silinenler[adres] = SilinenYerImi(adres, it.id, s) }
        liste.removeAll { it.adres == adres }
        yaz()
    }

    /** Döner: kaç yeni yer imi eklendi. */
    fun aktar(html: String): Int {
        val mevcut = liste.map { it.adres }.toMutableSet()
        val yeni = NetscapeYerImleri.coz(html).filter { mevcut.add(it.adres) }
        yeni.forEach { silinenler.remove(it.adres) }
        liste.addAll(yeni)
        yaz()
        return yeni.size
    }

    // ── Eşitleme (ana iş parçacığında çağrılır) ──

    fun disaAktar(): List<SyncYerImi> =
        liste.filter { Sifre.webAdresi(it.adres) }.map { SyncYerImi(it.id, it.baslik, it.adres, it.klasor, it.guncel, false, it.pos, it.ek) } +
            silinenler.values.filter { s -> Sifre.webAdresi(s.adres) && liste.none { it.adres == s.adres } }
                .map { SyncYerImi(it.id, "", it.adres, "", it.guncel, true) }

    /** Birleştirilmiş kayıtları uygular (kuralı `SyncBundle.birlestir` işletir). Değişiklik olduysa true. */
    fun uygula(kayitlar: List<SyncYerImi>): Boolean {
        var oldu = false
        for (k in kayitlar) {
            val i = liste.indexOfFirst { it.adres == k.adres }
            if (k.silindi) {
                if (i >= 0) { liste.removeAt(i); oldu = true }
                val s = SilinenYerImi(k.adres, k.id, k.guncel)
                if (silinenler[k.adres] != s) { silinenler[k.adres] = s; oldu = true }
            } else {
                val yeni = YerImi(k.baslik.ifBlank { k.adres }, k.adres, k.klasor, k.id.ifEmpty { yeniKimlik() }, k.guncel, k.pos, k.ek)
                if (i < 0) { liste.add(0, yeni); oldu = true }
                else if (liste[i] != yeni) { liste[i] = yeni; oldu = true }
                if (silinenler.remove(k.adres) != null) oldu = true
            }
        }
        if (oldu) { sirala(); yaz(haberVer = false) }
        return oldu
    }

    /**
     * Linux sırası: klasör içinde `pos` artan, sonra en yeni önce. Yalnız sıralı kayıt varsa uygulanır
     * (yoksa telefondaki sıra olduğu gibi kalır). Klasörler ilk göründükleri yerde kalır.
     */
    private fun sirala() {
        if (liste.none { it.pos != 0.0 }) return
        val klasorSirasi = liste.map { it.klasor }.distinct()
        val yeni = liste.sortedWith(compareBy<YerImi> { klasorSirasi.indexOf(it.klasor) }.thenBy { it.pos }.thenByDescending { it.guncel })
        if (yeni != liste.toList()) { liste.clear(); liste.addAll(yeni) }
    }

    private fun yaz(haberVer: Boolean = true) {
        val d = JSONArray()
        liste.forEach {
            val o = JSONObject().put("baslik", it.baslik).put("adres", it.adres).put("klasor", it.klasor).put("id", it.id).put("guncel", it.guncel)
            if (it.pos != 0.0) o.put("pos", it.pos)
            if (it.ek.isNotEmpty()) o.put("ek", it.ek)
            d.put(o)
        }
        silinenler.values.forEach { d.put(JSONObject().put("adres", it.adres).put("id", it.id).put("guncel", it.guncel).put("silindi", true)) }
        runCatching { dosya.writeText(d.toString()) }
        if (haberVer) degisti()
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
