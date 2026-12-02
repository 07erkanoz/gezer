package com.erkanoz.gezer.avukatos

import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.webkit.WebView
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.erkanoz.gezer.BuildConfig
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.uyap.UyapKoprusu
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Gezer ↔ AvukatOS sözleşmesi (AvukatOS tarafı: web/src/gezer.ts).
 *
 * Yalnız AvukatOS kökenlerinde ve belge başında sayfaya `window.gezerAvukatos`
 * konur: `{ surum, yetenekler, gonder(nesne) }`. Sayfa bu nesneyi göremezse hiçbir
 * Gezer davranışı açılmaz; başka sitelerde ve başka tarayıcılarda nesne yoktur.
 * Gezer'den sayfaya: `window.dispatchEvent(new CustomEvent("gezer", {detail}))`.
 */
class AvukatosKoprusu(private val e: MainActivity) {
    companion object {
        val YETENEKLER = listOf("hatirlat", "takvim", "bildirim", "paylas", "imzaKodu", "oturumSuresi", "indir", "yanBolme", "uygulamaYap")

        private val BETIK = "(function(){if(window.gezerAvukatos||!window.gezerAvukatosKanal)return;" +
            "var k=window.gezerAvukatosKanal;" +
            "k.onmessage=function(o){try{window.dispatchEvent(new CustomEvent('gezer',{detail:JSON.parse(o.data)}));}catch(x){}};" +
            "Object.defineProperty(window,'gezerAvukatos',{value:Object.freeze({surum:'${BuildConfig.VERSION_NAME}'," +
            "yetenekler:Object.freeze(${JSONArray(YETENEKLER)})," +
            "gonder:function(m){try{k.postMessage(JSON.stringify(m));}catch(x){}}}),writable:false,configurable:false});})()"

        /** Paylaşılan dosyalar (Gezer'e "AvukatOS'a ekle" ile gelen), sayfa hazır olunca verilir. */
        private const val PARCA_SINIRI = 25L * 1024 * 1024
    }

    /** Sayfa "paylaşıma hazırım" deyince gönderilecek dosyalar. */
    private var bekleyen: JSONArray? = null

    fun kur(wv: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        WebViewCompat.addWebMessageListener(wv, "gezerAvukatosKanal", UyapKoprusu.KOKENLER) { view, mesaj, koken, anaCerceve, cevap ->
            if (!anaCerceve) return@addWebMessageListener
            val m = runCatching { JSONObject(mesaj.data ?: "") }.getOrNull() ?: return@addWebMessageListener
            isle(view, koken, m, cevap)
        }
        WebViewCompat.addDocumentStartJavaScript(wv, BETIK, UyapKoprusu.KOKENLER)
    }

