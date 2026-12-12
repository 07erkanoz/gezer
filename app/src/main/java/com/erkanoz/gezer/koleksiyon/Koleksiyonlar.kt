package com.erkanoz.gezer.koleksiyon

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import com.erkanoz.gezer.esitleme.Sifre
import com.erkanoz.gezer.esitleme.SyncNot
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class KoleksiyonOgesi(val adres: String, val baslik: String, val zaman: Long)

data class SilinenNot(val id: String, val adres: String, val guncel: Long)

/** Bir iş için toplanan sayfalar (ör. bir dava dosyası). */
data class Koleksiyon(val id: Long, val ad: String, val ogeler: List<KoleksiyonOgesi>)

/** Bir sayfaya yazılan not ve sayfada vurgulanan metinler. */
data class SayfaNotu(val adres: String, val baslik: String, val metin: String, val vurgular: List<String>, val zaman: Long)

/**
 * Kaynaklı alıntı: seçilen metin, geldiği sayfanın başlığı ve adresiyle, kayıt zamanı.
 * `adres` metne giden bağlantıdır (`#:~:text=`): açılınca sayfa o yere kayar ve metni vurgular.
 */
/**
 * `sid`: eşitleme kimliği; `not`, `koleksiyon` başka cihazdan (Linux) gelen alanlar; `guncel` Unix saniyesi
 * (0 ise `zaman`dan türetilir).
 */
data class Alinti(val id: Long, val metin: String, val adres: String, val baslik: String, val zaman: Long,
                  val sid: String = "a$id", val not: String = "", val koleksiyon: String = "", val guncel: Long = zaman / 1000) {
    /** Metin parçası olmadan sayfanın adresi. */
    val sayfa: String get() = adres.substringBefore("#:~:")

    /** Dilekçe/not için kaynak gösterimi. */
    fun kaynakli(): String {
        val tarih = java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale("tr")).format(zaman)
        // Gezer içi PDF: adres yerine dosya adı ve sayfa (başlıkta zaten var).
        if (sayfa.startsWith("gezer-pdf:")) return "“${metin}”\n— $baslik (Kayıt: $tarih)"
        return "“${metin}”\n— ${baslik.ifBlank { sayfa }}, $sayfa (Erişim: $tarih)"
    }

    companion object {
        /** Seçili metne doğrudan giden adres (metin parçası bağlantısı, Chrome'daki "Vurguya bağlantı" gibi). */
        fun metneGiden(adres: String, metin: String): String {
            val temiz = metin.replace(Regex("\\s+"), " ").trim()
            val kelimeler = temiz.split(' ')
            fun kod(s: String) = android.net.Uri.encode(s).replace("-", "%2D").replace(",", "%2C").replace("&", "%26")
            val parca = if (kelimeler.size <= 10) kod(temiz)
                else kod(kelimeler.take(5).joinToString(" ")) + "," + kod(kelimeler.takeLast(5).joinToString(" "))
            return adres.substringBefore('#') + "#:~:text=" + parca
        }
    }
}

/**
 * Koleksiyonlar (Edge gibi) ve sayfa notları/vurguları. Hepsi yalnız bu
 * telefonda, uygulamanın kendi klasöründe durur.
 */
class Koleksiyonlar(private val dosya: File) {
    constructor(ctx: Context) : this(File(ctx.filesDir, "koleksiyonlar.json"))
    val liste = mutableStateListOf<Koleksiyon>()
    /** Anahtar: parçasız adres (`#...` atılır). */
    val notlar = mutableStateMapOf<String, SayfaNotu>()
    /** Kaynaklı alıntılar, en yenisi başta. */
    val alintilar = mutableStateListOf<Alinti>()
    /** Silinen not ve alıntıların izi (eşitleme kimliği → Unix saniyesi). */
    private val silinenNotlar = LinkedHashMap<String, SilinenNot>()
    /** Kullanıcı bir şeyi değiştirince (eşitleme birleştirmesi hariç). */
    var degisti: () -> Unit = {}

