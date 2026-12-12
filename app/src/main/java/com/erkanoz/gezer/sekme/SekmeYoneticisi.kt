package com.erkanoz.gezer.sekme

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.Window
import android.view.WindowManager
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray
import org.json.JSONObject

private const val ONIZLEME_OLCEGI = 0.35f

/**
 * Açık sekmeler ve iki bölmeli görünüm.
 *
 * Bölmeler: `etkin` sol (ya da tek) bölmedeki sekme, `yan` sağ bölmedeki.
 * `odakYan` hangi bölmenin adres çubuğunu yönettiğini söyler. Ekran kapanınca
 * (kapak ekranı) yalnız ODAKTAKİ sekme görünür ama bölme bilgisi korunur;
 * telefon yeniden açılınca iki sayfa yerine döner.
 */
/**
 * Kayıtlı sekme çifti (çalışma alanı): iki sayfa, sol–sağ sırası, bölme oranı ve sabit bölme.
 * Örn. "Dava dosyası + UYAP evrakı". Tek dokunuşla aynı düzen geri gelir.
 */
data class CalismaSekmesi(val adres: String, val baslik: String)

data class SekmeCifti(
    val id: Long, val ad: String,
    val sol: String, val solBaslik: String,
    val sag: String, val sagBaslik: String,
    val oran: Float, val sabitSol: Boolean, val sabitSag: Boolean,
    val sabit: Boolean = false,
    val ekSekmeler: List<CalismaSekmesi> = emptyList(),
)

class SekmeYoneticisi(private val tercihler: SharedPreferences) {
    val sekmeler = mutableStateListOf<Sekme>()
    private var _etkinId by mutableLongStateOf(-1L)
    private var _yanId by mutableStateOf<Long?>(null)
    // Ekrandan çıkan sekmenin önizlemesi, HANGİ yoldan çıkarsa çıksın (sekme değişimi, açılır
    // pencere, bölme kapanması…) çıktığı anda alınır: WebView henüz yerinde ve çizilebilir.
    var etkinId: Long
        get() = _etkinId
        private set(v) { val eski = _etkinId; if (v != eski) { cikanOnizleme(eski, v); _etkinId = v } }
    var yanId: Long?
        get() = _yanId
        private set(v) { val eski = _yanId; if (v != eski) { if (eski != null) cikanOnizleme(eski, v); _yanId = v } }
    private fun cikanOnizleme(eski: Long, yeni: Long?) {
        if (eski == yeni || eski == _etkinId && eski == _yanId) return
        val s = sekmeler.firstOrNull { it.id == eski } ?: return
        if (s.webView?.isAttachedToWindow == true) onizlemeAl(s)
    }
    var odakYan by mutableStateOf(false)
    var bolmeOrani by mutableFloatStateOf(0.5f)

    private var sonId = 0L

    /** Motor bağlar: sekmenin WebView'ini kurar. */
    lateinit var webViewKur: (Sekme) -> WebView
    /** Sekme kapanınca haber verilecekler (UYAP akışları, şifre teklifleri). */
    var kapaninca: (Sekme) -> Unit = {}
    /** Son gizli sekme kapandı: gizli oturumun çerez ve verileri silinsin. */
    var gizlilerBitti: () -> Unit = {}

    /** Kapatılan sekmeler (en yeni başta): "Kapanan sekmeyi aç" ve arşiv. Gizliler girmez. */
    val kapananlar = mutableStateListOf<KapananSekme>()

    val gizliVar: Boolean get() = sekmeler.any { it.gizli }

    val etkin: Sekme? get() = sekmeler.firstOrNull { it.id == etkinId }
    val yan: Sekme? get() = yanId?.let { id -> sekmeler.firstOrNull { it.id == id } }
    val odakta: Sekme? get() = if (odakYan) yan ?: etkin else etkin
    val bolunmus: Boolean get() = yan != null

    fun bul(id: Long): Sekme? = sekmeler.firstOrNull { it.id == id }
    fun bul(webView: WebView): Sekme? = sekmeler.firstOrNull { it.webView === webView }

    /** Yeni sekme. `yanBolmede`: sağ bölmede açılır ve odak oraya geçer. */
    // ── SEKME ÇİFTLERİ ──
    val ciftler = mutableStateListOf<SekmeCifti>()
    val siraliCiftler: List<SekmeCifti> get() = ciftler.sortedByDescending { it.sabit }