    private fun isle(view: WebView, koken: Uri, m: JSONObject, cevap: JavaScriptReplyProxy) {
        val ctx = e.applicationContext
        when (m.optString("t")) {
            "hatirlat" -> {
                val zaman = m.optLong("zaman")
                val baslik = m.optString("baslik").take(120)
                val ayrinti = listOf(m.optString("ayrinti"), m.optString("dosyaNo")).filter { it.isNotBlank() }.joinToString(" · ").take(300)
                val ok = AvukatosTelefon.hatirlatmaKur(ctx, m.optString("id").take(120).ifBlank { return }, zaman, baslik, ayrinti,
                    guvenliAdres(m.optString("adres"), koken))
                e.bildirimIzniIste(gerekli = true)
                e.bildir(if (ok) "Hatırlatma kuruldu: " + SimpleDateFormat("d MMM HH:mm", Locale("tr")).format(zaman) else "Bu zaman geçmiş.")
            }
            "hatirlatmaSil" -> AvukatosTelefon.hatirlatmaSil(ctx, m.optString("id"))
            "hatirlatmalar" -> {
                val l = m.optJSONArray("liste") ?: return
                for (i in 0 until l.length()) l.optJSONObject(i)?.let { h ->
                    AvukatosTelefon.hatirlatmaKur(ctx, h.optString("id").take(120).ifBlank { return@let }, h.optLong("zaman"),
                        h.optString("baslik").take(120), h.optString("ayrinti").take(300), guvenliAdres(h.optString("adres"), koken))
                }
            }
            "takvimeEkle" -> {
                val bas = zamanCoz(m.opt("baslangic")) ?: return
                val bit = zamanCoz(m.opt("bitis")) ?: (bas + 3600_000L)
                e.disariAc(Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, bas)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, bit)
                    .putExtra(CalendarContract.Events.TITLE, m.optString("baslik").take(200))
                    .putExtra(CalendarContract.Events.EVENT_LOCATION, m.optString("yer").take(200))
                    .putExtra(CalendarContract.Events.DESCRIPTION, m.optString("aciklama").take(2000)))
            }
            "bildirimAbone" -> {
                val anahtar = m.optString("anahtar").takeIf { it.length in 16..512 } ?: return
                val uc = guvenliUc(m.optString("uc"), koken) ?: return e.bildir("Bildirim adresi geçersiz.")
                e.bildirimIzniIste(gerekli = true)
                AvukatosTelefon.abone(ctx, anahtar, uc)
                e.bildir("AvukatOS bildirimleri bu telefona gelecek (yarım saatte bir denetlenir).")
            }
            "bildirimIptal" -> { AvukatosTelefon.iptal(ctx); e.bildir("AvukatOS bildirimleri kapatıldı.") }
            "oturumSuresi" -> {
                val bitis = m.optLong("bitis")
                val kanal = m.optString("kanal").ifBlank { "mobil" }
                val uyari = bitis - 15 * 60_000L
                if (uyari > System.currentTimeMillis()) AvukatosTelefon.hatirlatmaKur(ctx, "uyap-oturum-$kanal", uyari,
                    "UYAP oturumu yakında düşecek", "Yaklaşık 15 dakika kaldı. Dokun, AvukatOS'tan yeniden bağlan.",
                    view.url?.takeIf { it.startsWith("http") } ?: (koken.toString() + "/"))
            }
            "imzaKodu" -> {
                e.bildirimIzniIste(gerekli = true)
                AvukatosTelefon.imzaKodu(ctx, m.optString("kod").take(32), m.optString("belge").take(120))
            }
            "imzaBitti" -> AvukatosTelefon.imzaBitti(ctx)
            // Önizleme / kaynak / UYAP portalı: telefon açıkken karşı bölmede, kapalıyken yeni sekmede.
            // Dava dosyası olduğu bölmede kalır. Adres yalnız AvukatOS kökeninde ya da https olabilir.
            "yanBolmedeAc" -> {
                val adres = m.optString("adres").let { a ->
                    runCatching { java.net.URL(java.net.URL(koken.toString().trimEnd('/') + "/"), a).toString() }.getOrNull()
                }?.takeIf { it.startsWith("https://") || UyapKoprusu.KOKENLER.any { k -> it.startsWith("$k/") } } ?: return
                val y = e.sekmeler
                val kaynak = y.bul(view)
                if (e.genisEkran) {
                    // Karşı bölmede zaten bir sekme varsa onu bu adrese götür (yeni sekme yığılmasın).
                    val karsi = if (y.bolunmus) (if (kaynak?.id == y.yanId) y.etkin else y.yan) else null
                    if (karsi != null && karsi.id != kaynak?.id) { y.ac(karsi, adres); y.karsiBolmeyeKoy(karsi, kaynak) }
                    else { y.buyuk = 0; val yeni = y.yeni(adres, goster = false); y.yanaKoy(yeni) }
                } else y.yeni(adres)
            }
            // AvukatOS'un "uygulama olarak kur" düğmesi (Gezer'de PWA kurulumu yerine): ana ekrana kısayol.
            "uygulamaYap" -> e.sekmeler.bul(view)?.let { e.uygulamaYap(it) }
            "paylasimHazir" -> bekleyen?.let { d ->
                bekleyen = null
                runCatching { cevap.postMessage(JSONObject().put("t", "paylasilanDosyalar").put("dosyalar", d).toString()) }
            }
        }
    }

    /** Bildirim/hatırlatma adresi yalnız AvukatOS kökeninde olabilir (yoksa ana sayfa). */
    private fun guvenliAdres(adres: String, koken: Uri): String {
        val kok = koken.toString().trimEnd('/')
        val tam = runCatching { java.net.URL(java.net.URL("$kok/"), adres).toString() }.getOrNull() ?: return "$kok/"
        return if (UyapKoprusu.KOKENLER.any { tam.startsWith("$it/") }) tam else "$kok/"
    }

    private fun guvenliUc(uc: String, koken: Uri): String? {
        val tam = runCatching { java.net.URL(java.net.URL(koken.toString().trimEnd('/') + "/"), uc).toString() }.getOrNull() ?: return null
        return tam.takeIf { t -> UyapKoprusu.KOKENLER.any { t.startsWith("$it/api/gezer/") } }
    }

    private fun zamanCoz(d: Any?): Long? = when (d) {
        is Number -> d.toLong()
        is String -> d.toLongOrNull() ?: runCatching { java.time.OffsetDateTime.parse(d).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { java.time.LocalDateTime.parse(d).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull()
        else -> null
    }

    /**
     * Başka uygulamadan "AvukatOS'a ekle" ile gelen dosyalar: belleğe alınır (en çok 25 MB),
     * AvukatOS açılır; sayfa "paylasimHazir" deyince "Hangi dosyaya eklensin?" ekranına verilir.
     */
    fun dosyalariAl(uriler: List<Uri>) {
        val d = JSONArray()
        var toplam = 0L
        for (u in uriler.take(10)) {
            val ad = runCatching {
                e.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: u.lastPathSegment ?: "dosya"
            val tur = e.contentResolver.getType(u) ?: "application/octet-stream"
            val bayt = runCatching { e.contentResolver.openInputStream(u)?.use { it.readBytes() } }.getOrNull() ?: continue
            if (toplam + bayt.size > PARCA_SINIRI) { e.bildir("Dosyalar çok büyük; ilk ${d.length()} tanesi eklendi."); break }
            toplam += bayt.size
            d.put(JSONObject().put("ad", ad).put("tur", tur).put("boyut", bayt.size)
                .put("veri", android.util.Base64.encodeToString(bayt, android.util.Base64.NO_WRAP)))
        }
        if (d.length() == 0) { e.bildir("Dosya okunamadı."); return }
        bekleyen = d
        e.sekmeler.yeni(UyapKoprusu.KOKENLER.first() + "/")
        e.bildir("${d.length()} dosya AvukatOS'a ekleniyor…")
    }
}
