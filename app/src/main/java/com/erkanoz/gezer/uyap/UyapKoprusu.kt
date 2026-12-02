package com.erkanoz.gezer.uyap

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.erkanoz.gezer.BuildConfig
import com.erkanoz.gezer.sekme.Sekme
import com.erkanoz.gezer.sekme.SekmeYoneticisi
import com.erkanoz.gezer.sekme.kokeni
import org.json.JSONArray
import org.json.JSONObject

/** Giriş sekmesinde, dönüş yakalandıktan sonra sayfanın üstünde gösterilen sonuç. */
data class UyapDonus(val tur: Tur, val baslik: String, val metin: String, val yedekAdres: String? = null) {
    enum class Tur { TAMAM, HATA, UYARI }
}

/**
 * AvukatOS UYAP Bağlantısı eklentisinin (worker.js + bridge.js) Gezer'e
 * yerleşik karşılığı. AvukatOS sayfası aynı `postMessage` kanalını kullanır;
 * Gezer'i eklenti kurulu bir Chrome'dan ayırt etmesi gerekmez.
 *
 * Eklentiden farkları (hepsi Gezer'in tarayıcının kendisi olmasından):
 *  - Dönüş adresi, YÜKLENMEDEN önce `shouldOverrideUrlLoading` ile görülür
 *    (HTTP 302 yönlendirmeleri dahil). Eklentinin isteğe bağlı "yakalama izni"
 *    ve `declarativeNetRequest` kuralı gerekmez; kod UYAP'a hiç gitmez.
 *  - Köprü betiği ve mesaj dinleyicisi yalnız AvukatOS kökenlerinde kurulur
 *    (WebView'in köken kuralı); mesajın kökenini betik değil WebView bildirir.
 *  - Akışlar yalnız bellekte durur (eklentideki `storage.session` gibi);
 *    diske, günlüğe yazılmaz.
 */
