package com.erkanoz.gezer

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.material.icons.filled.Language
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.erkanoz.gezer.ayar.BaglantiAcma
import com.erkanoz.gezer.izin.SiteIzni
import com.erkanoz.gezer.kasa.DoldurTeklifi
import com.erkanoz.gezer.kasa.Kayit
import com.erkanoz.gezer.kasa.KayitBildirimi
import com.erkanoz.gezer.sekme.Sekme
import com.erkanoz.gezer.sekme.SekmeYoneticisi
import com.erkanoz.gezer.sekme.alanAdi
import com.erkanoz.gezer.sekme.kokeni
import com.erkanoz.gezer.uyap.UyapKoprusu
import org.json.JSONObject
import java.security.MessageDigest
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope

/**
 * Sekmelerin WebView'lerini kurar ve sayfa olaylarını Gezer'in parçalarına
 * dağıtır: gezinme (UYAP dönüşü, dış uygulamalar), indirmeler, açılır
 * pencereler, dosya seçimi, tam ekran video, giriş formları.
 */
class Motor(
    private val e: MainActivity,
    private val sekmeler: SekmeYoneticisi,
    private val uyap: UyapKoprusu,
    private val app: GezerApp,
) {
    private val formBetigi = e.assets.open("form.js").bufferedReader().use { it.readText() }
    private val okumaBetigi = e.assets.open("okuma.js").bufferedReader().use { it.readText() }
    private val vurguBetigi = e.assets.open("vurgu.js").bufferedReader().use { it.readText() }
    private val indirBetigi = e.assets.open("indir.js").bufferedReader().use { it.readText() }

    /**
     * Chrome'un mobil kimliği. WebView kendini "; wv" ile tanıtır ve bazı
     * siteler (Google girişi gibi) gömülü tarayıcıya giriş izni vermez.
     */
    val kimlik: String = WebSettings.getDefaultUserAgent(e)
        .replace("; wv)", ")")
        .replace(Regex("Version/\\d+(\\.\\d+)* "), "")

    /** "Masaüstü sitesi iste": aynı Chrome sürümü, Linux masaüstü kimliği. */
    val masaustuKimlik: String = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" +
        (Regex("Chrome/([\\d.]+)").find(kimlik)?.groupValues?.get(1) ?: "140.0.0.0") + " Safari/537.36"

    /**
     * WebView → engelleyicinin bakacağı sayfa sitesi (engelleme kapalıysa yok).
     * `shouldInterceptRequest` arka planda çalışır, WebView'e oradan dokunulamaz; bu yüzden ayrı tutulur.
     */
    private val engelSitesi = java.util.concurrent.ConcurrentHashMap<WebView, String>()
    private val formBetikleri = mutableMapOf<WebView, androidx.webkit.ScriptHandler>()
    private val dusukBellek by lazy { e.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice == true }
    private val ana = Handler(Looper.getMainLooper())

    companion object { const val GIZLI_PROFIL = "gizli" }

    private var dosyaGeriDonus: ValueCallback<Array<Uri>>? = null
    /**
     * Site + kullanıcı → kasadaki GÜNCEL şifrenin özeti (bu oturumda doldurulan/kaydedilen).
     * Aynı şifre yeniden gönderilince boşuna kaydetmemek için; şifre değişince eşleşmez.
     */
    private val bilinen = mutableMapOf<String, String>()
    private fun hesap(koken: String, kullanici: String) = "$koken\u0000$kullanici"

    /** Son dokunuşun başladığı yükseklik (aşağı çekişi ölçmek için). */
    private var basY = 0f
    /** Parmağın son yüksekliği; sayfa üstten taştığı anki yükseklik (yenileme çekişi buradan ölçülür). */
    private var sonY = 0f
    internal var tasmaY = 0f

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    fun kur(s: Sekme): WebView {
        // WebView sitelere "prefers-color-scheme"i bağlamın temasından (isLightTheme) bildirir.
        // Uygulamanın teması koyu olduğu için açık bir tema sarmalayıcısı verilir; yoksa
        // koyu görünümü olan her site (Google gibi) kendiliğinden koyu açılır.
        val koyu = e.koyuTema && app.ayarlar.sayfaKoyu
        val wv = GezerWebView(android.view.ContextThemeWrapper(e,
            if (koyu) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar), s)
        // Gizli sekme: ayrı profil (kendi çerezleri, depolaması, önbelleği). Başka hiçbir şeyden ÖNCE.
        if (s.gizli) {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                androidx.webkit.ProfileStore.getInstance().getOrCreateProfile(GIZLI_PROFIL)
                WebViewCompat.setProfile(wv, GIZLI_PROFIL)
            } else {
                // Buraya yalnız eski kayıttan geri yüklenen gizli sekme düşebilir: normal oturuma bağlanmasın.
                error("Gizli sekme ayrı profil olmadan açılamaz")
            }
        }
        with(wv.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            // Chrome'un kuralı: sessiz otomatik oynatma serbest (video önizlemeleri), sesli olanı
            // kullanıcı etkileşimine kadar OYNATMA_BETIGI durdurur. Betik kurulamazsa eski sıkı kural kalır.
            mediaPlaybackRequiresUserGesture = !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
            // Dosya erişimi yalnız İndirmeler'deki çevrimdışı sayfa (.mht) açan sekmede.
            allowFileAccess = arsivAdresiMi(s.adres)
            allowContentAccess = false
            userAgentString = if (s.masaustu) masaustuKimlik else kimlik
            if (s.gizli && !WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) cacheMode = WebSettings.LOAD_NO_CACHE
        }
        // Geçiş anahtarları (passkey): sitenin WebAuthn isteği Android'in kimlik yöneticisine gider
        // (Google Şifre Yöneticisi, Samsung Pass, Bitwarden...). Açık değilse "Geçiş anahtarı kullan" düğmesi hiçbir şey yapmaz.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_AUTHENTICATION))
            androidx.webkit.WebSettingsCompat.setWebAuthenticationSupport(wv.settings,
                androidx.webkit.WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_BROWSER)
        cerezTercihiniUygula(wv, s, s.adres)
        otomatikDoldurmaUygula(wv, s)
        kimlikBilgisi(wv)
        hizAyarlari(wv, s)
        temaUygula(wv)
        wv.webViewClient = Istemci()
        wv.webChromeClient = KromIstemci(s)
        wv.setFindListener { etkin, toplam, _ -> s.bulSonuc = (if (toplam == 0) 0 else etkin + 1) to toplam }
        wv.setDownloadListener { adres, ua, tanim, tur, _ ->
            bildirimIzni()
            val i = app.indirmeler.baslat(adres, ua ?: kimlik, tanim, tur, s.adres, cerez = cerez(s, adres), gizli = s.gizli)
            e.bildir(if (i == null) "Bu indirme türü henüz desteklenmiyor." else "İndiriliyor: ${i.dosyaAdi}")
            // Yalnız bu dosya için açılmış boş sekme (geçmişi yok, adresi dosyanın kendisi) kapanır:
            // yoksa uygulama yeniden açılınca sayfa yeniden yüklenip dosya tekrar inerdi (Chrome da kapatır).
            if (i != null && !wv.canGoBack() && (s.adres == adres || wv.url.isNullOrBlank() || wv.url == adres || wv.url == "about:blank"))
                wv.post { if (sekmeler.sekmeler.contains(s)) sekmeler.kapat(s) }
        }
        // Bölünmüş görünümde dokunulan bölme odak alır (adres çubuğu onu yönetir).
        wv.setOnTouchListener { _, olay ->
            // Uzun basma menüsü parmak ekrandayken açıldı: kaydırıp bırakmak menüden seçer.
            if (menuDokunus(olay)) { if (olay.actionMasked != MotionEvent.ACTION_DOWN) e.parmakBasili = false; return@setOnTouchListener true }
            // Yüzen çubuk yalnız odaktaki bölmenin dokunuşunu izler.
            if (olay.actionMasked == MotionEvent.ACTION_DOWN) sekmeler.bul(wv)?.let { sekmeler.bolmeyeOdaklan(it) }
            if (sekmeler.odakta?.webView === wv) e.cubukDokunus(olay, wv)
            when (olay.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    e.parmakBasili = true; basY = olay.y; sonY = olay.y
                    sekmeler.bul(wv)?.let { sekmeler.bolmeyeOdaklan(it); it.usttenTasti = false; it.cekis = 0f }
                }
                MotionEvent.ACTION_MOVE -> {
                    val fark = olay.y - basY
                    sonY = olay.y
                    val yog = wv.resources.displayMetrics.density
                    // Yazı alanı odaktayken belirgin aşağı çekiş: yazma bitti sayılır (klavye zaten inmiştir).
                    if (e.sayfadaYaziliyor && fark > 96 * yog) e.sayfadaYaziliyor = false
                    // Aşağı çekip yenileme: yalnız sayfa en üstten taştıysa (harita gibi sürüklenen sayfalar taşmaz).
                    // Yalnız sayfa en üste dayandıktan SONRA çekilen yol sayılır; 200 dp'de dolar.
                    sekmeler.bul(wv)?.let { s ->
                        if (s.usttenTasti) {
                            s.cekis = ((olay.y - tasmaY) / (200 * yog)).coerceIn(0f, 1.2f)
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    e.parmakBasili = false
                    sekmeler.bul(wv)?.let { s ->
                        if (olay.actionMasked == MotionEvent.ACTION_UP && s.cekis >= 1f) wv.reload()
                        s.cekis = 0f; s.usttenTasti = false
                    }
                }
            }
            // Üst çubuk kipinde sayfa çubukla birlikte kayar. Görünüm bir kare geriden yerleşir:
            // dokunuşu sayfanın OLMASI gereken yerine göre ver ki içerik parmağı birebir izlesin
            // (çubuk çekilirken sayfa kaymaz, çubukla birlikte yukarı çıkar; Chrome gibi).
            sekmeler.bul(wv)?.let { s ->
                if (s.kaymaUst > 0) {
                    val hedef = if (s.kaymaSabit) s.kaymaUst else Math.round(s.kaymaUst * (1f - s.cubukK))
                    if (hedef != s.sayfaKaymasi) olay.offsetLocation(0f, (s.sayfaKaymasi - hedef).toFloat())
                }
            }
            if (olay.actionMasked == MotionEvent.ACTION_DOWN) {
                dokunusNo++
                dokunulanSekmeId = s.id
                yerelDokunX = olay.x
                yerelDokunY = olay.y
            }
            false
        }
        wv.setOnLongClickListener { uzunBasma(wv) }
        wv.setOnScrollChangeListener { _, _, y, _, eskiY ->
            if (sekmeler.odakta?.webView === wv) e.cubukKaydirma((y - eskiY).toFloat())
        }
        uyap.kur(wv)
        e.avukatos.kur(wv)
        kaydirmaIzleyicisiniKur(wv)
        indirmeYakalayicisiniKur(wv)
        videoKanaliniKur(wv)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT))
            WebViewCompat.addDocumentStartJavaScript(wv, OYNATMA_BETIGI, setOf("*"))
        return wv
    }

    /** İndirme bildirimi için Android 13+ izni: ilk indirmede bir kez sorulur. */
    private fun bildirimIzni() {
        val izin = android.Manifest.permission.POST_NOTIFICATIONS
        if (androidx.core.content.ContextCompat.checkSelfPermission(e, izin) == android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val t = e.getSharedPreferences("gezer", android.content.Context.MODE_PRIVATE)
        if (t.getBoolean("bildirimSoruldu", false)) return
        t.edit().putBoolean("bildirimSoruldu", true).apply()
        e.androidIzniIste(arrayOf(izin)) {}
    }

    /** Sekmenin oturumundaki çerezler (gizli sekmede gizli profilin). */
    fun cerez(s: Sekme, adres: String): String? =
        if (s.gizli && WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE))
            androidx.webkit.ProfileStore.getInstance().getProfile(GIZLI_PROFIL)?.cookieManager?.getCookie(adres)
        else if (s.gizli) null else CookieManager.getInstance().getCookie(adres)

    fun cerezTercihiniUygula(wv: WebView, s: Sekme, adres: String) {
        val izin = if (s.gizli) true else kokeni(adres)?.let {
            app.izinler.karar(it, SiteIzni.UCUNCU_TARAF_CEREZ)
        } ?: true
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, izin)
    }

    fun otomatikDoldurmaUygula(wv: WebView, s: Sekme) {
        val sistem = app.ayarlar.androidOtomatikDoldur
        wv.importantForAutofill = if (sistem && !s.gizli)
            android.view.View.IMPORTANT_FOR_AUTOFILL_YES else android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        if (sistem) {
            formBetikleri.remove(wv)?.let {
                it.remove()
                WebViewCompat.removeWebMessageListener(wv, "gezerForm")
            }
            s.doldurTeklifi = null
            s.kayitBildirimi = null
        } else if (wv !in formBetikleri) {
            formYardimcisiniKur(wv)
        }
    }

    fun siteVerisiSil(s: Sekme, koken: String, tamam: (Boolean) -> Unit) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DELETE_BROWSING_DATA)) { tamam(false); return }
        runCatching {
            val wv = s.webView
            val depo = if (wv != null && WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                WebViewCompat.getProfile(wv).webStorage
            } else {
                if (s.gizli) { tamam(false); return }
                android.webkit.WebStorage.getInstance()
            }
            androidx.webkit.WebStorageCompat.deleteBrowsingDataForSite(depo, koken) { tamam(true) }
        }.onFailure { tamam(false) }
    }

    /**
     * Gizli oturumun verisini sil. `acilis`: uygulama yeni açıldı, profil henüz kimse
     * tarafından kullanılmıyor; klasörüyle birlikte silinir. Çalışırken (son gizli sekme
     * kapandı) profil süreç boyunca "kullanımda" sayıldığından çerezler, site verileri
     * ve önbellek temizlenir; klasör bir sonraki açılışta silinir.
     */
    fun gizliVeriyiSil(acilis: Boolean = false) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return
        val ps = androidx.webkit.ProfileStore.getInstance()
        if (acilis) {
            if (GIZLI_PROFIL in ps.allProfileNames) runCatching { ps.deleteProfile(GIZLI_PROFIL) }
                .onFailure { android.util.Log.w("Gezer", "Gizli profil silinemedi", it) }
            return
        }
        ps.getProfile(GIZLI_PROFIL)?.let { p ->
            runCatching { p.cookieManager.removeAllCookies(null); p.cookieManager.flush() }
            runCatching { p.webStorage.deleteAllData() }
        }
    }

    fun masaustuDegistir(s: Sekme) {
        s.masaustu = !s.masaustu
        val wv = s.webView ?: return
        wv.settings.userAgentString = if (s.masaustu) masaustuKimlik else kimlik
        wv.reload()
    }

    fun yaziBoyutu(s: Sekme, yuzde: Int) {
        val alan = alanAdi(s.adres).ifBlank { return }
        val y = yuzde.coerceIn(50, 250)
        app.ayarlar.yaziBoyutuSec(alan, y)
        s.webView?.settings?.textZoom = y
    }

    fun engelleyiciGuncelle(s: Sekme) {
        val wv = s.webView ?: return
        val host = Uri.parse(wv.url ?: s.adres).host
        if (host != null && app.ayarlar.engelle && !app.ayarlar.engelIstisna(alanAdi(s.adres))) engelSitesi[wv] = host
        else engelSitesi.remove(wv)
    }

    fun unuttur(wv: WebView) {
        engelSitesi.remove(wv)
        formBetikleri.remove(wv)
    }

    /** Sayfada yazılmış ama gönderilmemiş bir şey var mı (uyutmadan önce: yazılan kaybolmasın). */
    private val YAZI_DENETIMI = "(function(){try{var a=document.activeElement;" +
        "if(a&&(a.isContentEditable||/^(INPUT|TEXTAREA|SELECT)$/.test(a.tagName)))return true;" +
        "var l=document.querySelectorAll('input,textarea');for(var i=0;i<l.length;i++){var e=l[i];" +
        "if(e.type==='hidden'||e.type==='password'||e.type==='checkbox'||e.type==='radio'||e.type==='submit'||e.type==='button')continue;" +
        "if(e.value&&e.value!==e.defaultValue)return true;}return false;}catch(x){return true;}})()"

    /**
     * Kullanılmayan sekmeleri uyut. Uyutulmaz: ekrandakiler, ses/video çalanlar, yüklenmekte
     * olanlar, AvukatOS/UYAP (iş uygulaması, durumu sayfada) ve içinde yazılmış metin olanlar.
     */
    fun sekmeleriUyut(bosta: Long, canliEnCok: Int) {
        if (!app.ayarlar.sekmeUyut) return
        val adaylar = sekmeler.uykuAdaylari(bosta, canliEnCok) { s ->
            !s.videoSesli && s.ilerleme >= 100 && s.adres.startsWith("http") &&
                com.erkanoz.gezer.uyap.UyapKoprusu.KOKENLER.none { (s.webView?.url ?: s.adres).startsWith("$it/") || (s.webView?.url ?: s.adres) == it }
        }
        adaylar.forEach { s ->
            val wv = s.webView ?: return@forEach
            wv.evaluateJavascript(YAZI_DENETIMI) { r ->
                if (r == "false" && s.webView === wv && sekmeler.sekmeler.contains(s)) sekmeler.uyut(s)
            }
        }
    }

    /**
     * Sayfalar kendi görünümleriyle açılır. Yalnız ayarlarda "sayfaları koyulaştır"
     * açıksa ve uygulama koyu temadaysa WebView koyulaştırır.
     */
    fun temaUygula(wv: WebView) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING))
            androidx.webkit.WebSettingsCompat.setAlgorithmicDarkeningAllowed(wv.settings, e.koyuTema && app.ayarlar.sayfaKoyu)
    }

    /**
     * Hız: geri/ileri önbelleği (geri dönülen sayfa yeniden yüklenmez, anında gelir),
     * sitelerin kendi önden yükleme kurallarına izin (speculation rules), görünürken
     * ekran dışını da önceden çizme (kaydırmada beyaz boşluk olmaz). Arka plandaki
     * sekmenin süreci bellek darlığında kapatılabilir; dönülünce yeniden yüklenir.
     */
    @SuppressLint("RequiresFeature")
    @androidx.annotation.OptIn(markerClass = [androidx.webkit.WebSettingsCompat.ExperimentalBackForwardCacheSettings::class,
        androidx.webkit.WebSettingsCompat.ExperimentalSpeculativeLoading::class, androidx.webkit.Profile.ExperimentalUrlPrefetch::class])
    private fun hizAyarlari(wv: WebView, s: Sekme) {
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.BACK_FORWARD_CACHE))
                androidx.webkit.WebSettingsCompat.setBackForwardCacheEnabled(wv.settings, true)
        }
        runCatching {
            if (!s.gizli && !dusukBellek && WebViewFeature.isFeatureSupported(WebViewFeature.SPECULATIVE_LOADING))
                androidx.webkit.WebSettingsCompat.setSpeculativeLoadingStatus(wv.settings,
                    androidx.webkit.WebSettingsCompat.SPECULATIVE_LOADING_PRERENDER_ENABLED)
        }
        runCatching {
            if (!dusukBellek && WebViewFeature.isFeatureSupported(WebViewFeature.OFF_SCREEN_PRERASTER))
                androidx.webkit.WebSettingsCompat.setOffscreenPreRaster(wv.settings, true)
        }
        wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
        if (BuildConfig.DEBUG) android.util.Log.d("GezerHiz", listOf(WebViewFeature.BACK_FORWARD_CACHE, WebViewFeature.SPECULATIVE_LOADING,
            WebViewFeature.OFF_SCREEN_PRERASTER, WebViewFeature.PROFILE_URL_PREFETCH).joinToString { "$it=" + WebViewFeature.isFeatureSupported(it) })
    }

    /**
     * Sayfayı çevrimdışı kaydet: tek dosyalık web arşivi (.mht), İndirmeler'e.
     * İndirmeler'den açılınca Gezer'de, internetsiz açılır.
     */
    fun cevrimdisiKaydet(s: Sekme) {
        val wv = s.webView ?: return
        val gecici = java.io.File(e.cacheDir, "arsiv-${System.currentTimeMillis()}.mht")
        wv.saveWebArchive(gecici.path, false) { yol ->
            if (yol == null) { e.bildir("Bu sayfa kaydedilemedi."); return@saveWebArchive }
            e.lifecycleScope.launch {
                val ad = s.gorunenBaslik.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().take(80).ifBlank { "sayfa" } + ".mht"
                val i = app.indirmeler.yerelEkle(ad, "multipart/related", s.adres) { f -> java.io.File(yol).copyTo(f, overwrite = true) }
                java.io.File(yol).delete()
                e.bildir(if (i != null) "Çevrimdışı kaydedildi: İndirmeler" else "Kaydedilemedi.")
            }
        }
    }

    /**
     * Adres İndirmeler'deki gerçek bir çevrimdışı sayfa (.mht) mı? Yol çözülerek denetlenir
     * (`..` ile klasör dışına çıkılamaz). Dosya erişimi ve sekme geri yükleme bunu kullanır.
     */
    fun arsivAdresiMi(adres: String): Boolean {
        if (!adres.startsWith("file://") || !adres.endsWith(".mht")) return false
        val yol = android.net.Uri.parse(adres).path ?: return false
        return runCatching {
            val klasor = java.io.File(e.getExternalFilesDir(null), "Indirmeler").canonicalFile
            val f = java.io.File(yol).canonicalFile
            f.parentFile == klasor && f.isFile
        }.getOrDefault(false)
    }

    /** İndirmeler'deki çevrimdışı sayfa (.mht): yalnız bu dosya için dosya erişimi açık yeni sekmede. */
    fun arsivAc(dosya: java.io.File) {
        sekmeler.yeni(android.net.Uri.fromFile(dosya).toString())
    }

    private var onYuklenen: String? = null
    private var onYuklemeIptal: android.os.CancellationSignal? = null

    /**
     * Adres çubuğunda yazılanın en olası sonucu (geçmişte bu yazıyla başlayan site):
     * sayfa önden getirilir, Enter'a basınca önbellekten gelir. Gizli sekmede yapılmaz.
     */
    @SuppressLint("RequiresFeature")
    @androidx.annotation.OptIn(markerClass = [androidx.webkit.Profile.ExperimentalUrlPrefetch::class])
    fun onYukle(adres: String) {
        if (adres == onYuklenen || !adres.startsWith("https://")) return
        if (sekmeler.odakta?.gizli == true || dusukBellek) return
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROFILE_URL_PREFETCH) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return
        onYuklenen = adres
        onYuklemeIptal?.cancel()
        val iptal = android.os.CancellationSignal().also { onYuklemeIptal = it }
        runCatching {
            androidx.webkit.ProfileStore.getInstance().getProfile(androidx.webkit.Profile.DEFAULT_PROFILE_NAME)
                ?.prefetchUrlAsync(adres, iptal, e.mainExecutor, object : androidx.webkit.OutcomeReceiverCompat<Void, androidx.webkit.PrefetchException> {
                    override fun onResult(result: Void?) {}
                    override fun onError(error: androidx.webkit.PrefetchException) {}
                })
        }
    }

    /**
     * Google gibi siteler gömülü tarayıcıyı yalnız kimlik metninden değil, istemci
     * ipuçlarından (Sec-CH-UA: "Android WebView") ve X-Requested-With başlığından
     * (uygulama paket adı) da tanır. İstemci ipuçları Chrome gibi görünür. Başlık listesi
     * her WebView sürümünde uygulanmıyor (134'te başlık yine gidiyor); yenilerde kapanır.
     */
    // Başlık listesi ayarı AndroidX'te "kısıtlı" işaretli; özellik denetimiyle güvenle kullanılıyor.
    @SuppressLint("RestrictedApi")
    private fun kimlikBilgisi(wv: WebView) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST))
            androidx.webkit.WebSettingsCompat.setRequestedWithHeaderOriginAllowList(wv.settings, emptySet())
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
        runCatching {
            val eski = androidx.webkit.WebSettingsCompat.getUserAgentMetadata(wv.settings)
            val surum = Regex("Chrome/([\\d.]+)").find(kimlik)?.groupValues?.get(1) ?: eski.fullVersion ?: return
            fun marka(ad: String, tam: String) = androidx.webkit.UserAgentMetadata.BrandVersion.Builder()
                .setBrand(ad).setMajorVersion(if (tam.contains('.')) tam.substringBefore('.') else tam).setFullVersion(tam).build()
            val markalar = listOf(marka("Chromium", surum), marka("Google Chrome", surum), marka("Not.A/Brand", "99.0.0.0"))
            androidx.webkit.WebSettingsCompat.setUserAgentMetadata(wv.settings,
                androidx.webkit.UserAgentMetadata.Builder(eski).setBrandVersionList(markalar).setFullVersion(surum).build())
        }
    }

    // ── GEZİNME ──────────────────────────────────────────────────────────────

    private inner class Istemci : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
            if (!req.isForMainFrame) return false
            val adres = req.url.toString()
            val s = sekmeler.bul(view) ?: return false
            // UYAP dönüşü (yönlendirmeler dahil) YÜKLENMEDEN yakalanır.
            if (uyap.gezinmedenOnce(s, adres)) return true
            val sema = req.url.scheme?.lowercase()
            if (sema == "http" || sema == "https") {
                // Bağlantıyı açan bir uygulama varsa (play.google.com → Play Store) orada aç. Yalnız kullanıcı
                // dokununca ya da dokunuşun hemen ardından gelen yönlendirmede (kısa bağlantılar, arama motorlarının
                // tıklama sayfaları); sayfanın kendi başına yaptığı gezinme kimseyi uygulamaya atmaz. Gizli sekmede yapılmaz.
                val simdi = System.currentTimeMillis()
                if (req.hasGesture()) s.dokunusZamani = simdi
                val dokunusla = req.hasGesture() || simdi - s.dokunusZamani < 5000
                if (dokunusla && !s.gizli && app.ayarlar.uygulamadaAc && uygulamadaAc(view, req.url)) {
                    s.dokunusZamani = 0
                    // Arada yüklenmiş boş bir yönlendirme sayfası (arama motorunun tıklama sayfası) kalmasın.
                    if (!req.hasGesture() && !req.isRedirect && view.canGoBack()) view.goBack()
                    return true
                }
                // Sabit bölme: dokunulan her bağlantı (aynı site dahil) karşı bölmede açılır; bu sayfa
                // yerinde ve kaydırma konumunda kalır. Yönlendirmeler ve betik gezinmeleri sayılmaz.
                if (s.sabit && req.hasGesture() && !req.isRedirect && adres.substringBefore('#') != view.url.orEmpty().substringBefore('#')) {
                    sekmeler.karsiBolmedeAc(s, adres)
                    return true
                }
                // Kullanıcının dokunduğu, BAŞKA SİTEYE giden bağlantı: ayara göre yeni sekme ya da yan bölme.
                val mod = app.ayarlar.baglanti
                if (mod != BaglantiAcma.AYNI_SEKME && req.hasGesture() && !req.isRedirect &&
                    alanAdi(adres) != alanAdi(view.url.orEmpty())) {
                    if (mod == BaglantiAcma.YAN_BOLME && e.genisEkran) sekmeler.karsiBolmedeAc(s, adres)
                    else sekmeler.yeni(adres, gizli = s.gizli)
                    return true
                }
                cerezTercihiniUygula(view, s, adres)
                return false
            }
            return when (sema) {
                "about", "data", "blob", "javascript", null -> false
                else -> disUygulama(view, adres)
            }
        }

        override fun shouldInterceptRequest(view: WebView, req: WebResourceRequest): android.webkit.WebResourceResponse? {
            if (req.isForMainFrame) return null
            val site = engelSitesi[view] ?: return null
            val host = req.url.host ?: return null
            val en = app.engelleyici
            if (!en.engelliMi(host) || en.ayniSite(host, site)) return null
            ana.post { sekmeler.bul(view)?.let { it.engellenen++ } }
            return en.bosYanit()
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            val s = sekmeler.bul(view) ?: return
            s.hata = null
            cerezTercihiniUygula(view, s, url)
            s.belgeNo++
            s.engellenen = 0
            if (s.bulAcik) { view.clearMatches(); s.bulAcik = false; s.bulSonuc = 0 to 0 }
            view.settings.textZoom = app.ayarlar.yaziBoyutu(alanAdi(url))
            uyap.belgeDegisti(s)
            if (s.videoSesli || s.videoKanal != null) { s.videoSesli = false; s.videoKanal = null; e.pipGuncelle() }
            s.doldurTeklifi = null
            s.uyapDonus = null
            s.adres = url
            s.okuma = null
            engelleyiciGuncelle(s)
            // Bağlantıyla gezinmede çubuğun hâli korunur (Chrome gibi); yalnız yazma durumu sıfırlanır.
            if (sekmeler.odakta === s) e.sayfadaYaziliyor = false
            durumuGuncelle(view, s)
            // YEDEK YOL: yönlendirme bir sebeple görülmediyse dönüş yüklenmeye başlarken yakalanır.
            if (uyap.gezinmedenOnce(s, url)) view.stopLoading()
        }

        override fun onPageFinished(view: WebView, url: String) {
            val s = sekmeler.bul(view) ?: return
            s.ilerleme = 100
            // Uykudan dönen sekme kaldığı yere kayar (sayfa kendi düzenini kurduktan sonra).
            if (s.uykuKaydirma > 0) {
                val k = s.uykuKaydirma
                val belgeNo = s.belgeNo
                view.postDelayed({
                    if (s.webView === view && s.belgeNo == belgeNo && s.uykuKaydirma == k) {
                        s.uykuKaydirma = 0
                        if (view.scrollY < k / 2) view.scrollTo(0, k)
                    }
                }, 250)
            }
            // Açılamayan sayfa (DNS, bağlantı hatası) geçmişe ve önerilere girmez; başlığı WebView'in hata sayfasınındır.
            if (s.hata == null) view.title?.let { if (it.isNotBlank() && !it.startsWith("http")) s.baslik = it }
            sekmeler.kaydet() // uygulama aniden kapansa da sekmeler kaybolmasın
            if (!s.gizli && s.hata == null) app.gecmis.ekle(url, view.title)
            if (!s.gizli && url.startsWith("http")) view.evaluateJavascript(com.erkanoz.gezer.ikon.Ikonlar.BETIK) { j ->
                val d = runCatching { org.json.JSONArray(j) }.getOrNull()
                app.ikonlar.sayfadan(url, if (d == null) emptyList() else (0 until d.length()).map { d.getString(it) })
            }
            if (!s.gizli && url.startsWith("http") && app.ikonlar.eksik(url)) view.evaluateJavascript(com.erkanoz.gezer.ikon.Ikonlar.SVG_BETIK) { r ->
                if (r != "1") return@evaluateJavascript
                view.postDelayed({
                    if (view.url?.let { alanAdi(it) } != alanAdi(url)) return@postDelayed
                    view.evaluateJavascript("window.__gezerIkon||''") { j ->
                        val v = runCatching { org.json.JSONTokener(j).nextValue() as? String }.getOrNull().orEmpty()
                        if (v.startsWith("data:image/png")) app.ikonlar.svgden(url, v)
                    }
                }, 1500)
            }
            vurgulariUygula(view, url)
            durumuGuncelle(view, s)
            // Önizleme burada alınmaz (sayfa açılır açılmaz ana iş parçacığında tüm görünümü çizmek
            // ilk kaydırmayı takılttırır); sekmeden ayrılırken, uyutulurken ve sekmeler açılırken alınır.
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            val s = sekmeler.bul(view) ?: return
            if (!url.startsWith("data:")) s.adres = url
            durumuGuncelle(view, s)
        }

        /** Ana sayfa yüklenemedi (ağ, DNS, VPN geçişi...): Gezer kendi kartını gösterir. */
        override fun onReceivedError(view: WebView, req: WebResourceRequest, hata: android.webkit.WebResourceError) {
            if (!req.isForMainFrame) return
            val s = sekmeler.bul(view) ?: return
            s.hata = when (hata.errorCode) {
                ERROR_HOST_LOOKUP -> "Sitenin adresi bulunamadı (DNS)."
                ERROR_CONNECT, ERROR_TIMEOUT -> "Siteye bağlanılamadı."
                ERROR_PROXY_AUTHENTICATION, ERROR_AUTHENTICATION -> "Bağlantı kimlik doğrulaması istedi."
                ERROR_FAILED_SSL_HANDSHAKE -> "Güvenli bağlantı kurulamadı."
                else -> hata.description?.toString()?.ifBlank { null } ?: "Sayfa yüklenemedi."
            } + (if (e.vpnAcik) " VPN açık." else "")
        }

        /** Sayfa süreci çöktü ya da sistem kapattı: Gezer çökmez, sekme yeniden kurulur. */
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            val s = sekmeler.bul(view)
            unuttur(view)
            (view.parent as? ViewGroup)?.removeView(view)
            view.destroy()
            s?.let {
                it.webView = null
                it.bekleyenAdres = it.adres.ifBlank { null }
                it.kurulumNo++
            }
            return true
        }
    }

    private fun durumuGuncelle(view: WebView, s: Sekme) {
        s.geriGidebilir = view.canGoBack()
        s.ileriGidebilir = view.canGoForward()
    }

    /**
     * Web bağlantısını, onu sahiplenen uygulamada açar (doğrulanmış uygulama bağlantıları; seçimi sistem yapar,
     * yalnız tarayıcı açabiliyorsa hiçbir şey olmaz). Aynı sitenin içinde dolaşırken (youtube.com'da videoya
     * dokunmak) dışarı atılmaz; başka siteden o uygulamanın sitesine geçişte açılır. Açtıysa true.
     */
    private fun uygulamadaAc(view: WebView, adres: Uri): Boolean {
        // Play Store web bağlantıları uygulama bağlantısı olarak tanımlı değil; Chrome gibi market:// adresine çevrilir.
        playMagazaAdresi(adres)?.let { magaza ->
            val niyet = Intent(Intent.ACTION_VIEW, magaza).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try { e.startActivity(niyet); true } catch (_: ActivityNotFoundException) { false }
        }
        val site = alanAdi(adres.toString())
        if (site.isEmpty() || site == alanAdi(view.url.orEmpty())) return false
        val niyet = Intent(Intent.ACTION_VIEW, adres).addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try { e.startActivity(niyet); true } catch (_: ActivityNotFoundException) { false }
    }

    /** play.google.com/store/apps/details?id=X → market://details?id=X (uygulama, geliştirici ve arama sayfaları). */
    private fun playMagazaAdresi(adres: Uri): Uri? {
        if (adres.host != "play.google.com") return null
        val tur = when (adres.path?.trimEnd('/')) {
            "/store/apps/details" -> "details"
            "/store/apps/dev", "/store/apps/developer" -> "dev"
            "/store/search" -> "search"
            else -> return null
        }
        if (adres.getQueryParameter(if (tur == "search") "q" else "id").isNullOrBlank()) return null
        return Uri.parse("market://$tur?${adres.encodedQuery}")
    }

    /** tel:, mailto:, intent:, market: ... — uygulamasına gönder. */
    private fun disUygulama(view: WebView, adres: String): Boolean {
        val niyet = runCatching {
            if (adres.startsWith("intent:")) Intent.parseUri(adres, Intent.URI_INTENT_SCHEME).apply {
                // Sayfa hedef bileşen seçemesin; yalnız tarayıcıdan açılabilen uygulamalar.
                component = null
                selector = null
                addCategory(Intent.CATEGORY_BROWSABLE)
            } else Intent(Intent.ACTION_VIEW, Uri.parse(adres)).addCategory(Intent.CATEGORY_BROWSABLE)
        }.getOrNull() ?: return true
        try {
            e.startActivity(niyet)
        } catch (_: ActivityNotFoundException) {
            val yedek = niyet.getStringExtra("browser_fallback_url")
            if (yedek != null && (yedek.startsWith("https://") || yedek.startsWith("http://"))) view.loadUrl(yedek)
            else e.bildir("Bu bağlantıyı açacak uygulama yok.")
        }
        return true
    }

    // ── SAYFA PENCERELERİ ────────────────────────────────────────────────────

    /** `sahip`: bu WebView'in sekmesi. İzinler isteği GÖNDEREN sekmenin kipine göre (gizli mi) değerlendirilir. */
    private inner class KromIstemci(private val sahip: Sekme) : WebChromeClient() {
        /**
         * WebView, kapağı (poster) olmayan her <video> için gri bir "oynat" resmi çizer ve
         * altındaki küçük resmi örter (Pexels gibi sitelerde bütün kartlar oynat simgesi olur).
         * Chrome burayı saydam bırakır: biz de 1×1 saydam resim veririz.
         */
        override fun getDefaultVideoPoster(): Bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

        override fun onReceivedIcon(view: WebView, icon: Bitmap?) {
            val s = sekmeler.bul(view) ?: return
            val adres = view.url ?: return
            if (icon != null && !s.gizli && adres.startsWith("http")) app.ikonlar.webViewIkonu(adres, icon)
        }

        override fun onProgressChanged(view: WebView, newProgress: Int) {
            sekmeler.bul(view)?.ilerleme = newProgress
        }

        override fun onReceivedTitle(view: WebView, title: String?) {
            val s = sekmeler.bul(view) ?: return
            if (!title.isNullOrBlank() && !title.startsWith("http") && s.hata == null) {
                s.baslik = title
                if (!s.gizli) view.url?.let { app.gecmis.basligiGuncelle(it, title) }
            }
        }

        /** window.open / target=_blank: yeni sekme; geniş ekranda yan bölme. */
        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
            if (!isUserGesture) return false
            val kaynak = sekmeler.bul(view)
            // Açık ekranda yeni pencere yan bölmede açılır; ekran zaten bölünmüşse açan sayfanın
            // karşı bölmesine gider (dava dosyası solda kalır, önizleme sağda açılır).
            val bolunmus = e.genisEkran && sekmeler.bolunmus
            val yeni = sekmeler.yeni(goster = !bolunmus, yanBolmede = e.genisEkran && !sekmeler.bolunmus, gizli = kaynak?.gizli == true)
            if (bolunmus) sekmeler.karsiBolmeyeKoy(yeni, kaynak)
            val wv = sekmeler.hazirla(yeni)
            (resultMsg.obj as WebView.WebViewTransport).webView = wv
            resultMsg.sendToTarget()
            return true
        }

        override fun onCloseWindow(window: WebView) {
            sekmeler.bul(window)?.let { sekmeler.kapat(it) }
        }

        override fun onShowFileChooser(webView: WebView, filePathCallback: ValueCallback<Array<Uri>>,
                                       fileChooserParams: FileChooserParams): Boolean {
            dosyaGeriDonus?.onReceiveValue(null)
            dosyaGeriDonus = filePathCallback
            return try { e.dosyaSec(fileChooserParams.createIntent()); true }
            catch (_: ActivityNotFoundException) { dosyaGeriDonus = null; false }
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) = e.tamEkranAc(view, callback)
        override fun onHideCustomView() = e.tamEkranKapat()

        override fun onPermissionRequest(request: PermissionRequest) {
            val koken = kokeni(request.origin.toString()) ?: return request.deny()
            val turler = request.resources.mapNotNull { k ->
                when (k) {
                    PermissionRequest.RESOURCE_VIDEO_CAPTURE -> k to com.erkanoz.gezer.izin.SiteIzni.KAMERA
                    PermissionRequest.RESOURCE_AUDIO_CAPTURE -> k to com.erkanoz.gezer.izin.SiteIzni.MIKROFON
                    PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID -> k to com.erkanoz.gezer.izin.SiteIzni.KORUMALI
                    else -> null
                }
            }
            if (turler.isEmpty()) return request.deny()
            izinSor(koken, turler.map { it.second }, sahip.gizli) { verilen ->
                val kaynaklar = turler.filter { it.second in verilen }.map { it.first }.toTypedArray()
                if (kaynaklar.isEmpty()) request.deny() else request.grant(kaynaklar)
            }
        }

        override fun onPermissionRequestCanceled(request: PermissionRequest) { bekleyenIzin = null; izinPenceresi?.dismiss() }

        override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
            val koken = kokeni(origin) ?: return callback.invoke(origin, false, false)
            izinSor(koken, listOf(com.erkanoz.gezer.izin.SiteIzni.KONUM), sahip.gizli) { verilen ->
                callback.invoke(origin, verilen.isNotEmpty(), false)
            }
        }

        override fun onGeolocationPermissionsHidePrompt() { bekleyenIzin = null; izinPenceresi?.dismiss() }
    }

    // ── VURGU, ÇEVİRİ, EKRAN GÖRÜNTÜSÜ ───────────────────────────────────────

    /**
     * Metin seçilince çıkan araç çubuğuna "Vurgula" ve "Nota ekle" eklenir.
     * Sayfa ayrıca hiçbir şey yüklemez; vurgular telefonda saklanır, sayfa açılınca yeniden boyanır.
     */
    private inner class GezerWebView(ctx: android.content.Context, val sekme: Sekme) : WebView(ctx) {
        override fun startActionMode(callback: android.view.ActionMode.Callback, type: Int): android.view.ActionMode? =
            super.startActionMode(SecimMenusu(this, callback), type)

        /** Sayfa en üstteyken aşağı çekilince WebView "taştı" der: yenileme çekişi buna bağlı. */
        override fun onOverScrolled(scrollX: Int, scrollY: Int, clampedX: Boolean, clampedY: Boolean) {
            super.onOverScrolled(scrollX, scrollY, clampedX, clampedY)
            if (clampedY && scrollY <= 0 && e.parmakBasili && !sekme.usttenTasti) { sekme.usttenTasti = true; tasmaY = sonY }
        }

        /** Klavye açıkken geri tuşu (klavyeyi kapatır): yazı bitti, şerit geri gelsin. */
        override fun onKeyPreIme(keyCode: Int, event: android.view.KeyEvent): Boolean {
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP) e.sayfadaYaziliyor = false
            return super.onKeyPreIme(keyCode, event)
        }
    }

    private inner class SecimMenusu(val wv: GezerWebView, val asil: android.view.ActionMode.Callback) : android.view.ActionMode.Callback2() {
        private var secimOkunuyor = false

        override fun onCreateActionMode(m: android.view.ActionMode, menu: android.view.Menu): Boolean {
            val sonuc = asil.onCreateActionMode(m, menu)
            if (!wv.sekme.gizli) {
                menu.add(android.view.Menu.NONE, 0x6E01, 0, "Vurgula")
                menu.add(android.view.Menu.NONE, 0x6E02, 1, "Nota ekle")
                menu.add(android.view.Menu.NONE, 0x6E03, 2, "Alıntıla")
            }
            return sonuc
        }
        override fun onPrepareActionMode(m: android.view.ActionMode, menu: android.view.Menu) = asil.onPrepareActionMode(m, menu)
        override fun onActionItemClicked(m: android.view.ActionMode, item: android.view.MenuItem): Boolean {
            val s = wv.sekme
            val eylem = item.itemId
            val betik = when (eylem) {
                0x6E01, 0x6E02 -> "$vurguBetigi;window.gezerVurgu.sec()"
                0x6E03 -> "String(window.getSelection() || '')"
                else -> return asil.onActionItemClicked(m, item)
            }
            if (s.gizli || secimOkunuyor) return true
            secimOkunuyor = true
            val adres = wv.url ?: s.adres
            val baslik = s.gorunenBaslik
            val belgeNo = s.belgeNo
            // ActionMode bittiğinde WebView seçimi temizleyebilir. Önce JavaScript'in sonucu gelsin.
            wv.evaluateJavascript(betik) { j ->
                m.finish()
                if (s.webView !== wv || s.belgeNo != belgeNo) return@evaluateJavascript
                val metin = jsDize(j).trim()
                if (metin.isBlank()) {
                    e.bildir("Seçili metin okunamadı. Metni yeniden seç.")
                    return@evaluateJavascript
                }
                when (eylem) {
                    0x6E01, 0x6E02 -> {
                        app.koleksiyonlar.vurguEkle(adres, baslik, metin)
                        if (eylem == 0x6E02) s.notAcik = true else e.bildir("Vurgulandı")
                    }
                    0x6E03 -> {
                        if (app.koleksiyonlar.alintiEkle(adres, baslik, metin) != null)
                            e.bildir("Alıntı kaydedildi · Menü › Alıntılar")
                    }
                }
            }
            return true
        }
        override fun onDestroyActionMode(m: android.view.ActionMode) = asil.onDestroyActionMode(m)
        override fun onGetContentRect(m: android.view.ActionMode, view: View, outRect: android.graphics.Rect) {
            if (asil is android.view.ActionMode.Callback2) asil.onGetContentRect(m, view, outRect) else super.onGetContentRect(m, view, outRect)
        }
    }

    private fun jsDize(j: String?): String =
        runCatching { org.json.JSONTokener(j ?: "").nextValue() as? String }.getOrNull().orEmpty()

    private fun vurgulariUygula(view: WebView, adres: String) {
        val v = app.koleksiyonlar.not(adres)?.vurgular ?: return
        if (v.isEmpty()) return
        view.evaluateJavascript("$vurguBetigi;window.gezerVurgu.uygula(${org.json.JSONArray(v)})", null)
    }

    /** Sayfayı Türkçeye çevir (Google Çeviri sayfası; girişli sayfalarda çalışmaz). */
    fun cevir(s: Sekme) {
        val adres = s.webView?.url ?: s.adres
        if (!adres.startsWith("http") || Uri.parse(adres).host.orEmpty().endsWith("translate.goog")) return
        sekmeler.ac(s, "https://translate.google.com/translate?sl=auto&tl=tr&u=" + Uri.encode(adres))
    }

    /**
     * Tam sayfa ekran görüntüsü: sayfa ekran ekran kaydırılıp birleştirilir
     * (en çok ~12 ekran), PNG olarak Gezer İndirmeler'e kaydedilir.
     */
    fun ekranGoruntusu(s: Sekme) {
        val wv = s.webView ?: return
        if (wv.width <= 0 || wv.height <= 0) return
        e.lifecycleScope.launch {
            e.bildir("Ekran görüntüsü alınıyor…")
            val olcu = kotlinx.coroutines.suspendCancellableCoroutine<String?> { k ->
                wv.evaluateJavascript("(function(){var d=document.documentElement,b=document.body;" +
                    "return Math.max(d.scrollHeight,b?b.scrollHeight:0)/Math.max(1,window.innerHeight);})()") { k.resumeWith(Result.success(it)) }
            }
            val w = wv.width
            val h = wv.height
            val ekranSayisi = (olcu?.toFloatOrNull() ?: 1f).coerceIn(1f, 12f)
            val toplam = (h * ekranSayisi).toInt().coerceAtMost(14000)
            val bmp = runCatching { Bitmap.createBitmap(w, toplam, Bitmap.Config.ARGB_8888) }.getOrNull()
                ?: run { e.bildir("Bellek yetmedi."); return@launch }
            val c = android.graphics.Canvas(bmp)
            c.drawColor(android.graphics.Color.WHITE)
            val ilkY = wv.scrollY
            e.cubukGizli = true
            var y = 0
            while (y < toplam) {
                wv.scrollTo(wv.scrollX, y)
                gorselHazir(wv)
                kotlinx.coroutines.delay(140)
                val gercek = wv.scrollY
                c.save()
                c.clipRect(0, gercek, w, gercek + h)
                c.translate(-wv.scrollX.toFloat(), 0f)
                wv.draw(c)
                c.restore()
                if (gercek + h >= toplam || gercek < y) break // sayfanın sonu
                y = gercek + h
            }
            wv.scrollTo(wv.scrollX, ilkY)
            val ad = "Ekran ${android.text.format.DateFormat.format("yyyy-MM-dd HH.mm.ss", System.currentTimeMillis())}.png"
            val i = app.indirmeler.yerelEkle(ad, "image/png", s.adres) { dosya ->
                dosya.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            bmp.recycle()
            e.bildir(if (i != null) "Ekran görüntüsü İndirmeler'e kaydedildi." else "Kaydedilemedi.")
        }
    }

    private suspend fun gorselHazir(wv: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.VISUAL_STATE_CALLBACK)) { kotlinx.coroutines.delay(200); return }
        kotlinx.coroutines.withTimeoutOrNull(1500) {
            kotlinx.coroutines.suspendCancellableCoroutine<Unit> { k ->
                WebViewCompat.postVisualStateCallback(wv, 1L) { k.resumeWith(Result.success(Unit)) }
            }
        }
    }

    // ── SİTE İZİNLERİ ────────────────────────────────────────────────────────

    private var izinPenceresi: AlertDialog? = null

    /**
     * Site kamera/mikrofon/konum istiyor. Hatırlanan karar varsa sormaz.
     * Kullanıcı izin verirse Android'in kendi izni de (yoksa) istenir.
     * Gizli sekmede karar hatırlanmaz.
     */
    /** Ekrandaki izin sorusunun "reddet" yanıtı (yeni soru gelirse önce bu çağrılır). */
    private var bekleyenIzin: (() -> Unit)? = null

    private fun izinSor(koken: String, turler: List<String>, gizli: Boolean, sonuc: (Set<String>) -> Unit) {
        val izinler = app.izinler
        val bilinen = turler.associateWith { if (gizli) null else izinler.karar(koken, it) }
        val sorulacak = bilinen.filterValues { it == null }.keys
        fun bitir(verilen: Set<String>) {
            val gerekli = verilen.flatMap { androidIzinleri(it) }.distinct()
                .filter { androidx.core.content.ContextCompat.checkSelfPermission(e, it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
            if (gerekli.isEmpty()) sonuc(verilen)
            else e.androidIzniIste(gerekli.toTypedArray()) { tamam ->
                sonuc(verilen.filter { t -> androidIzinleri(t).all { tamam[it] == true || androidx.core.content.ContextCompat.checkSelfPermission(e, it) == android.content.pm.PackageManager.PERMISSION_GRANTED } }.toSet())
            }
        }
        val onceden = bilinen.filterValues { it == true }.keys
        if (sorulacak.isEmpty()) { bitir(onceden); return }
        val adlar = sorulacak.joinToString(", ") { com.erkanoz.gezer.izin.SiteIzni(koken, it, false).turAdi.lowercase() }
        // Önceki soru yanıtsız kaldıysa (başka bölmeden yeni istek geldi) reddedilir: asılı kalmasın.
        bekleyenIzin?.let { r -> bekleyenIzin = null; runCatching { r() } }
        izinPenceresi?.dismiss()
        var yanitlandi = false
        fun yanit(v: Set<String>) { if (yanitlandi) return; yanitlandi = true; bekleyenIzin = null; bitir(v) }
        bekleyenIzin = { yanit(onceden) }
        izinPenceresi = AlertDialog.Builder(e)
            .setTitle(alanAdi(koken).ifBlank { koken } + if (gizli) " · gizli sekme" else "")
            .setMessage("Bu site $adlar kullanmak istiyor.")
            .setPositiveButton(if (gizli) "İzin ver" else "Her zaman") { _, _ ->
                if (!gizli) sorulacak.forEach { izinler.hatirla(koken, it, true) }
                yanit(onceden + sorulacak)
            }
            .setNeutralButton(if (gizli) "Vazgeç" else "Bu sefer") { _, _ -> if (gizli) yanit(onceden) else yanit(onceden + sorulacak) }
            .setNegativeButton("Engelle") { _, _ ->
                if (!gizli) sorulacak.forEach { izinler.hatirla(koken, it, false) }
                yanit(onceden)
            }
            .setOnCancelListener { yanit(onceden) }
            .show()
    }

    private fun androidIzinleri(tur: String): List<String> = when (tur) {
        com.erkanoz.gezer.izin.SiteIzni.KAMERA -> listOf(android.Manifest.permission.CAMERA)
        com.erkanoz.gezer.izin.SiteIzni.MIKROFON -> listOf(android.Manifest.permission.RECORD_AUDIO)
        com.erkanoz.gezer.izin.SiteIzni.KONUM -> listOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        else -> emptyList()
    }

    /** Okuma modu: sayfanın asıl metnini çıkarır; az metin varsa açmaz. */
    fun okumaModu(s: Sekme) {
        if (s.okuma != null) { s.okuma = null; return }
        val wv = s.webView ?: return
        wv.evaluateJavascript(okumaBetigi) { sonuc ->
            val ic = com.erkanoz.gezer.ui.OkumaIcerigi.coz(sonuc)
            if (ic == null || ic.toplam < 300) e.bildir("Bu sayfada okuma moduna uygun metin bulunamadı.")
            else s.okuma = ic
        }
    }

    fun dosyaSecildi(kod: Int, veri: Intent?) {
        dosyaGeriDonus?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(kod, veri))
        dosyaGeriDonus = null
    }

    // ── UZUN BASMA: bağlantı ve görsel menüsü ────────────────────────────────

    /** Son dokunuşun ekrandaki yeri (uzun basma menüsü parmağın yanında açılır). */
    private var dokunX = 0f
    private var dokunY = 0f
    private var dokunusNo = 0L
    private var dokunulanSekmeId: Long? = null
    private var yerelDokunX = 0f
    private var yerelDokunY = 0f
    /** Menü uzun basmayla açıldı, parmak hâlâ ekranda: kaydırıp bırakmak seçer. */
    private var menuParmakta = false
    private var menuBasX = 0f
    private var menuBasY = 0f

    /** WebView dokunuş dinleyicisinden: menü parmak ekrandayken açıldıysa hareketi menüye ver. */
    private fun menuDokunus(olay: MotionEvent): Boolean {
        if (olay.actionMasked == MotionEvent.ACTION_DOWN) { dokunX = olay.rawX; dokunY = olay.rawY; menuParmakta = false }
        if (!menuParmakta) return false
        if (e.ui.baglam == null) { menuParmakta = false; return false }
        val yog = e.resources.displayMetrics.density
        val kaydi = kotlin.math.hypot(olay.rawX - menuBasX, olay.rawY - menuBasY) > 16 * yog
        when (olay.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (kaydi) e.ui.baglamVurgu = androidx.compose.ui.geometry.Offset(olay.rawX, olay.rawY)
            MotionEvent.ACTION_UP -> { menuParmakta = false; if (kaydi) e.ui.baglamParmakKalkti(olay.rawX, olay.rawY) else e.ui.baglamVurgu = null }
            MotionEvent.ACTION_CANCEL -> { menuParmakta = false; e.ui.baglamVurgu = null }
        }
        return true
    }

    private fun uzunBasma(wv: WebView): Boolean {
        val kaynak = sekmeler.bul(wv) ?: return false
        val dokunus = dokunusNo
        val sayfa = wv.url
        fun menuAc(adres: String?, gorsel: String?, baslik: String?) {
            if (dokunus == dokunusNo && sayfa == wv.url && sekmeler.odakta?.webView === wv) {
                baglamMenusu(kaynak, adres, gorsel, baslik)
            }
        }
        val h = wv.hitTestResult
        val ekstra = h.extra
        when (h.type) {
            WebView.HitTestResult.SRC_ANCHOR_TYPE, WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                // Bağlantının adresi, yazısı (başlık) ve görseli birlikte istenir.
                val gorsel = if (h.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) ekstra else null
                val isleyici = Handler(Looper.getMainLooper()) { m ->
                    val d = m.data
                    val adres = d.getString("url")?.takeIf { it.isNotBlank() } ?: ekstra
                    menuAc(adres, gorsel ?: d.getString("src")?.takeIf { h.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE },
                        d.getString("title")?.trim()?.takeIf { it.isNotBlank() })
                    true
                }
                wv.requestFocusNodeHref(isleyici.obtainMessage())
            }
            WebView.HitTestResult.IMAGE_TYPE -> menuAc(null, ekstra, null)
            WebView.HitTestResult.PHONE_TYPE -> menuAc("tel:${ekstra.orEmpty()}", null, null)
            WebView.HitTestResult.EMAIL_TYPE -> menuAc("mailto:${ekstra.orEmpty()}", null, null)
            WebView.HitTestResult.GEO_TYPE -> menuAc("geo:0,0?q=" + Uri.encode(ekstra.orEmpty()), null, ekstra)
            WebView.HitTestResult.UNKNOWN_TYPE -> {
                if (dokunulanSekmeId == kaynak.id && e.parmakBasili) {
                    basilanBaglantiyiBul(wv, ::menuAc)
                }
                return false
            }
            else -> return false
        }
        wv.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        return true
    }

    /** WebView bağlantı türünü bildirmediyse, basılan öğenin bağlantı atasına bak. */
    @Suppress("DEPRECATION") // Dokunma koordinatı piksel, elementFromPoint CSS pikseli kullanır.
    private fun basilanBaglantiyiBul(wv: WebView, bulundu: (String?, String?, String?) -> Unit) {
        val olcek = wv.scale.takeIf { it.isFinite() && it > 0f } ?: return
        val x = yerelDokunX / olcek
        val y = yerelDokunY / olcek
        wv.evaluateJavascript("""
            (() => {
                const element = document.elementFromPoint($x, $y);
                const link = element?.closest('a[href]');
                if (!link || !/^https?:$/i.test(link.protocol)) return null;
                return {url: link.href, title: (link.innerText || link.textContent || '').trim().slice(0, 200)};
            })();
        """.trimIndent()) { sonuc ->
            val nesne = runCatching { JSONObject(sonuc) }.getOrNull() ?: return@evaluateJavascript
            val adres = nesne.optString("url")
            if (Uri.parse(adres).scheme?.lowercase() !in listOf("http", "https")) return@evaluateJavascript
            bulundu(adres, null, nesne.optString("title").takeIf { it.isNotBlank() })
        }
    }

    private fun baglamMenusu(kaynak: Sekme, baglanti: String?, gorsel: String?, yazi: String?) {
        val I = Icons.Filled
        val l = mutableListOf<com.erkanoz.gezer.ui.BaglamEylemi>()
        fun ekle(ad: String, ikon: androidx.compose.ui.graphics.vector.ImageVector, hizli: Boolean = false, f: () -> Unit) {
            l += com.erkanoz.gezer.ui.BaglamEylemi(ad, ikon, hizli, f)
        }
        val gizli = kaynak.gizli
        var baslik = yazi
        var alt = ""
        var simge: String? = null
        val sema = baglanti?.substringBefore(':')?.lowercase()
        when {
            baglanti != null && (sema == "http" || sema == "https") -> {
                simge = baglanti
                alt = gorunenAdresKisa(baglanti)
                if (baslik == null) baslik = alanAdi(baglanti).ifBlank { baglanti }
                ekle(if (gizli) "Gizli sekme" else "Yeni sekme", I.Add, hizli = true) { sekmeler.yeni(baglanti, gizli = gizli) }
                if (e.genisEkran) ekle("Yan bölme", I.VerticalSplit, hizli = true) {
                    if (sekmeler.bolunmus) {
                        val s = sekmeler.yeni(baglanti, goster = false, gizli = gizli)
                        sekmeler.buyuk = 0
                        sekmeler.karsiBolmeyeKoy(s, kaynak)
                    } else sekmeler.yeni(baglanti, yanBolmede = true, gizli = gizli)
                }
                ekle("Kopyala", I.ContentCopy, hizli = true) { kopyala(baglanti) }
                ekle("Paylaş", I.Share, hizli = true) { e.paylas(baglanti, baslik ?: "") }
                ekle("Aynı sekmede aç", I.Language) { sekmeler.ac(kaynak, baglanti) }
                ekle("Arka planda aç", I.Layers) { sekmeler.yeni(baglanti, goster = false, gizli = gizli); e.bildir("Arka planda açıldı") }
                if (!gizli) ekle("Gizli sekmede aç", I.VisibilityOff) { sekmeler.yeni(baglanti, gizli = true) }
                ekle("Başka uygulamada aç", I.OpenInNew) {
                    e.disariAc(Intent.createChooser(Intent(Intent.ACTION_VIEW, Uri.parse(baglanti)), null))
                }
                ekle("QR kodu", I.QrCode2) { e.ui.qr = baglanti }
                if (yazi != null) ekle("Bağlantı yazısını kopyala", I.TextFields) { kopyala(yazi) }
            }
            baglanti != null && sema == "tel" -> {
                val no = Uri.decode(baglanti.substringAfter(':'))
                baslik = no; alt = "Telefon numarası"
                ekle("Ara", I.Call, hizli = true) { e.disariAc(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(no)))) }
                ekle("Mesaj", I.Sms, hizli = true) { e.disariAc(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(no)))) }
                ekle("Kopyala", I.ContentCopy, hizli = true) { kopyala(no) }
                ekle("Kişilere ekle", I.PersonAdd, hizli = true) {
                    e.disariAc(Intent(android.provider.ContactsContract.Intents.Insert.ACTION)
                        .setType(android.provider.ContactsContract.RawContacts.CONTENT_TYPE)
                        .putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, no))
                }
            }
            baglanti != null && sema == "mailto" -> {
                val adres = Uri.decode(baglanti.substringAfter(':').substringBefore('?'))
                baslik = adres; alt = "E-posta"
                ekle("E-posta yaz", I.Email, hizli = true) { e.disariAc(Intent(Intent.ACTION_SENDTO, Uri.parse(baglanti))) }
                ekle("Kopyala", I.ContentCopy, hizli = true) { kopyala(adres) }
                ekle("Kişilere ekle", I.PersonAdd, hizli = true) {
                    e.disariAc(Intent(android.provider.ContactsContract.Intents.Insert.ACTION)
                        .setType(android.provider.ContactsContract.RawContacts.CONTENT_TYPE)
                        .putExtra(android.provider.ContactsContract.Intents.Insert.EMAIL, adres))
                }
            }
            baglanti != null && sema == "geo" -> {
                alt = "Adres"
                if (baslik == null) baslik = Uri.decode(baglanti.substringAfter("q="))
                ekle("Haritada aç", I.Map, hizli = true) { e.disariAc(Intent(Intent.ACTION_VIEW, Uri.parse(baglanti))) }
                ekle("Kopyala", I.ContentCopy, hizli = true) { kopyala(baslik ?: "") }
            }
            baglanti != null && baglanti.isNotBlank() && !baglanti.startsWith("javascript:") -> {
                baslik = baslik ?: baglanti
                ekle("Kopyala", I.ContentCopy, hizli = true) { kopyala(baglanti) }
                ekle("Başka uygulamada aç", I.OpenInNew, hizli = true) {
                    e.disariAc(Intent.createChooser(Intent(Intent.ACTION_VIEW, Uri.parse(baglanti)), null))
                }
            }
        }
        val gorselVar = gorsel != null && (gorsel.startsWith("http") || gorsel.startsWith("data:"))
        if (gorselVar) {
            gorsel!!
            val yalniz = l.isEmpty()
            if (yalniz) { baslik = "Görsel"; alt = if (gorsel.startsWith("http")) gorunenAdresKisa(gorsel) else "Sayfadaki görsel" }
            ekle("Görseli indir", I.Download, hizli = yalniz) {
                val s = sekmeler.odakta
                val i = app.indirmeler.baslat(gorsel, kimlik, null, null, s?.adres.orEmpty(),
                    cerez = s?.let { cerez(it, gorsel) }, gizli = s?.gizli == true)
                e.bildir(if (i == null) "Bu görsel indirilemiyor." else "İndiriliyor: ${i.dosyaAdi}")
            }
            if (gorsel.startsWith("http")) {
                ekle("Görselle ara", I.ImageSearch, hizli = yalniz) {
                    sekmeler.yeni("https://lens.google.com/uploadbyurl?url=" + Uri.encode(gorsel), gizli = gizli)
                }
                ekle("Görseli yeni sekmede aç", I.Image, hizli = yalniz) { sekmeler.yeni(gorsel, gizli = gizli) }
                ekle("Görsel adresini kopyala", I.ContentCopy, hizli = yalniz) { kopyala(gorsel) }
            }
        }
        if (l.isEmpty()) return
        menuParmakta = e.parmakBasili; menuBasX = dokunX; menuBasY = dokunY
        e.ui.baglamAc(com.erkanoz.gezer.ui.BaglamIstegi(baslik ?: "", alt, simge, if (gorselVar) gorsel else null, l, dokunX, dokunY, kaynak))
    }

    private fun gorunenAdresKisa(a: String) =
        runCatching { Uri.decode(a) }.getOrDefault(a).removePrefix("https://").removePrefix("http://").removePrefix("www.").take(200)


    /** `hassas`: şifre ve tek kullanımlık kod; Android pano önizlemesinde göstermez. */
    fun kopyala(metin: String, hassas: Boolean = false) {
        val clip = ClipData.newPlainText("Gezer", metin)
        if (hassas) clip.description.extras = android.os.PersistableBundle().apply {
            putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
        e.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    }

    // ── GİRİŞ FORMLARI ve ŞİFRE KASASI ───────────────────────────────────────

    /**
     * Uygulama gibi çalışan sitelerde (AvukatOS, Gmail, panolar) sayfanın kendisi
     * kaymaz; içindeki listeler kayar ve WebView bunu bildirmez. Sayfaya konan küçük
     * betik, içteki her kaymanın miktarını (kare başına toplu) Gezer'e iletir;
     * adres çubuğu bunlara da göre gizlenip açılır.
     */
    private fun kaydirmaIzleyicisiniKur(wv: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        WebViewCompat.addWebMessageListener(wv, "gezerKaydir", setOf("*")) { view, mesaj, _, anaCerceve, _ ->
            if (!anaCerceve || sekmeler.odakta?.webView !== view) return@addWebMessageListener
            val p = mesaj.data?.split(',') ?: return@addWebMessageListener
            if (p[0] == "odak") { e.sayfadaYaziliyor = p.getOrNull(1) == "1"; return@addWebMessageListener }
            @Suppress("DEPRECATION") val yogunluk = view.scale // CSS pikseli → ekran pikseli
            val dy = ((p.getOrNull(0)?.toDoubleOrNull() ?: return@addWebMessageListener) * yogunluk).toFloat()
            // İçteki listenin kayması: yalnız parmak ekrandayken ve parmağın yolu kadar sayılır.
            e.cubukKaydirma(dy, iceriden = true)
        }
        WebViewCompat.addDocumentStartJavaScript(wv, ICTEN_KAYDIRMA, setOf("*"))
    }

    /**
     * Video kanalı (`assets/video.js`, her çerçevede): sesli video oynayınca yüzen pencere
     * hazırlanır; tam ekran hareketleri ve yüzen pencere düğmeleri komutlarını buradan yollar.
     */
    private fun videoKanaliniKur(wv: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        WebViewCompat.addWebMessageListener(wv, "gezerVideo", setOf("*")) { view, mesaj, _, _, cevap ->
            val s = sekmeler.bul(view) ?: return@addWebMessageListener
            val m = runCatching { JSONObject(mesaj.data ?: "") }.getOrNull() ?: return@addWebMessageListener
            when (m.optString("t")) {
                "oynuyor" -> {
                    s.videoKanal = cevap
                    val g = m.optInt("g"); val y = m.optInt("y")
                    // Android yüzen pencerede 2.39:1 ile 1:2.39 arasını kabul eder.
                    if (g > 0 && y > 0) s.videoOran = android.util.Rational(g, y).let { r ->
                        when { r.toFloat() > 2.39f -> android.util.Rational(239, 100); r.toFloat() < 0.42f -> android.util.Rational(100, 239); else -> r }
                    }
                    s.videoSesli = true
                }
                "durdu" -> if (s.videoKanal == null || s.videoKanal === cevap) s.videoSesli = false
            }
            e.pipGuncelle()
        }
        WebViewCompat.addDocumentStartJavaScript(wv, VIDEO_BETIGI, setOf("*"))
    }

    private val VIDEO_BETIGI by lazy { e.assets.open("video.js").bufferedReader().use { it.readText() } }

    /** Sekmedeki videoya komut: "atla,10", "hiz,2", "oynat", "pipAc"... Kanal yoksa ana çerçeveye. */
    fun videoKomut(s: Sekme, komut: String) {
        val k = s.videoKanal
        if (k != null && runCatching { k.postMessage(komut) }.isSuccess) return
        s.webView?.evaluateJavascript("window.gezerVideo&&window.gezerVideo.onmessage&&window.gezerVideo.onmessage({data:'$komut'})", null)
    }

    private val ICTEN_KAYDIRMA = "(function(){if(window.__gezerKaydir||!window.gezerKaydir)return;window.__gezerKaydir=1;" +
        "var son=new WeakMap(),bek=0,ust=0,kare=0;" +
        "document.addEventListener('scroll',function(o){var t=o.target;" +
        "if(!t||t===document||t===document.documentElement||t===document.body||typeof t.scrollTop!=='number')return;" +
        "var y=t.scrollTop,e=son.get(t);son.set(t,y);if(e===undefined||t.clientHeight<window.innerHeight*0.4)return;" +
        "bek+=y-e;ust=y;if(!kare)kare=requestAnimationFrame(function(){kare=0;if(bek){gezerKaydir.postMessage(bek+','+ust);bek=0;}});},true);" +
        // Yazı alanı odak alınca/bırakınca: adres çubuğu yazılan alanın üstünü örtmesin.
        "function yazi(t){if(!t)return false;if(t.isContentEditable)return true;var n=t.tagName;if(n==='TEXTAREA'||n==='SELECT')return n==='TEXTAREA';" +
        "if(n!=='INPUT')return false;var y=(t.type||'text').toLowerCase();return ['button','checkbox','radio','submit','reset','file','image','range','color','hidden'].indexOf(y)<0;}" +
        "document.addEventListener('focusin',function(o){if(yazi(o.target))gezerKaydir.postMessage('odak,1');},true);" +
        "document.addEventListener('focusout',function(o){if(yazi(o.target))setTimeout(function(){if(!yazi(document.activeElement))gezerKaydir.postMessage('odak,0');},50);},true);})()"

    /**
     * Yüzen cam için sayfanın rengi (Mica gibi): üstte sitenin tema rengi (meta theme-color), yoksa
     * çubuğun altına düşen öğenin arka planı; altta da alt kenardaki öğenin. Şeffaf öğelerde üst
     * öğeye çıkılır.
     */
    private val RENK_BETIGI = "(function(){function bg(e){while(e){var b=getComputedStyle(e).backgroundColor;" +
        "if(b&&b!=='transparent'&&b.indexOf('rgba(0, 0, 0, 0)')<0)return b;e=e.parentElement;}" +
        "return getComputedStyle(document.documentElement).backgroundColor||'rgb(255,255,255)';}" +
        "var m=document.querySelector('meta[name=theme-color]');var x=innerWidth/2;" +
        "return JSON.stringify({tema:m?m.getAttribute('content'):'',ust:bg(document.elementFromPoint(x,6)),alt:bg(document.elementFromPoint(x,innerHeight-6))});})()"

    fun renkOku(view: WebView, s: Sekme) {
        view.evaluateJavascript(RENK_BETIGI) { j ->
            val o = runCatching { JSONObject(org.json.JSONTokener(j).nextValue() as String) }.getOrNull() ?: return@evaluateJavascript
            s.renkUst = renkCoz(o.optString("tema")) ?: renkCoz(o.optString("ust")) ?: 0
            s.renkAlt = renkCoz(o.optString("alt")) ?: 0
        }
    }

    private fun renkCoz(c: String): Int? {
        val t = c.trim()
        if (t.isEmpty()) return null
        Regex("rgba?\\(([\\d.]+),\\s*([\\d.]+),\\s*([\\d.]+)(?:,\\s*([\\d.]+))?").find(t)?.let { m ->
            val (r, g, b) = m.destructured
            val a = m.groupValues[4].toFloatOrNull() ?: 1f
            if (a < 0.5f) return null
            return android.graphics.Color.rgb(r.toFloat().toInt(), g.toFloat().toInt(), b.toFloat().toInt())
        }
        return runCatching { android.graphics.Color.parseColor(t) }.getOrNull()
    }

    /**
     * Otomatik oynatma (Chrome kuralı): sessiz video kendiliğinden oynar; sesli video yalnız
     * kullanıcı sayfaya dokunduktan / tıkladıktan sonra. Etkileşimden önce sesli `play()`
     * reddedilir (NotAllowedError, Chrome'daki gibi), `autoplay` ile başlayan sesli medya durdurulur.
     */
    private val OYNATMA_BETIGI = "(function(){if(window.__gezerOynat)return;window.__gezerOynat=1;" +
        "function aktif(){return !!(navigator.userActivation&&navigator.userActivation.hasBeenActive);}" +
        "function sesli(m){return !m.muted&&m.volume>0;}" +
        "var oynat=HTMLMediaElement.prototype.play;" +
        "HTMLMediaElement.prototype.play=function(){if(sesli(this)&&!aktif())" +
        "return Promise.reject(new DOMException('play() kullanıcı etkileşimi gerektirir','NotAllowedError'));" +
        "return oynat.apply(this,arguments);};" +
        "document.addEventListener('play',function(o){var m=o.target;if(m&&m.pause&&sesli(m)&&!aktif())m.pause();},true);})()"

    /** Sayfanın kendi oluşturduğu dosya (blob:/data:) parça parça geliyor. */
    private class GelenDosya(val ad: String, val tur: String, val kaynak: String, val gizli: Boolean, val gecici: java.io.File,
                             val cikti: java.io.OutputStream, var yazilan: Long = 0)
    private val gelenler = HashMap<String, GelenDosya>()

    /**
     * Web uygulamalarının bellekte oluşturup indirttiği dosyalar (AvukatOS evrakı,
     * UDF/DOCX dilekçe, dışa aktarımlar). WebView'in indirme dinleyicisi bunlara
     * ulaşamaz (adres hemen iptal edilir); `indir.js` dosyayı tıklama anında yakalar,
     * burada geçici dosyaya yazılıp İndirmeler'e eklenir.
     */
    private fun indirmeYakalayicisiniKur(wv: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        WebViewCompat.addWebMessageListener(wv, "gezerIndir", setOf("*")) { view, mesaj, _, _, _ ->
            val m = runCatching { JSONObject(mesaj.data ?: "") }.getOrNull() ?: return@addWebMessageListener
            val id = m.optString("id").take(64).ifBlank { return@addWebMessageListener }
            when (m.optString("t")) {
                "bas" -> {
                    if (gelenler.size > 8) return@addWebMessageListener
                    val boyut = m.optLong("boyut")
                    if (boyut > 500L * 1024 * 1024) { e.bildir("Dosya çok büyük (500 MB üstü)."); return@addWebMessageListener }
                    val tur = m.optString("tur").ifBlank { "application/octet-stream" }
                    val uzanti = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(tur)
                    val ad = m.optString("ad").trim().take(150).ifBlank { "indirme" + (uzanti?.let { ".$it" } ?: "") }
                    val gecici = java.io.File(e.cacheDir, "gelen-${id.filter { it.isLetterOrDigit() || it == '-' }}")
                    val kaynak = sekmeler.bul(view) ?: return@addWebMessageListener
                    gelenler[id] = GelenDosya(ad, tur, kaynak.adres, kaynak.gizli, gecici, gecici.outputStream().buffered())
                    bildirimIzni()
                    e.bildir("İndiriliyor: $ad")
                }
                "parca" -> {
                    val g = gelenler[id] ?: return@addWebMessageListener
                    runCatching {
                        val bayt = android.util.Base64.decode(m.optString("veri"), android.util.Base64.DEFAULT)
                        g.cikti.write(bayt); g.yazilan += bayt.size
                    }.onFailure { gelenler.remove(id); runCatching { g.cikti.close() }; g.gecici.delete() }
                }
                "son" -> {
                    val g = gelenler.remove(id) ?: return@addWebMessageListener
                    runCatching { g.cikti.close() }
                    e.lifecycleScope.launch {
                        val i = app.indirmeler.yerelEkle(g.ad, g.tur, g.kaynak, gizli = g.gizli) { f -> g.gecici.copyTo(f, overwrite = true) }
                        g.gecici.delete()
                        e.bildir(if (i != null) "İndirildi: ${i.dosyaAdi}" else "Dosya kaydedilemedi.")
                        i?.let { app.indirmeler.bitince?.invoke(it) }
                    }
                }
                "hata" -> gelenler.remove(id)?.let { runCatching { it.cikti.close() }; it.gecici.delete(); e.bildir("Dosya okunamadı.") }
            }
        }
        WebViewCompat.addDocumentStartJavaScript(wv, indirBetigi, setOf("*"))
    }

    private fun formYardimcisiniKur(wv: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        WebViewCompat.addWebMessageListener(wv, "gezerForm", setOf("*")) { view, mesaj, koken, anaCerceve, cevap ->
            if (!anaCerceve || app.ayarlar.androidOtomatikDoldur) return@addWebMessageListener
            val s = sekmeler.bul(view) ?: return@addWebMessageListener
            // Kökeni sayfa değil WebView bildirir: bir site başka sitenin şifresini isteyemez.
            // Yalnız https. Geliştirme sürümünde ek olarak emülatörden bilgisayardaki yerel test sunucusu (10.0.2.2).
            val k = kokeni(koken.toString())?.takeIf {
                it.startsWith("https://") || (BuildConfig.DEBUG && it.startsWith("http://10.0.2.2"))
            } ?: return@addWebMessageListener
            val m = runCatching { JSONObject(mesaj.data ?: "") }.getOrNull() ?: return@addWebMessageListener
            val kasa = app.kasa
            when (m.optString("t")) {
                "form" -> {
                    if (s.doldurTeklifi != null) return@addWebMessageListener
                    val kayitlar = kasa.kokeneGore(k)
                    if (kayitlar.isEmpty()) return@addWebMessageListener
                    // Tek hesap ve kasa AÇIK (son doğrulamadan 5 dk içinde): sormadan doldur.
                    // Kilitliyse ya da birden çok hesap varsa "Doldur" çubuğu.
                    val tek = kayitlar.singleOrNull()
                    val sifre = tek?.let { runCatching { kasa.coz(it) }.getOrNull() }
                    if (tek != null && sifre != null) {
                        cevap.postMessage(JSONObject().put("t", "doldur").put("kullanici", tek.kullanici).put("sifre", sifre).toString())
                        bilinen[hesap(tek.koken, tek.kullanici)] = ozet(tek.koken, tek.kullanici, sifre)
                    } else s.doldurTeklifi = DoldurTeklifi(k, kayitlar, cevap)
                }
                "kaydet" -> {
                    if (s.gizli) return@addWebMessageListener // gizli sekmede şifre kaydedilmez
                    val kullanici = m.optString("kullanici").take(256)
                    val sifre = m.optString("sifre")
                    if (sifre.isEmpty() || sifre.length > 512 || kasa.asla(k)) return@addWebMessageListener
                    val oz = ozet(k, kullanici, sifre)
                    if (bilinen[hesap(k, kullanici)] == oz) return@addWebMessageListener
                    if (!kasa.kullanilabilir()) {
                        if (!kilitsizUyarildi) e.bildir("Şifreleri kaydetmek için telefonda ekran kilidi gerekli.")
                        kilitsizUyarildi = true
                        return@addWebMessageListener
                    }
                    if (!kasaDenetlendi) {
                        kasaDenetlendi = true
                        val silinen = runCatching { kasa.gecersizseYenile() }.getOrDefault(0)
                        if (silinen > 0) e.bildir("Ekran kilidi değiştiği için eski $silinen şifre açılamıyordu; kasa yenilendi.")
                    }
                    // SORMADAN kaydet (açık anahtarla; doğrulama gerekmez), kısa bildirim göster.
                    runCatching { kasa.kaydetSessiz(k, kullanici, sifre) }
                        .onSuccess { (id, onceki) ->
                            bilinen[hesap(k, kullanici)] = oz
                            s.kayitBildirimi = KayitBildirimi(k, kullanici, id, onceki)
                        }
                        .onFailure { e.bildir("Şifre kaydedilemedi.") }
                }
            }
        }
        formBetikleri[wv] = WebViewCompat.addDocumentStartJavaScript(wv, formBetigi, setOf("*"))
    }

    private fun ozet(koken: String, kullanici: String, sifre: String): String =
        MessageDigest.getInstance("SHA-256").digest("$koken\u0000$kullanici\u0000$sifre".toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun doldur(s: Sekme, kayit: Kayit) {
        val t = s.doldurTeklifi ?: return
        // Teklif geldikten sonra sayfa başka siteye geçtiyse şifre gönderilmez.
        if (kokeni(s.webView?.url.orEmpty()) != t.koken || kayit.koken != t.koken) { s.doldurTeklifi = null; return }
        app.kasa.kilitliIs(e, "${alanAdi(t.koken)} girişini doldur", e::bildir) {
            if (app.ayarlar.androidOtomatikDoldur || s.doldurTeklifi !== t || kokeni(s.webView?.url.orEmpty()) != t.koken)
                return@kilitliIs
            val sifre = app.kasa.coz(kayit)
            t.cevap.postMessage(JSONObject().put("t", "doldur").put("kullanici", kayit.kullanici).put("sifre", sifre).toString())
            bilinen[hesap(kayit.koken, kayit.kullanici)] = ozet(kayit.koken, kayit.kullanici, sifre)
            s.doldurTeklifi = null
        }
    }

    private var kilitsizUyarildi = false
    private var kasaDenetlendi = false

    /** "Geri al": sessiz kaydı önceki hâline döndür. `asla`: bu sitede bir daha kaydetme. */
    fun kaydiGeriAl(s: Sekme, asla: Boolean) {
        val b = s.kayitBildirimi ?: return
        app.kasa.geriAl(b)
        bilinen.remove(hesap(b.koken, b.kullanici)) // kasadaki şifre artık başka (ya da yok)
        if (asla) app.kasa.aslaEkle(b.koken)
        s.kayitBildirimi = null
    }
}