    private fun sekmeAdresi(s: Sekme) = s.webView?.url ?: s.adres

    /** Şu anki iki bölmeyi çift olarak kaydet (aynı adlı varsa güncellenir). */
    fun ciftKaydet(ad: String): SekmeCifti? {
        val sol = etkin ?: return null
        val sag = yan ?: return null
        if (sol.gizli || sag.gizli) return null
        val adi = ad.trim().ifBlank { "${sol.alan.ifBlank { "Sayfa" }} + ${sag.alan.ifBlank { "Sayfa" }}" }.take(60)
        val eski = ciftler.indexOfFirst { it.ad.equals(adi, ignoreCase = true) }
        val onceki = ciftler.getOrNull(eski)
        val c = SekmeCifti(onceki?.id ?: System.currentTimeMillis(), adi,
            sekmeAdresi(sol), sol.gorunenBaslik, sekmeAdresi(sag), sag.gorunenBaslik, bolmeOrani, sol.sabit, sag.sabit,
            sabit = onceki?.sabit == true, ekSekmeler = onceki?.ekSekmeler.orEmpty())
        if (eski >= 0) ciftler[eski] = c else ciftler.add(0, c)
        ciftleriYaz()
        return c
    }

    /**
     * Çifti aç. Adresi zaten açık olan sekme yeniden kullanılır (sayfa yeniden yüklenmez,
     * kaydırma yeri korunur); yoksa arka planda açılır.
     */
    fun ciftAc(c: SekmeCifti, sagOdakli: Boolean = false) {
        fun bulYaDaAc(adres: String, haric: Long?): Sekme =
            sekmeler.firstOrNull { !it.gizli && it.id != haric && sekmeAdresi(it) == adres }
                ?: sekmeler.firstOrNull { !it.gizli && it.id != haric && sekmeAdresi(it).substringBefore('#') == adres.substringBefore('#') }
                ?: yeni(adres, goster = false)
        onizlemeAl(odakta)
        val sol = bulYaDaAc(c.sol, null)
        val sag = bulYaDaAc(c.sag, sol.id)
        _buyuk = 0
        etkinId = sol.id; yanId = sag.id; odakYan = sagOdakli
        bolmeOrani = c.oran.coerceIn(0.2f, 0.8f)
        sol.sabit = c.sabitSol; sag.sabit = c.sabitSag
        val simdi = System.currentTimeMillis()
        sol.sonKullanim = simdi; sag.sonKullanim = simdi
        c.ekSekmeler.forEach { ek ->
            if (ek.adres.substringBefore('#') != c.sol.substringBefore('#') &&
                ek.adres.substringBefore('#') != c.sag.substringBefore('#') && calismaAdresiMi(ek.adres)) {
                bulYaDaAc(ek.adres, null).let { if (it.baslik.isBlank()) it.baslik = ek.baslik }
            }
        }
        // Sıra kaydedildiği an en üste: başlangıç sayfasında son kullanılan önde.
        ciftler.indexOfFirst { it.id == c.id }.takeIf { it > 0 }?.let { ciftler.add(0, ciftler.removeAt(it)); ciftleriYaz() }
        kaydet()
    }

    fun ciftSil(c: SekmeCifti) { ciftler.removeAll { it.id == c.id }; ciftleriYaz() }

    fun ciftSabitle(id: Long, sabit: Boolean) {
        val i = ciftler.indexOfFirst { it.id == id }
        if (i < 0 || ciftler[i].sabit == sabit) return
        ciftler[i] = ciftler[i].copy(sabit = sabit)
        ciftleriYaz()
    }

    fun ciftAdlandir(c: SekmeCifti, ad: String) {
        val i = ciftler.indexOfFirst { it.id == c.id }
        if (i >= 0 && ad.isNotBlank()) { ciftler[i] = ciftler[i].copy(ad = ad.trim().take(60)); ciftleriYaz() }
    }

    fun ciftAdaylari(c: SekmeCifti): List<CalismaSekmesi> =
        (sekmeler.filter { !it.gizli }.map { CalismaSekmesi(sekmeAdresi(it), it.gorunenBaslik) } + c.ekSekmeler)
            .filter { calismaAdresiMi(it.adres) && it.adres.substringBefore('#') != c.sol.substringBefore('#') &&
                it.adres.substringBefore('#') != c.sag.substringBefore('#') }.distinctBy { it.adres }