    init {
        runCatching {
            val o = JSONObject(dosya.readText())
            val k = o.optJSONArray("koleksiyonlar") ?: JSONArray()
            for (i in 0 until k.length()) {
                val x = k.getJSONObject(i)
                val og = x.getJSONArray("ogeler")
                liste.add(Koleksiyon(x.getLong("id"), x.getString("ad"), (0 until og.length()).map { j ->
                    val y = og.getJSONObject(j)
                    KoleksiyonOgesi(y.getString("a"), y.optString("b"), y.optLong("z"))
                }))
            }
            val n = o.optJSONArray("notlar") ?: JSONArray()
            for (i in 0 until n.length()) {
                val x = n.getJSONObject(i)
                val v = x.optJSONArray("v") ?: JSONArray()
                val not = SayfaNotu(x.getString("a"), x.optString("b"), x.optString("m"), (0 until v.length()).map { v.getString(it) }, x.optLong("z"))
                notlar[anahtar(not.adres)] = not
            }
            val a = o.optJSONArray("alintilar") ?: JSONArray()
            for (i in 0 until a.length()) {
                val x = a.getJSONObject(i)
                val id = x.getLong("id")
                val z = x.optLong("z")
                alintilar.add(Alinti(id, x.getString("m"), x.getString("a"), x.optString("b"), z,
                    x.optString("sid").ifEmpty { "a$id" }, x.optString("not"), x.optString("kol"), x.optLong("g", z / 1000)))
            }
            val s = o.optJSONArray("silinen") ?: JSONArray()
            for (i in 0 until s.length()) {
                val x = s.getJSONObject(i)
                silinenNotlar[x.getString("id")] = SilinenNot(x.getString("id"), x.optString("a"), x.optLong("g"))
            }
        }
    }

    fun anahtar(adres: String) = adres.substringBefore('#')

    fun olustur(ad: String): Koleksiyon {
        val k = Koleksiyon(System.currentTimeMillis(), ad.trim().ifBlank { "Koleksiyon" }, emptyList())
        liste.add(0, k)
        yaz()
        return k
    }

    fun ekle(k: Koleksiyon, adres: String, baslik: String): Boolean {
        val i = liste.indexOfFirst { it.id == k.id }
        if (i < 0 || liste[i].ogeler.any { it.adres == adres }) return false
        liste[i] = liste[i].copy(ogeler = listOf(KoleksiyonOgesi(adres, baslik, System.currentTimeMillis())) + liste[i].ogeler)
        yaz()
        return true
    }

    fun cikar(k: Koleksiyon, o: KoleksiyonOgesi) {
        val i = liste.indexOfFirst { it.id == k.id }
        if (i < 0) return
        liste[i] = liste[i].copy(ogeler = liste[i].ogeler - o)
        yaz()
    }

    fun sil(k: Koleksiyon) { liste.removeAll { it.id == k.id }; yaz() }

    /** Paylaşmak için düz metin: başlık, adres ve (varsa) not. */
    fun metin(k: Koleksiyon): String = buildString {
        appendLine(k.ad)
        appendLine()
        k.ogeler.forEach { o ->
            appendLine("• ${o.baslik.ifBlank { o.adres }}")
            appendLine("  ${o.adres}")
            notlar[anahtar(o.adres)]?.let { n ->
                if (n.metin.isNotBlank()) appendLine("  Not: ${n.metin.replace("\n", "\n  ")}")
                n.vurgular.forEach { appendLine("  “$it”") }
            }
        }
    }

    fun not(adres: String): SayfaNotu? = notlar[anahtar(adres)]

    fun notYaz(adres: String, baslik: String, metin: String) {
        val a = anahtar(adres)
        val eski = notlar[a]
        if (metin.isBlank() && eski?.vurgular.isNullOrEmpty()) { if (notlar.remove(a) != null) izBirak(sayfaKimligi(a), a) }
        else notlar[a] = SayfaNotu(a, baslik.ifBlank { eski?.baslik.orEmpty() }, metin, eski?.vurgular.orEmpty(), System.currentTimeMillis())
        yaz()
    }

    fun vurguEkle(adres: String, baslik: String, metin: String) {
        val t = metin.trim().take(1000)
        if (t.isEmpty()) return
        val a = anahtar(adres)
        val eski = notlar[a]
        notlar[a] = SayfaNotu(a, baslik.ifBlank { eski?.baslik.orEmpty() }, eski?.metin.orEmpty(),
            (eski?.vurgular.orEmpty() + t).distinct(), System.currentTimeMillis())
        yaz()
    }

    fun notSil(adres: String) {
        val a = anahtar(adres)
        if (notlar.remove(a) != null) izBirak(sayfaKimligi(a), a)
        yaz()
    }

    /** `metneBaglanti`: web sayfasında adres metnin kendisine gider; PDF'te adres zaten sayfayı gösterir. */
    fun alintiEkle(sayfa: String, baslik: String, metin: String, metneBaglanti: Boolean = true): Alinti? {
        val m = metin.replace(Regex("[ \\t]+"), " ").trim().take(4000)
        if (m.isEmpty()) return null
        val a = Alinti(System.currentTimeMillis(), m, if (metneBaglanti) Alinti.metneGiden(sayfa, m) else sayfa, baslik, System.currentTimeMillis())
        alintilar.add(0, a)
        yaz()
        return a
    }

    fun alintiSil(a: Alinti) {
        alintilar.filter { it.id == a.id }.forEach { izBirak(it.sid, it.adres) }
        alintilar.removeAll { it.id == a.id }
        yaz()
    }

    private fun izBirak(id: String, adres: String) { silinenNotlar[id] = SilinenNot(id, adres, System.currentTimeMillis() / 1000) }

