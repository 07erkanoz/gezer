package com.erkanoz.gezer.gecmis

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class GecmisKaydi(val adres: String, val baslik: String, val zaman: Long)

/**
 * Gezilen sayfalar (en yeni başta). Gizli sekmeler buraya yazılmaz.
 * Dosyaya bir saniye gecikmeyle, toplu yazılır: her sayfa yüklemesinde disk işi olmasın.
 */
class Gecmis(ctx: Context) {
    private val dosya = File(ctx.filesDir, "gecmis.json")
    val liste = mutableStateListOf<GecmisKaydi>()
    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var yazma: Job? = null

    companion object {
        const val SINIR = 5000
        private val HATA_BASLIKLARI = setOf("Webpage not available", "Web sayfası kullanılamıyor", "Web sayfasına ulaşılamıyor")
    }

    init {
        runCatching {
            val d = JSONArray(dosya.readText())
            for (i in 0 until d.length()) {
                val o = d.getJSONObject(i)
                liste.add(GecmisKaydi(o.getString("a"), o.optString("b"), o.optLong("z")))
            }
        }
        // Eski sürümlerin geçmişe yazdığı açılamayan sayfalar (WebView'in hata sayfası başlığıyla) temizlenir.
        if (liste.removeAll { it.baslik in HATA_BASLIKLARI }) yaz()
    }

    fun ekle(ham: String, baslik: String?) {
        if (!ham.startsWith("http") || atlanir(ham)) return
        // "#..." sayfa içi konumdur, ayrı sayfa değil.
        val adres = ham.substringBefore('#')
        val b = baslik?.takeIf { it.isNotBlank() && !it.startsWith("http") }.orEmpty()
        val simdi = System.currentTimeMillis()
        // Aynı sayfa son yarım saatte açıldıysa (yenileme, sekme geri yükleme) yeni satır açma: başa taşı.
        val i = liste.withIndex().take(100).firstOrNull { it.value.adres == adres && simdi - it.value.zaman < 30 * 60_000L }?.index
        if (i != null) {
            val eski = liste.removeAt(i)
            liste.add(0, eski.copy(baslik = b.ifBlank { eski.baslik }, zaman = simdi))
        } else liste.add(0, GecmisKaydi(adres, b, simdi))
        while (liste.size > SINIR) liste.removeAt(liste.lastIndex)
        yaz()
    }

    /** Geçmişe ve önerilere girmeyen ara sayfalar (Google robot doğrulaması vb.). */
    private fun atlanir(adres: String) = ATLANAN.containsMatchIn(adres)
    private val ATLANAN = Regex("^https?://(www\\.)?google\\.[a-z.]+/sorry/")

    /** Başlık sayfa bittikten sonra geldiyse son kaydı güncelle. */
    fun basligiGuncelle(adres: String, baslik: String) {
        val ilk = liste.firstOrNull() ?: return
        if (ilk.adres == adres.substringBefore('#') && baslik.isNotBlank() && ilk.baslik != baslik) { liste[0] = ilk.copy(baslik = baslik); yaz() }
    }

    fun sil(k: GecmisKaydi) { liste.remove(k); yaz() }

    /** `beri` (ms) anından sonraki kayıtları siler; 0: hepsini. */
    fun temizle(beri: Long = 0L) {
        if (beri <= 0L) liste.clear() else liste.removeAll { it.zaman >= beri }
        yaz()
    }

    /**
     * Kısayol önerisi: son 14 günde en az 3 ayrı günde, toplam en az 5 kez
     * açılan siteler (en sık önce). Kökeni (https://alan/) ve son başlığı döner.
     */
    fun sikGirilenler(): List<GecmisKaydi> {
        val simdi = System.currentTimeMillis()
        val gun = 24 * 3600_000L
        val gruplar = liste.asSequence().filter { simdi - it.zaman < 14 * gun }
            .groupBy { runCatching { android.net.Uri.parse(it.adres).host }.getOrNull().orEmpty() }
        return gruplar.filterKeys { it.isNotBlank() }
            .filter { (_, k) -> k.size >= 5 && k.map { it.zaman / gun }.distinct().size >= 3 }
            .entries.sortedByDescending { it.value.size }
            .map { (host, k) -> GecmisKaydi("https://$host/", k.first().baslik, k.first().zaman) }
    }

    /** Adres çubuğu önerisi: adres ya da başlıkta geçen, en sık ziyaret edilen önce. */
    fun ara(metin: String, kac: Int, kayitlar: List<GecmisKaydi> = liste): List<GecmisKaydi> {
        val m = metin.trim()
        if (m.isEmpty()) return emptyList()
        val sayim = HashMap<String, Int>()
        val ilkKayit = LinkedHashMap<String, GecmisKaydi>()
        for (k in kayitlar) {
            if (atlanir(k.adres)) continue
            val sade = k.adres.removePrefix("https://").removePrefix("http://").removePrefix("www.")
            if (!sade.contains(m, true) && !k.baslik.contains(m, true)) continue
            sayim[k.adres] = (sayim[k.adres] ?: 0) + 1
            ilkKayit.putIfAbsent(k.adres, k)
        }
        return ilkKayit.values.sortedWith(compareByDescending<GecmisKaydi> {
            // Adresi yazılanla BAŞLAYAN önce (alan adı yazılıyorsa doğrudan o site).
            it.adres.removePrefix("https://").removePrefix("http://").removePrefix("www.").startsWith(m, true)
        }.thenByDescending { sayim[it.adres] ?: 0 }).take(kac)
    }

    private fun yaz() {
        yazma?.cancel()
        yazma = kapsam.launch {
            delay(1000)
            val d = JSONArray()
            liste.forEach { d.put(JSONObject().put("a", it.adres).put("b", it.baslik).put("z", it.zaman)) }
            val metin = d.toString()
            withContext(Dispatchers.IO) { runCatching { dosya.writeText(metin) } }
        }
    }
}