    fun ciftSekmeleriniKaydet(c: SekmeCifti, secilenler: Set<String>) {
        val i = ciftler.indexOfFirst { it.id == c.id }
        if (i < 0) return
        val mevcut = ciftler[i]
        ciftler[i] = mevcut.copy(ekSekmeler = ciftAdaylari(mevcut).filter { it.adres in secilenler }.take(30))
        ciftleriYaz()
    }

    private fun calismaAdresiMi(adres: String) =
        adres.startsWith("https://") || adres.startsWith("http://") || yerelArsiv(adres)

    /** Ekrandaki iki bölme bir kayıtlı çiftle aynı mı (yerleşim panelinde "kayıtlı" göstermek için). */
    fun ekrandakiCift(): SekmeCifti? {
        val sol = etkin?.let(::sekmeAdresi) ?: return null
        val sag = yan?.let(::sekmeAdresi) ?: return null
        return ciftler.firstOrNull { it.sol == sol && it.sag == sag }
    }

    private fun ciftleriYaz() {
        val d = JSONArray()
        ciftler.forEach { c ->
            d.put(JSONObject().put("id", c.id).put("ad", c.ad).put("sol", c.sol).put("solB", c.solBaslik)
                .put("sag", c.sag).put("sagB", c.sagBaslik).put("oran", c.oran.toDouble())
                .put("sabitSol", c.sabitSol).put("sabitSag", c.sabitSag).put("sabit", c.sabit)
                .put("ekSekmeler", JSONArray(c.ekSekmeler.map { JSONObject().put("adres", it.adres).put("baslik", it.baslik) })))
        }
        tercihler.edit().putString("ciftler", d.toString()).apply()
    }

    private fun ciftleriOku() {
        val d = runCatching { JSONArray(tercihler.getString("ciftler", "[]")) }.getOrNull() ?: return
        for (i in 0 until d.length()) {
            val o = d.optJSONObject(i) ?: continue
            val ekler = o.optJSONArray("ekSekmeler")
            val ekSekmeler = (0 until (ekler?.length() ?: 0).coerceAtMost(30)).mapNotNull { j ->
                val ek = ekler?.optJSONObject(j) ?: return@mapNotNull null
                val adres = ek.optString("adres").takeIf(::calismaAdresiMi) ?: return@mapNotNull null
                CalismaSekmesi(adres, ek.optString("baslik").take(240))
            }
            ciftler.add(SekmeCifti(o.optLong("id"), o.optString("ad"), o.optString("sol"), o.optString("solB"),
                o.optString("sag"), o.optString("sagB"), o.optDouble("oran", 0.5).toFloat(),
                o.optBoolean("sabitSol"), o.optBoolean("sabitSag"), sabit = o.optBoolean("sabit"), ekSekmeler = ekSekmeler))
        }
    }

    /** Kayıtlı `file://` adresi geri açılabilecek bir çevrimdışı sayfa mı (Motor denetler). */
    var yerelArsiv: (String) -> Boolean = { false }

    /** Gizli sekme açılamadı (WebView ayrı profili desteklemiyor): kullanıcıya söylenir. */
    var gizliDesteklenmiyor: (() -> Unit)? = null