    // ── Eşitleme (ana iş parçacığında çağrılır) ──
    // Alıntılar kendi kimlikleriyle, sayfa notları adresten türeyen "sayfa-…" kimliğiyle gider.
    // Sayfa notunun vurguları Linux'ta görünsün diye `quote` alanına boş satırla birleşik yazılır.

    fun sayfaKimligi(adres: String): String {
        val h = java.security.MessageDigest.getInstance("SHA-256").digest(anahtar(adres).toByteArray())
        return "sayfa-" + Sifre.onaltilik(h).take(24)
    }

    fun disaAktar(): List<SyncNot> {
        val canli = mutableListOf<SyncNot>()
        alintilar.filter { Sifre.webAdresi(it.adres) }.forEach {
            canli += SyncNot(it.sid, it.adres, it.baslik, it.metin, it.not, it.koleksiyon, it.zaman / 1000, it.guncel, false)
        }
        notlar.values.filter { Sifre.webAdresi(it.adres) }.forEach {
            val z = it.zaman / 1000
            canli += SyncNot(sayfaKimligi(it.adres), it.adres, it.baslik, it.vurgular.joinToString("\n\n"), it.metin, "", z, z, false, it.vurgular)
        }
        val idler = canli.map { it.id }.toSet()
        return canli + silinenNotlar.values.filter { it.id !in idler && Sifre.webAdresi(it.adres) }
            .map { SyncNot(it.id, it.adres, "", "", "", "", 0, it.guncel, true) }
    }

    /** Birleştirilmiş kayıtları uygular (kuralı `SyncBundle.birlestir` işletir). Değişiklik olduysa true. */
    fun uygula(kayitlar: List<SyncNot>): Boolean {
        var oldu = false
        val yerel = disaAktar().associateBy { it.id }
        for (k in kayitlar) {
            if (yerel[k.id] == k) continue
            oldu = true
            if (k.id.startsWith("sayfa-")) {
                val a = notlar.keys.firstOrNull { sayfaKimligi(it) == k.id } ?: anahtar(k.adres)
                if (k.silindi) { notlar.remove(a); silinenNotlar[k.id] = SilinenNot(k.id, k.adres, k.guncel) }
                else {
                    val vurgular = k.vurgular ?: k.alinti.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
                    notlar[a] = SayfaNotu(a, k.sayfaBasligi, k.not, vurgular, k.guncel * 1000)
                    silinenNotlar.remove(k.id)
                }
            } else {
                val i = alintilar.indexOfFirst { it.sid == k.id }
                if (k.silindi) {
                    if (i >= 0) alintilar.removeAt(i)
                    silinenNotlar[k.id] = SilinenNot(k.id, k.adres, k.guncel)
                } else {
                    val eski = alintilar.getOrNull(i)
                    var yerelId = eski?.id ?: (k.olusturma * 1000).coerceAtLeast(1)
                    while (eski == null && alintilar.any { it.id == yerelId }) yerelId++
                    val a = Alinti(yerelId, k.alinti, k.adres, k.sayfaBasligi, k.olusturma * 1000, k.id, k.not, k.koleksiyon, k.guncel)
                    if (i >= 0) alintilar[i] = a
                    else {
                        val yer = alintilar.indexOfFirst { it.zaman < a.zaman }
                        if (yer < 0) alintilar.add(a) else alintilar.add(yer, a)
                    }
                    silinenNotlar.remove(k.id)
                }
            }
        }
        if (oldu) yaz(haberVer = false)
        return oldu
    }

    private fun yaz(haberVer: Boolean = true) {
        val k = JSONArray()
        liste.forEach { x ->
            val og = JSONArray()
            x.ogeler.forEach { og.put(JSONObject().put("a", it.adres).put("b", it.baslik).put("z", it.zaman)) }
            k.put(JSONObject().put("id", x.id).put("ad", x.ad).put("ogeler", og))
        }
        val n = JSONArray()
        notlar.values.forEach { x ->
            n.put(JSONObject().put("a", x.adres).put("b", x.baslik).put("m", x.metin).put("v", JSONArray(x.vurgular)).put("z", x.zaman))
        }
        val a = JSONArray()
        alintilar.forEach { x ->
            a.put(JSONObject().put("id", x.id).put("m", x.metin).put("a", x.adres).put("b", x.baslik).put("z", x.zaman)
                .put("sid", x.sid).put("not", x.not).put("kol", x.koleksiyon).put("g", x.guncel))
        }
        val s = JSONArray()
        silinenNotlar.values.forEach { s.put(JSONObject().put("id", it.id).put("a", it.adres).put("g", it.guncel)) }
        runCatching { dosya.writeText(JSONObject().put("koleksiyonlar", k).put("notlar", n).put("alintilar", a).put("silinen", s).toString()) }
        if (haberVer) degisti()
    }
}