class UyapKoprusu(
    private val sekmeler: SekmeYoneticisi,
    private val betik: String,
    /** Geniş ekranda giriş sayfası yan bölmede açılır. */
    private val genisEkran: () -> Boolean,
    private val bildir: (String) -> Unit,
) {
    private class Calisan(
        val a: UyapProtokol.Akis,
        val sekmeId: Long,
        val belgeNo: Long,
        val koken: String,
        var girisSekmeId: Long,
    ) {
        var callback: String? = null
        var hata: String? = null
        var sekmeKapandi = false
        var sahipsiz = false
    }

    private class Hata(val kod: String, mesaj: String) : Exception(mesaj)

    private val akislar = LinkedHashMap<String, Calisan>()
    private val zamanlayici = Handler(Looper.getMainLooper())

    companion object {
        private const val AKIS_YOK =
            "Giriş kapandı veya süresi doldu. Elle devam edebilir ya da yeniden başlatabilirsiniz."

        val KOKENLER: Set<String> = buildSet {
            add("https://avukatos.com.tr")
            add("https://www.avukatos.com.tr")
            if (BuildConfig.AVUKATOS_YEREL) {
                add("http://localhost:5173")
                add("http://127.0.0.1:5173")
                add("http://10.0.2.2:5173") // emülatörden bilgisayardaki Vite
            }
        }
    }

    /** Her WebView'e kurulur; kurallar gereği yalnız AvukatOS kökenlerinde etkindir. */
    fun kur(wv: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        WebViewCompat.addWebMessageListener(wv, "gezerUyap", KOKENLER) { view, mesaj, koken, anaCerceve, cevap ->
            mesajAl(view, mesaj.data ?: return@addWebMessageListener, koken, anaCerceve, cevap)
        }
        WebViewCompat.addDocumentStartJavaScript(wv, betik.replace("__SURUM__", UyapProtokol.SURUM), KOKENLER)
    }

    // ── SAYFADAN GELENLER ────────────────────────────────────────────────────

    private fun mesajAl(view: WebView, veri: String, koken: Uri, anaCerceve: Boolean, cevap: JavaScriptReplyProxy) {
        val m = runCatching { JSONObject(veri) }.getOrNull() ?: return
        val id = m.optString("id")
        if (id.isEmpty() || id.length > 80) return
        val sonuc = try {
            val sekme = sekmeler.bul(view)
            val k = kokeni(koken.toString())
            // `allowedSender`: üst çerçeve, bilinen sekme, izinli köken, kullanıcı adı/şifre taşımayan adres.
            if (!anaCerceve || sekme == null || k == null || k !in KOKENLER || koken.userInfo != null)
                throw Hata("kaynak", "İzin verilmeyen kaynak.")
            islem(m, sekme, k)
        } catch (e: Hata) {
            JSONObject().put("ok", false).put("kod", e.kod).put("error", e.message)
        } catch (_: Exception) {
            JSONObject().put("ok", false).put("kod", "beklenmeyen")
                .put("error", "Otomatik bağlantı sürdürülemedi. Elle devam edin veya girişi yeniden başlatın.")
        }
        runCatching { cevap.postMessage(JSONObject().put("id", id).put("result", sonuc).toString()) }
    }

    private fun tamam() = JSONObject().put("ok", true)

    private fun islem(m: JSONObject, sekme: Sekme, koken: String): JSONObject {
        temizle()
        val eylem = m.optString("action")
        if (eylem == "ping") {
            return tamam().put("version", 1)
                .put("profiller", JSONArray(UyapProtokol.PROFIL_ADLARI))
                .put("surum", UyapProtokol.SURUM)
                .put("yetenekler", JSONArray(UyapProtokol.YETENEKLER))
                .put("tarayici", "gezer")
        }
        if (eylem == "start") return baslat(m.optJSONObject("flow"), sekme, koken)
        val flowId = m.opt("flowId") as? String ?: throw Hata("akis_yok", "Akış bulunamadı.")
        val f = akislar[flowId]
        if (f == null || f.sahipsiz || !sahibi(f, sekme, koken)) throw Hata("akis_yok", AKIS_YOK)
        return when (eylem) {
            "poll" -> tamam().put("url", f.callback ?: JSONObject.NULL).put("durum", durumu(f))
                .also { r -> f.hata?.let { r.put("error", it) } }
            "focus" -> odakla(f)
            "cancel", "finish" -> {
                val bitti = eylem == "finish" && f.callback != null
                akislar.remove(f.a.flowId)
                // Sunucu başarılı kaydı bildirmeden giriş sekmesi kapanmaz: elle kurtarma için durur.
                if (bitti) sekmeler.bul(f.girisSekmeId)?.let { sekmeler.kapat(it) }
                tamam()
            }
            else -> throw Hata("islem", "Geçersiz işlem.")
        }
    }

    private fun sahibi(f: Calisan, sekme: Sekme, koken: String) =
        f.sekmeId == sekme.id && f.belgeNo == sekme.belgeNo && f.koken == koken

    private fun durumu(f: Calisan) = when {
        f.callback != null -> "alindi"
        f.hata != null -> "hata"
        f.sekmeKapandi -> "sekme_kapali"
        else -> "bekliyor"
    }

    private fun baslat(flow: JSONObject?, sekme: Sekme, koken: String): JSONObject {
        val a = try {
            UyapProtokol.akisDogrula(flow?.opt("flow_id"), flow?.opt("state"), flow?.opt("bitis"),
                flow?.opt("giris_url"), System.currentTimeMillis())
        } catch (e: UyapProtokol.Gecersiz) { throw Hata("gecersiz", e.message ?: "Geçersiz akış.") }
        akislar[a.flowId]?.let { eski ->
            if (!sahibi(eski, sekme, koken)) throw Hata("baska_sekme", "Akış başka sekmeye ait.")
            return tamam()
        }
        // Sayfa yenilendiyse eski akış sahipsiz kaldı; aynı sekmeden gelen yeni giriş onun yerini alır.
        akislar.values.filter { it.sahipsiz && it.sekmeId == sekme.id }.forEach { akislar.remove(it.a.flowId) }
        if (akislar.values.any { it.sekmeId == sekme.id }) throw Hata("mesgul", "Bu sekmede devam eden bir giriş var.")
        if (akislar.size >= 10) throw Hata("cok_akis", "Çok fazla açık giriş var.")
        // AKIŞ, giriş sekmesi YÜKLENMEDEN kaydedilir: ilk yönlendirme bile yakalanır.
        val giris = sekmeler.yeni(a.girisAdresi, goster = !genisEkran(), yanBolmede = genisEkran())
        akislar[a.flowId] = Calisan(a, sekme.id, sekme.belgeNo, koken, giris.id)
        zamanlayiciKur()
        return tamam().put("yakalama", "tam")
    }

    /** Giriş sekmesini öne getir; kapandıysa AYNI akışla yeniden aç. */
    private fun odakla(f: Calisan): JSONObject {
        sekmeler.bul(f.girisSekmeId)?.let { sekmeler.goster(it); return tamam() }
        if (f.callback != null) return tamam()
        val giris = sekmeler.yeni(f.a.girisAdresi, goster = !genisEkran(), yanBolmede = genisEkran())
        f.girisSekmeId = giris.id
        f.sekmeKapandi = false
        return tamam().put("yenidenAcildi", true)
    }

    // ── GEZİNME: Motor her ana çerçeve gezinmesinde sorar ────────────────────

    /**
     * Giriş sekmesindeki gezinme bir dönüş mü? `true`: yüklenmesin, Gezer işledi.
     * Yalnız Gezer'in AÇTIĞI giriş sekmesine bakılır; avukatın başka bir
     * sekmede kendi açtığı UYAP girişine dokunulmaz.
     */
    fun gezinmedenOnce(sekme: Sekme, adres: String): Boolean {
        val f = akislar.values.firstOrNull { it.girisSekmeId == sekme.id && it.callback == null } ?: return false
        val st = f.a.state
        if (f.a.profil == "uets") {
            val isaret = UyapProtokol.uetsDonusu(adres, st) ?: return false
            if (f.sahipsiz) { sekme.uyapDonus = kapandiEkrani(null); return true }
            sekme.uyapDonus = if (donusuKaydet(f, isaret)) UyapDonus(UyapDonus.Tur.TAMAM, "Giriş alındı",
                "AvukatOS UETS bağlantısını sunucuda tamamlıyor. Bu sekme kendiliğinden kapanacak.")
            else kapandiEkrani(null)
            return true
        }
        if (!UyapProtokol.geriCagriyaGidiyor(adres, f.a.donusAdresi)) return false
        val u = UyapProtokol.adresCoz(adres) ?: return false
        val yedek = yedekAdres(f.a.donusAdresi, u)
        if (f.sahipsiz) { sekme.uyapDonus = kapandiEkrani(yedek); return true }
        if (u.tek("code") == null && u.tek("error") != null) {
            if (u.tek("state") != st) { sekme.uyapDonus = uyusmuyor(); return true }
            f.hata = "e-Devlet girişi tamamlanmadı. Girişi yeniden başlatabilirsiniz."
            sekmeler.bul(f.sekmeId)?.let { sekmeler.goster(it) }
            sekme.uyapDonus = UyapDonus(UyapDonus.Tur.HATA, "e-Devlet girişi tamamlanmadı",
                "AvukatOS'a dönüp girişi yeniden başlatabilirsiniz. Bu sekmeyi kapatabilirsiniz.")
            return true
        }
        val temiz = UyapProtokol.donusAdresi(adres, st, f.a.donusAdresi)
        if (temiz == null) { sekme.uyapDonus = uyusmuyor(); return true }
        sekme.uyapDonus = if (donusuKaydet(f, temiz)) UyapDonus(UyapDonus.Tur.TAMAM, "Giriş alındı",
            "AvukatOS bağlantıyı tamamlıyor. Bu sekme kendiliğinden kapanacak.")
        else kapandiEkrani(yedek)
        return true
    }

    /** Ana çerçevede yeni belge: akışı başlatan sayfa yenilendiyse akış sahipsiz kalır. */
    fun belgeDegisti(sekme: Sekme) {
        akislar.values.filter { it.sekmeId == sekme.id && !it.sahipsiz }.forEach { it.sahipsiz = true }
    }

    fun sekmeKapandi(id: Long) {
        for (f in akislar.values.toList()) {
            when {
                f.sekmeId == id -> akislar.remove(f.a.flowId)
                f.girisSekmeId != id -> Unit
                f.sahipsiz -> akislar.remove(f.a.flowId)
                f.callback == null -> f.sekmeKapandi = true
            }
        }
    }

    private fun donusuKaydet(f: Calisan, adres: String): Boolean {
        if (f.callback != null) return true
        val uygulama = sekmeler.bul(f.sekmeId)
        if (uygulama == null || kokeni(uygulama.webView?.url ?: uygulama.adres) != f.koken) {
            akislar.remove(f.a.flowId)
            return false
        }
        f.callback = adres
        sekmeler.goster(uygulama)
        bildir("e-Devlet dönüşü alındı, AvukatOS'a dönüldü.")
        return true
    }

    private fun yedekAdres(callback: String, u: UyapProtokol.Adres): String? {
        val code = u.tek("code") ?: return null
        val state = u.tek("state") ?: return null
        return "$callback?code=${java.net.URLEncoder.encode(code, Charsets.UTF_8)}" +
            "&state=${java.net.URLEncoder.encode(state, Charsets.UTF_8)}"
    }

    private fun kapandiEkrani(yedek: String?) = UyapDonus(UyapDonus.Tur.UYARI,
        "AvukatOS'taki giriş penceresi kapanmış",
        if (yedek != null) "Dönüş adresini kopyalayıp AvukatOS'taki UYAP bağlantı penceresine yapıştırın. " +
            "Pencere de kapandıysa girişi yeniden başlatın."
        else "AvukatOS'a dönüp girişi yeniden başlatın.", yedek)

    private fun uyusmuyor() = UyapDonus(UyapDonus.Tur.HATA, "Dönüş bu girişe ait değil",
        "AvukatOS'a dönüp girişi yeniden başlatın.")

    // ── SÜRE ─────────────────────────────────────────────────────────────────

    private fun temizle() {
        val simdi = System.currentTimeMillis()
        akislar.values.filter { it.a.bitis <= simdi }.forEach { akislar.remove(it.a.flowId) }
    }

    private val periyot = object : Runnable {
        override fun run() {
            temizle()
            if (akislar.isNotEmpty()) zamanlayici.postDelayed(this, 60_000)
        }
    }

    private fun zamanlayiciKur() {
        zamanlayici.removeCallbacks(periyot)
        zamanlayici.postDelayed(periyot, 60_000)
    }
}