    /** Gizli sekme yalnız WebView ayrı profil (çerez/depolama) verebiliyorsa açılır. */
    val gizliDestekli: Boolean by lazy {
        runCatching { androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.MULTI_PROFILE) }.getOrDefault(false)
    }

    fun yeni(adres: String = "", goster: Boolean = true, yanBolmede: Boolean = false, gizli: Boolean = false): Sekme {
        // Ayrı profil yoksa bağlantıyı normal profilde yükleme.
        if (gizli && !gizliDestekli) {
            gizliDesteklenmiyor?.invoke()
            return yeni(goster = goster, yanBolmede = yanBolmede)
        }
        val s = Sekme(++sonId, adres, gizli)
        // Bir gruptaki sayfadan açılan bağlantı aynı gruba girer (boş yeni sekme girmez).
        if (!gizli && adres.isNotBlank()) s.grup = odakta?.takeIf { !it.gizli }?.grup
        val sira = odakta?.let { sekmeler.indexOf(it) + 1 } ?: sekmeler.size
        sekmeler.add(sira.coerceIn(0, sekmeler.size), s)
        when {
            yanBolmede -> { onizlemeAl(yan); yanId = s.id; odakYan = true }
            goster || etkinId == -1L -> goster(s)
        }
        kaydet()
        return s
    }

    /**
     * Ekran bölünmüşken bir sayfanın açtığı pencere (önizleme, kaynak): açan sayfanın
     * KARŞI bölmesine konur ve odak oraya geçer; açan sayfa (ör. dava dosyası) yerinde kalır.
     */
    fun karsiBolmeyeKoy(s: Sekme, kaynak: Sekme?) {
        if (kaynak == null) { goster(s); return }
        if (!bolunmus && kaynak.id != etkinId) { goster(s); return }
        if (kaynak.id == yanId) { onizlemeAl(etkin); etkinId = s.id; odakYan = false }
        else { onizlemeAl(yan); yanId = s.id; odakYan = true }
        kaydet()
    }

    /** Sekmeyi göster: bölmelerden birinde zaten varsa yalnız odak oraya geçer. */
    fun goster(s: Sekme) {
        val simdi = System.currentTimeMillis()
        s.sonKullanim = simdi
        etkin?.sonKullanim = simdi
        yan?.sonKullanim = simdi
        when (s.id) {
            etkinId -> odakYan = false
            yanId -> odakYan = true
            else -> {
                onizlemeAl(odakta)
                if (yan != null && odakYan) yanId = s.id else { etkinId = s.id; odakYan = false }
            }
        }
    }

    /** Dokunulan bölmeye odaklan (WebView'e dokunuş). */
    fun bolmeyeOdaklan(s: Sekme) {
        if (s.id == yanId) odakYan = true else if (s.id == etkinId) odakYan = false
    }

    fun odaktaBaslangicaDon() {
        val s = odakta ?: return
        if (s.baslangicSayfasi) return
        val bos = sekmeler.firstOrNull {
            it.baslangicSayfasi && it.gizli == s.gizli && it.id != etkinId && it.id != yanId
        }
        if (bos != null) { goster(bos); kaydet() } else yeni(gizli = s.gizli)
    }

    fun kapat(s: Sekme, arsive: Boolean = false) {
        val sira = sekmeler.indexOf(s)
        if (sira < 0) return
        val adres = s.webView?.url ?: s.adres
        if (!s.gizli && adres.startsWith("http")) {
            kapananlar.removeAll { it.adres == adres }
            kapananlar.add(0, KapananSekme(adres, s.gorunenBaslik, System.currentTimeMillis(), arsive))
            while (kapananlar.size > 60) kapananlar.removeAt(kapananlar.lastIndex)
        }
        sekmeler.removeAt(sira)
        when (s.id) {
            yanId -> { yanId = null; odakYan = false }
            etkinId -> {
                val yedek = yan ?: sekmeler.getOrNull(sira.coerceAtMost(sekmeler.size - 1))
                if (yedek != null && yedek.id == yanId) { yanId = null }
                etkinId = yedek?.id ?: -1L
                odakYan = false
            }
        }
        kapaninca(s)
        s.webView?.let { wv ->
            (wv.parent as? android.view.ViewGroup)?.removeView(wv)
            wv.stopLoading()
            wv.destroy()
        }
        s.webView = null
        if (s.gizli && !gizliVar) gizlilerBitti()
        if (sekmeler.isEmpty()) yeni()
        else if (etkin == null) goster(sekmeler.first())
        kaydet()
    }

    fun tumunuKapat() = sekmeler.toList().forEach { kapat(it) }

    /** Grup adları, sekme sırasıyla. */
    val gruplar: List<String> get() = sekmeler.mapNotNull { it.grup }.distinct()
    /** Sekme seçicide kapalı (daraltılmış) gruplar. */
    val kapaliGruplar = androidx.compose.runtime.mutableStateListOf<String>()

    /** Sekmeyi gruba al (null: gruptan çıkar). Grup üyeleri listede yan yana durur. */
    fun grubaAl(s: Sekme, grup: String?) {
        s.grup = grup?.trim()?.ifBlank { null }
        val g = s.grup
        if (g != null) {
            val son = sekmeler.indexOfLast { it.grup == g && it.id != s.id }
            if (son >= 0) {
                sekmeler.remove(s)
                sekmeler.add((sekmeler.indexOfLast { it.grup == g } + 1).coerceIn(0, sekmeler.size), s)
            }
        }
        kaydet()
    }

    fun grubuKapat(grup: String) = sekmeler.filter { it.grup == grup }.forEach { kapat(it) }

    fun gizlileriKapat() = sekmeler.filter { it.gizli }.forEach { kapat(it) }

    /** En son kapatılan sekmeyi (ya da verileni) yeniden aç. */
    fun geriAc(k: KapananSekme? = kapananlar.firstOrNull()) {
        k ?: return
        kapananlar.remove(k)
        yeni(k.adres)
    }

    /**
     * `gun` gündür gösterilmeyen sekmeleri arşive kaldırır (kapananlar listesine,
     * "arşiv" işaretiyle). Ekranda olanlara dokunulmaz. Döner: kaç sekme.
     */
    fun arsivle(gun: Int): Int {
        if (gun <= 0) return 0
        val sinir = System.currentTimeMillis() - gun * 86_400_000L
        val eski = sekmeler.filter { !it.gizli && it.id != etkinId && it.id != yanId && it.sonKullanim < sinir }
        eski.forEach { kapat(it, arsive = true) }
        return eski.size
    }

    /** İki bölme. Sağa verilen sekme yoksa sağda boş sekme açılır. */
    fun yanYanaAc(s: Sekme? = null) {
        val aday = s?.takeIf { it.id != etkinId }
        if (aday != null) { onizlemeAl(yan); yanId = aday.id; odakYan = true; return }
        if (yan == null) yeni(yanBolmede = true)
    }

    /**
     * Sürükle-bırak: sekme ekranın soluna ya da sağına bırakıldı. Öteki yarıda
     * şu an odaktaki sekme kalır (o da aynı sekmeyse başka biri ya da boş sekme).
     */
    fun yanYanaYerlestir(s: Sekme, solda: Boolean) {
        val oteki = listOf(odakta, etkin, yan).firstOrNull { it != null && it.id != s.id }
            ?: sekmeler.firstOrNull { it.id != s.id }
            ?: Sekme(++sonId, "").also { sekmeler.add(it) }
        if (solda) ikiSekmeyiYerlestir(s, oteki, sagOdakli = false)
        else ikiSekmeyiYerlestir(oteki, s, sagOdakli = true)
    }

    fun ikiSekmeyiYerlestir(sol: Sekme, sag: Sekme, sagOdakli: Boolean = false) {
        if (sol.id == sag.id || sol !in sekmeler || sag !in sekmeler) return
        onizlemeAl(odakta)
        buyuk = 0
        etkinId = sol.id
        yanId = sag.id
        odakYan = sagOdakli
        kaydet()
    }

    /** Bağlantıyı öteki bölmede aç; bölme yoksa yan bölme kurulur. */
    fun karsiBolmedeAc(kaynak: Sekme, adres: String) {
        val karsi = when (kaynak.id) { etkinId -> yan; yanId -> etkin; else -> null }
        if (karsi?.gizli == kaynak.gizli) {
            ac(karsi, adres)
            bolmeyeOdaklan(karsi)
        } else karsiBolmeyeKoy(yeni(adres, goster = false, gizli = kaynak.gizli), kaynak)
    }

    fun yanYanaKapat() {
        if (odakYan) yan?.let { etkinId = it.id }
        yanId = null
        odakYan = false
    }

    /**
     * Geçici büyütme (iki bölme korunur): 0 yok, 1 sol bölme tam ekran, 2 sağ bölme tam ekran.
     * Ayırıcıyı hızla bir yana fırlatınca ya da çift dokununca; kenardaki tutamakla geri döner.
     */
    private var _buyuk by androidx.compose.runtime.mutableIntStateOf(0)
    var buyuk: Int
        get() = if (bolunmus) _buyuk else 0
        set(d) {
            _buyuk = d
            // Öne çıkan bölme odak alır (adres çubuğu, menü onu yönetir).
            if (d == 1) odakYan = false else if (d == 2) odakYan = true
        }

    /** Odaktaki dışında, en son kullanılan sayfa (yan bölme için akıllı seçim). */
    fun sonKullanilanDiger(): Sekme? = sekmeler.filter { it.id != etkinId && it.id != yanId && !it.gizli && it.adres.startsWith("http") }
        .maxByOrNull { it.sonKullanim }

    /** Yerleşim panelinden: iki bölme bu oranla (yoksa son kullanılan sayfa yana açılır). */
    fun yerlesimUygula(oran: Float) {
        buyuk = 0
        if (!bolunmus) yanYanaAc(sonKullanilanDiger())
        bolmeOrani = oran
        kaydet()
    }

    /** Yan bölmeye bu sekmeyi koy (yoksa iki bölme aç). */
    fun yanaKoy(s: Sekme) {
        buyuk = 0
        if (s.id == etkinId) { bolmeleriDegistir(); return }
        onizlemeAl(yan); yanId = s.id; odakYan = true
        kaydet()
    }

    /** Tek bölmeye dön: `sagKalsin` ise sağdaki sekme kalır, değilse soldaki. */
    fun tekBolme(sagKalsin: Boolean) {
        buyuk = 0
        val y = yan ?: return
        if (sagKalsin) etkinId = y.id
        yanId = null
        odakYan = false
        kaydet()
    }

    fun bolmeleriDegistir() {
        val y = yanId ?: return
        yanId = etkinId
        etkinId = y
        odakYan = !odakYan
    }

    /** Adres çubuğunu kaydırma: listede bir önceki/sonraki sekme. */
    fun komsuyaGec(yon: Int) {
        val su = odakta ?: return
        val i = sekmeler.indexOf(su)
        val hedef = sekmeler.getOrNull(i + yon) ?: return
        goster(hedef)
    }

    /** Uyutulan sekmenin WebView'i bırakılırken (Motor kendi kayıtlarını siler). */
    var uyuyunca: (WebView) -> Unit = {}

    /**
     * Sekmeyi uyut: önizlemesi, geçmişi ve kaydırma yeri saklanır, WebView yok edilir
     * (bellek boşalır). Ekrandaki sekmeler uyutulmaz.
     */
    fun uyut(s: Sekme) {
        val wv = s.webView ?: return
        if (s.id == etkinId || s.id == yanId) return
        if (s.onizleme == null) onizlemeAl(s)
        val b = android.os.Bundle()
        s.uykuDurumu = runCatching { wv.saveState(b) }.getOrNull()?.let { b }
        s.uykuKaydirma = wv.scrollY
        wv.url?.takeIf { it.isNotBlank() }?.let { s.adres = it }
        s.bekleyenAdres = s.adres.ifBlank { null }
        uyuyunca(wv)
        (wv.parent as? android.view.ViewGroup)?.removeView(wv)
        wv.stopLoading()
        wv.destroy()
        s.webView = null
        s.kurulumNo++
        s.uyuyor = true
    }

    /**
     * Uyutulacak sekmeler: ekranda olmayan, `bosta` süresidir kullanılmayan ya da canlı sayısı
     * `canliEnCok`u aşan (en eski önce) ve `uygun` olanlar.
     */
    fun uykuAdaylari(bosta: Long, canliEnCok: Int, uygun: (Sekme) -> Boolean): List<Sekme> {
        val simdi = System.currentTimeMillis()
        val canli = sekmeler.filter { it.webView != null && it.id != etkinId && it.id != yanId }.sortedBy { it.sonKullanim }
        val fazla = (canli.size - canliEnCok).coerceAtLeast(0)
        return canli.filterIndexed { i, s -> (i < fazla || simdi - s.sonKullanim > bosta) && uygun(s) }
    }

    /** WebView yoksa kur ve bekleyen adresi yükle. */
    fun hazirla(s: Sekme): WebView {
        s.webView?.let { return it }
        val wv = webViewKur(s)
        s.webView = wv
        s.uyuyor = false
        // Uyutulmuş sekme: geçmişiyle geri gelir (geri tuşu çalışır); kaydırma yeri sayfa bitince verilir.
        val durum = s.uykuDurumu
        s.uykuDurumu = null
        if (durum != null && runCatching { wv.restoreState(durum) }.getOrNull() != null) {
            s.bekleyenAdres = null
            return wv
        }
        s.bekleyenAdres?.let { wv.loadUrl(it) }
        s.bekleyenAdres = null
        return wv
    }

    fun ac(s: Sekme, adres: String) {
        s.pdfGecmisi.clear()
        s.uykuKaydirma = 0
        s.uykuDurumu = null
        s.adres = adres
        if (s.webView == null) { s.bekleyenAdres = adres; hazirla(s) } else s.webView?.loadUrl(adres)
    }

    fun pdfIlerle(s: Sekme, adres: String) {
        if (s.adres.substringBefore('#') != adres.substringBefore('#')) {
            s.pdfGecmisi.add(s.adres)
            if (s.pdfGecmisi.size > 20) s.pdfGecmisi.removeAt(0)
        }
        s.adres = adres
        s.kurulumNo++
        kaydet()
    }

    fun pdfGeri(s: Sekme): Boolean {
        while (s.pdfGecmisi.isNotEmpty()) {
            val adres = s.pdfGecmisi.removeAt(s.pdfGecmisi.lastIndex)
            if (!yerelArsiv(adres)) continue
            s.adres = adres
            s.kurulumNo++
            kaydet()
            return true
        }
        return false
    }

    /** Sekme geçişindeki küçük resim için sayfanın anlık görüntüsü. */
    fun onizlemeAl(s: Sekme?) {
        val wv = s?.webView ?: return
        if (wv.width <= 0 || wv.height <= 0) return
        // Aynı sekme art arda (ör. hem açık çağrı hem ekrandan çıkış) iki kez çizilmesin.
        val simdi = SystemClock.uptimeMillis()
        if (s.onizleme != null && simdi - s.onizlemeZamani < 400) return
        runCatching {
            val olcek = ONIZLEME_OLCEGI
            val bmp = Bitmap.createBitmap((wv.width * olcek).toInt().coerceAtLeast(1),
                (wv.height * olcek).toInt().coerceAtLeast(1), Bitmap.Config.RGB_565)
            val c = Canvas(bmp)
            c.scale(olcek, olcek)
            c.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(c)
            s.onizleme = bmp.asImageBitmap()
            s.onizlemeZamani = simdi
        }
    }

    /** Seçici açıldığında görünür sayfayı yeniden çizdirmeden pencerenin mevcut karesini kopyala. */
    fun gorunenOnizlemeyiAl(pencere: Window, s: Sekme?) {
        val wv = s?.webView ?: return
        if (!wv.isAttachedToWindow || s.gizli || pencere.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0) return
        val alan = Rect()
        if (!wv.getGlobalVisibleRect(alan)) return
        // getGlobalVisibleRect kök görünüm koordinatı verir; PixelCopy pencere koordinatı bekler.
        val kok = wv.rootView
        val konum = IntArray(2).also { kok.getLocationInWindow(it) }
        alan.offset(konum[0], konum[1])
        val adres = wv.url
        val simdi = SystemClock.uptimeMillis()
        val olcek = ONIZLEME_OLCEGI
        val bmp = Bitmap.createBitmap((alan.width() * olcek).toInt().coerceAtLeast(1),
            (alan.height() * olcek).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        runCatching {
            PixelCopy.request(pencere, alan, bmp, { sonuc ->
                if (sonuc == PixelCopy.SUCCESS && s.webView === wv && wv.url == adres && s.onizlemeZamani <= simdi) {
                    s.onizleme = bmp.asImageBitmap()
                    s.onizlemeZamani = simdi
                } else bmp.recycle()
            }, Handler(Looper.getMainLooper()))
        }.onFailure { bmp.recycle() }
    }

    // ── KALICILIK: yalnız adresler ve düzen; sayfa içeriği WebView'in işidir. ──

    fun kaydet() {
        // Gizli sekmeler diske hiç yazılmaz.
        val kalici = sekmeler.filter { !it.gizli }
        val dizi = JSONArray()
        val zamanlar = JSONArray()
        val gruplar = JSONArray()
        val sabitler = JSONArray()
        val kimlikler = JSONArray()
        val basliklar = JSONArray()
        val kaydirmalar = JSONArray()
        val pdfGecmisleri = JSONArray()
        kalici.forEach {
            dizi.put(it.webView?.url ?: it.adres)
            zamanlar.put(it.sonKullanim)
            gruplar.put(it.grup.orEmpty())
            sabitler.put(it.sabit)
            kimlikler.put(it.id)
            basliklar.put(it.baslik.take(240))
            kaydirmalar.put(it.uykuKaydirma.takeIf { y -> y > 0 } ?: it.webView?.scrollY ?: 0)
            pdfGecmisleri.put(JSONArray(it.pdfGecmisi.takeLast(20)))
        }
        val kapanan = JSONArray()
        kapananlar.forEach { kapanan.put(JSONObject().put("a", it.adres).put("b", it.baslik).put("z", it.zaman).put("r", it.arsiv)) }
        val o = JSONObject()
            .put("sekmeler", dizi)
            .put("zamanlar", zamanlar)
            .put("gruplar", gruplar)
            .put("sabitler", sabitler)
            .put("kimlikler", kimlikler)
            .put("basliklar", basliklar)
            .put("kaydirmalar", kaydirmalar)
            .put("pdfGecmisleri", pdfGecmisleri)
            .put("kapanan", kapanan)
            .put("etkin", kalici.indexOfFirst { it.id == etkinId })
            .put("yan", kalici.indexOfFirst { it.id == yanId })
            .put("odakYan", odakYan)
            .put("oran", bolmeOrani.toDouble())
        tercihler.edit().putString("sekmeler", o.toString()).apply()
    }

    fun geriYukle() {
        ciftleriOku()
        val ham = tercihler.getString("sekmeler", null)
        runCatching {
            val o = JSONObject(ham ?: return@runCatching)
            val dizi = o.getJSONArray("sekmeler")
            val zamanlar = o.optJSONArray("zamanlar")
            val gruplar = o.optJSONArray("gruplar")
            val sabitler = o.optJSONArray("sabitler")
            val kimlikler = o.optJSONArray("kimlikler")
            val basliklar = o.optJSONArray("basliklar")
            val kaydirmalar = o.optJSONArray("kaydirmalar")
            val pdfGecmisleri = o.optJSONArray("pdfGecmisleri")
            val kullanilan = hashSetOf<Long>()
            sonId = maxOf(sonId, (0 until dizi.length()).maxOfOrNull { kimlikler?.optLong(it) ?: 0L } ?: 0L)
            for (i in 0 until dizi.length()) {
                // Web sayfaları ve İndirmeler'deki çevrimdışı sayfalar (.mht) geri açılır.
                val adres = dizi.optString(i).takeIf { it.startsWith("http") || yerelArsiv(it) }.orEmpty()
                val id = kimlikler?.optLong(i)?.takeIf { it > 0 && kullanilan.add(it) } ?: (++sonId).also { kullanilan.add(it) }
                sekmeler.add(Sekme(id, adres).apply {
                    zamanlar?.optLong(i)?.takeIf { it > 0 }?.let { sonKullanim = it }
                    grup = gruplar?.optString(i)?.takeIf { it.isNotBlank() }
                    sabit = sabitler?.optBoolean(i) == true
                    if (adres.isNotBlank()) {
                        baslik = basliklar?.optString(i).orEmpty()
                        uykuKaydirma = kaydirmalar?.optInt(i)?.coerceAtLeast(0) ?: 0
                        val pdfler = pdfGecmisleri?.optJSONArray(i)
                        if (pdfler != null) repeat(pdfler.length().coerceAtMost(20)) { j ->
                            pdfler.optString(j).takeIf { it.startsWith("gezer-pdf:") && yerelArsiv(it) }?.let(pdfGecmisi::add)
                        }
                    }
                })
            }
            o.optJSONArray("kapanan")?.let { k ->
                for (i in 0 until k.length()) {
                    val x = k.getJSONObject(i)
                    kapananlar.add(KapananSekme(x.getString("a"), x.optString("b"), x.optLong("z"), x.optBoolean("r")))
                }
            }
            sekmeler.getOrNull(o.optInt("etkin", 0))?.let { etkinId = it.id }
            sekmeler.getOrNull(o.optInt("yan", -1))?.takeIf { it.id != etkinId }?.let { yanId = it.id }
            odakYan = yanId != null && o.optBoolean("odakYan")
            bolmeOrani = o.optDouble("oran", 0.5).toFloat().coerceIn(0.25f, 0.75f)
        }
        if (sekmeler.isEmpty()) yeni()
        if (etkin == null) goster(sekmeler.first())
    }
}

/** Kapatılan ya da arşive kaldırılan sekme. */
data class KapananSekme(val adres: String, val baslik: String, val zaman: Long, val arsiv: Boolean = false)
