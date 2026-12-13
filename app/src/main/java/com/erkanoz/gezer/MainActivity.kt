package com.erkanoz.gezer

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.WindowInsets
import android.view.KeyEvent as K
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.erkanoz.gezer.sekme.SekmeYoneticisi
import com.erkanoz.gezer.sekme.OturumDurumu
import com.erkanoz.gezer.ui.GezerTema
import com.erkanoz.gezer.ui.Panel
import com.erkanoz.gezer.ui.TarayiciEkrani
import com.erkanoz.gezer.uyap.UyapKoprusu
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    companion object {
        const val INDIRMELERI_AC = "com.erkanoz.gezer.INDIRMELER"
        const val PIP_EYLEMI = "com.erkanoz.gezer.PIP"
    }

    lateinit var app: GezerApp
    lateinit var sekmeler: SekmeYoneticisi
    lateinit var motor: Motor
    private val oturumDurumu by lazy { OturumDurumu(java.io.File(filesDir, "web-oturumu")) }
    /** AvukatOS sözleşmesi: hatırlatma, takvim, bildirim, imza kodu, paylaşılan dosyalar. */
    val avukatos by lazy { com.erkanoz.gezer.avukatos.AvukatosKoprusu(this) }

    /**
     * Bildirim izni (Android 13+): bir kez sorulur. `gerekli` (hatırlatma, imza kodu): izin daha
     * önce reddedildiyse sessiz kalınmaz; söylenir ve telefonun bildirim ayarı açılır.
     */
    fun bildirimIzniIste(gerekli: Boolean = false) {
        val izin = android.Manifest.permission.POST_NOTIFICATIONS
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, izin) == android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val t = getSharedPreferences("gezer", MODE_PRIVATE)
        if (t.getBoolean("bildirimSoruldu", false)) {
            if (gerekli) {
                bildir("Gezer'in bildirim izni kapalı: hatırlatma gösterilemez. Açman için ayar açılıyor.")
                kilitAtla = true
                runCatching { startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)) }
            }
            return
        }
        t.edit().putBoolean("bildirimSoruldu", true).apply()
        androidIzniIste(arrayOf(izin)) {}
    }
    lateinit var uyap: UyapKoprusu

    /** Telefonun katlama durumu (kapalıyken yok). */
    var katlama by mutableStateOf<FoldingFeature?>(null)
        private set
    /** Bileşenler düzeni seçerken günceller; UYAP ve açılır pencereler okur. */
    var genisEkran = false

    /**
     * Odaktaki sekmenin çubuk hâli: 0 = çubuk görünür, 1 = kaydırılıp çekildi. Ara değerler
     * parmağı izler (Chrome'un kaydırmaya bağlı çubukları gibi); parmak kalkınca 0 ya da 1'e oturur.
     * Her sekme kendi hâlini tutar (yan yana bölmeler birbirini oynatmaz).
     */
    var cubukK: Float
        get() = if (::sekmeler.isInitialized) sekmeler.odakta?.cubukK ?: 0f else 0f
        private set(v) { if (::sekmeler.isInitialized) sekmeler.odakta?.cubukK = v }
    private var yerlesme: kotlinx.coroutines.Job? = null

    /** Uç nokta: çubuk çekilmiş mi. Yazınca yumuşakça oraya oturur. */
    var cubukGizli: Boolean
        get() = cubukK >= 0.5f
        set(v) = yerles(if (v) 1f else 0f)

    private fun yerles(hedef: Float) {
        yerlesme?.cancel()
        val s = if (::sekmeler.isInitialized) sekmeler.odakta else null
        if (s == null || s.cubukK == hedef) return
        // Compose animasyonu kare saati (MonotonicFrameClock) ister: AndroidUiDispatcher.Main onu sağlar.
        yerlesme = lifecycleScope.launch(androidx.compose.ui.platform.AndroidUiDispatcher.Main) {
            androidx.compose.animation.core.animate(s.cubukK, hedef,
                animationSpec = androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { v, _ -> s.cubukK = v }
        }
    }

    /** Sayfada bir yazı alanı odakta (klavye sayfa için açık): şerit çekilir. */
    var sayfadaYaziliyor by mutableStateOf(false)

    /** Parmak ekranda mı (aşağı çekip yenileme için). */
    var parmakBasili = false

    // ── Parmakla bağlı çubuk (Codex/Chromium "browser controls" modeli) ──
    private var hareketVar = false
    private var dikey: Boolean? = null
    private var basX = 0f
    private var basYk = 0f
    private var sonParmakY = 0f
    private var sonParmakFark = 0f
    private var tabanUc = 0f
    private var gozlenen = 0f
    private var tersBirikim = 0f
    private var iceridenKaydi = false
    private val hizIzi = android.view.VelocityTracker.obtain()

    private fun dp(d: Float) = d * resources.displayMetrics.density

    /**
     * WebView'e dokunuş. Çubuğu yalnız parmak ekrandayken ve sayfa gerçekten kayarken
     * oynatırız; parmak kalkınca TEK karar verilir. Parmaktan sonra süren kayma (fırlatma
     * ataleti) çubuğa dokunmaz.
     */
    /** Hız ölçere ekran koordinatıyla ekle (üst çubuk kipinde sayfa parmakla birlikte kayar). */
    private fun hamEkle(olay: android.view.MotionEvent) {
        val k = android.view.MotionEvent.obtain(olay)
        k.setLocation(olay.rawX, olay.rawY)
        hizIzi.addMovement(k); k.recycle()
    }

    fun cubukDokunus(olay: android.view.MotionEvent, wv: android.webkit.WebView) {
        when (olay.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                yerlesme?.cancel()
                hareketVar = true; dikey = null
                basX = olay.rawX; basYk = olay.rawY; sonParmakY = olay.rawY; sonParmakFark = 0f
                tabanUc = if (cubukK >= 0.5f) 1f else 0f
                gozlenen = 0f; tersBirikim = 0f; iceridenKaydi = false
                hizIzi.clear(); hamEkle(olay)
            }
            android.view.MotionEvent.ACTION_POINTER_DOWN -> { if (hareketVar) { hareketVar = false; yerles(tabanUc) } }
            android.view.MotionEvent.ACTION_MOVE -> {
                if (!hareketVar) return
                hamEkle(olay)
                sonParmakFark = olay.rawY - sonParmakY
                sonParmakY = olay.rawY
                if (dikey == null) {
                    val dx = kotlin.math.abs(olay.rawX - basX); val dy = kotlin.math.abs(olay.rawY - basYk)
                    val esik = maxOf(android.view.ViewConfiguration.get(this).scaledTouchSlop.toFloat(), dp(12f))
                    if (dx > esik || dy > esik) dikey = dy >= 1.5f * dx
                }
            }
            android.view.MotionEvent.ACTION_UP -> {
                if (!hareketVar) return
                hareketVar = false
                hamEkle(olay); hizIzi.computeCurrentVelocity(1000)
                val hiz = hizIzi.yVelocity // parmak yukarı: negatif (içerik aşağı kayar → çubuk küçülür)
                val kokKaydirilabilir = wv.canScrollVertically(1) || wv.canScrollVertically(-1)
                val hedef = when {
                    // Sayfanın en üstüne dönüldü (kök kaydırılabilir bir sayfada): tam çubuk.
                    dikey == true && kokKaydirilabilir && !wv.canScrollVertically(-1) && !iceridenKaydi -> 0f
                    dikey != true -> tabanUc
                    tabanUc == 0f -> if (cubukK >= 0.6f || (hiz < -dp(900f) && gozlenen >= dp(20f))) 1f else 0f
                    else -> if (cubukK <= 0.3f || (hiz > dp(1500f) && -gozlenen >= dp(40f))) 0f else 1f
                }
                yerles(hedef)
            }
            android.view.MotionEvent.ACTION_CANCEL -> { if (hareketVar) { hareketVar = false; yerles(tabanUc) } }
        }
    }

    /**
     * Sayfa (kök ya da içteki liste) `dy` piksel kaydı (+: aşağı). Yalnız parmak ekrandayken,
     * dikey hareket kilitliyken ve parmağın o karedeki yolu kadar sayılır (sayfanın kendi
     * kaydırmaları, ataleti, betik kaymaları sayılmaz). 12 dp ters yol olmadan yön değişmez.
     */
    fun cubukKaydirma(dy: Float, iceriden: Boolean = false) {
        if (!hareketVar || dikey != true || dy == 0f) return
        // İçerik parmakla ters yönde kayar: parmak yukarı (fark < 0) → içerik aşağı (dy > 0).
        if ((dy > 0) == (sonParmakFark > 0) && sonParmakFark != 0f) return
        val butce = kotlin.math.abs(sonParmakFark) * 1.25f + dp(2f)
        var d = dy.coerceIn(-butce, butce)
        if (iceriden) iceridenKaydi = true
        val yon = if (cubukK > 0f && cubukK < 1f) 0f else if (cubukK >= 1f) -1f else 1f
        // Uçtayken ters yönde 12 dp birikmeden kıpırdama (titremeyi keser).
        if ((yon == 1f && d < 0) || (yon == -1f && d > 0)) return
        if (cubukK <= 0f && d > 0 || cubukK >= 1f && d < 0) {
            tersBirikim += kotlin.math.abs(d)
            if (tersBirikim < dp(12f)) return
        }
        gozlenen += d
        // Asimetrik: çekilmek kolay (48 dp), açılmak bilinçli (160 dp). Okurken ufak geri
        // kaydırmalar çubuğu açmaz; yalnız biraz görünüp geri çekilir.
        cubukK = (cubukK + d / (if (d > 0) dp(48f) else dp(160f))).coerceIn(0f, 1f)
    }

    /** Gizli sekmeler kilitli: uygulamaya dönünce parmak izi / ekran kilidi ister. */
    var gizliKilitli by mutableStateOf(false)

    /** Gizli sekme ekrandayken ekran görüntüsü ve son uygulamalar önizlemesi kapalı. */
    fun gizliGorunur(gorunur: Boolean) {
        setRecentsScreenshotEnabled(!sekmeler.gizliVar)
        // Geliştirme sürümünde test ekran görüntüleri alınabilsin.
        if (gorunur && !BuildConfig.DEBUG) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
    }

    /** Parmak izi ya da ekran kilidiyle doğrula. Ekran kilidi yoksa doğrudan geçer. */
    fun kimlikDogrula(neden: String, basarili: () -> Unit) {
        val km = getSystemService(android.app.KeyguardManager::class.java)
        if (km?.isDeviceSecure != true) { basarili(); return }
        kilitAtla = true
        androidx.biometric.BiometricPrompt(this, androidx.core.content.ContextCompat.getMainExecutor(this),
            object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) = basarili()
            }).authenticate(androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                .setTitle("Gezer").setSubtitle(neden)
                .setAllowedAuthenticators(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build())
    }

    /** Yazdır ya da PDF olarak kaydet (Android'in yazdırma ekranı "PDF olarak kaydet" sunar). */
    fun yazdir(s: com.erkanoz.gezer.sekme.Sekme) {
        val wv = s.webView ?: return
        val ad = s.gorunenBaslik.replace(Regex("[\\\\/:*?\"<>|]"), " ").take(80).ifBlank { "Gezer" }
        kilitAtla = true
        getSystemService(android.print.PrintManager::class.java)
            .print(ad, wv.createPrintDocumentAdapter(ad), android.print.PrintAttributes.Builder().build())
    }

    private var izinSonucu: ((Map<String, Boolean>) -> Unit)? = null
    private val androidIzni = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { sonuc ->
        izinSonucu?.invoke(sonuc)
        izinSonucu = null
    }

    /** Android çalışma zamanı izni (kamera, mikrofon, konum, bildirim). */
    fun androidIzniIste(izinler: Array<String>, sonuc: (Map<String, Boolean>) -> Unit) {
        izinSonucu?.invoke(emptyMap())
        izinSonucu = sonuc
        kilitAtla = true
        androidIzni.launch(izinler)
    }

    fun metinPaylas(metin: String, baslik: String) {
        kilitAtla = true
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, metin).putExtra(Intent.EXTRA_SUBJECT, baslik), null))
    }

    private var tamEkranGorunum: View? = null
    private var tamEkranGeri: WebChromeClient.CustomViewCallback? = null

    private val dosyaSecimi = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        motor.dosyaSecildi(it.resultCode, it.data)
    }

    /** Arayüz durumu (açık panel, sürüklenen sekme). Etkinlik ömrü boyunca tek. */
    val ui = com.erkanoz.gezer.ui.ArayuzDurumu()
    /** Katmanların cam (mica) zemini için sayfanın bulanık anlık görüntüsü. */
    val cam = com.erkanoz.gezer.ui.CamArka(this)

    /** GitHub'dan sürüm denetimi ve kurulum. */
    val guncelleyici get() = app.guncelleyici

    /** Koyu tema etkin mi (WebView'ler sayfaları buna göre koyulaştırır). */
    var koyuTema = false
        private set

    private val duvarResmi = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@registerForActivityResult
        lifecycleScope.launch { if (!app.ayarlar.resimYukle(uri)) bildir("Resim açılamadı.") }
    }

    fun duvarResmiSec() = duvarResmi.launch(
        androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    /** Tema değişti: bütün sekmelerin sayfaları da koyu/açık gösterilsin. */
    fun temaUygula(koyu: Boolean) {
        if (koyu == koyuTema) return
        koyuTema = koyu
        sayfaTemasiniYenile()
    }

    fun sayfaTemasiniYenile() {
        sekmeler.sekmeler.forEach { s -> s.webView?.let { motor.temaUygula(it) } }
    }

    /** Durum ve gezinme çubuğu simgeleri: zemin koyuysa açık simge. */
    fun sistemSimgeleri(zeminKoyu: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !zeminKoyu
            isAppearanceLightNavigationBars = !zeminKoyu
        }
    }

    // ── ŞİFRELİ YEDEK ──
    private var yedekParolasi: CharArray? = null
    /** Yedek işleniyor (parola türetme ~1 sn): ayarlarda gösterilir. */
    var yedekSuruyor by mutableStateOf(false)
        private set

    private val yedekKaydet = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val parola = yedekParolasi; yedekParolasi = null
        if (uri == null || parola == null) return@registerForActivityResult
        yedekSuruyor = true
        lifecycleScope.launch {
            val sonuc = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val b = com.erkanoz.gezer.ayar.Yedek.olustur(this@MainActivity, parola)
                    contentResolver.openOutputStream(uri, "wt")!!.use { it.write(b) }
                }
            }
            parola.fill(' ')
            yedekSuruyor = false
            bildir(if (sonuc.isSuccess) "Yedek kaydedildi. Parolayı unutma: onsuz açılamaz." else "Yedek kaydedilemedi: ${sonuc.exceptionOrNull()?.message}")
        }
    }

    private val yedekAc = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val parola = yedekParolasi; yedekParolasi = null
        if (uri == null || parola == null) return@registerForActivityResult
        yedekSuruyor = true
        lifecycleScope.launch {
            val sonuc = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { com.erkanoz.gezer.ayar.Yedek.coz(com.erkanoz.gezer.ayar.Yedek.oku(this@MainActivity, uri), parola) }
            }
            parola.fill(' ')
            val veri = sonuc.getOrElse { yedekSuruyor = false; bildir(it.message ?: "Yedek açılamadı."); return@launch }
            // Doğrulandı: yaz ve uygulamayı yeniden başlat (bellekteki eski veri üstüne yazmasın).
            com.erkanoz.gezer.ayar.Yedek.yaz(this@MainActivity, veri)
            oturumDurumu.temizle()
            bildir("Yedek geri yüklendi. Gezer yeniden başlıyor…")
            val yeniden = packageManager.getLaunchIntentForPackage(packageName)!!
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(yeniden)
            Runtime.getRuntime().exit(0)
        }
    }

    fun yedekOlustur(parola: CharArray) { yedekParolasi = parola; kilitAtla = true; yedekKaydet.launch(com.erkanoz.gezer.ayar.Yedek.dosyaAdi()) }
    fun yedektenYukle(parola: CharArray) { yedekParolasi = parola; kilitAtla = true; yedekAc.launch(arrayOf("*/*")) }

    private val yerImiDosyasi = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        val html = runCatching { contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() } }.getOrNull()
        if (html == null) { bildir("Dosya okunamadı."); return@registerForActivityResult }
        val n = app.yerImleri.aktar(html)
        bildir(if (n == 0) "Dosyada yeni yer imi bulunamadı." else "$n yer imi aktarıldı.")
    }

    @Suppress("DEPRECATION") // Android 13 ve 14'te durum çubuğu kontrastı pencere üzerinden kapatılır.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
        // Uygulama gerçekten kapatılıp açıldı (sistemin arka planda öldürüp geri getirmesi değil).
        sogukAcilis = savedInstanceState == null
        // Yalnız geliştirme sürümünde: sayfalar bilgisayardaki Chrome DevTools ile incelenebilir.
        if (BuildConfig.DEBUG) android.webkit.WebView.setWebContentsDebuggingEnabled(true)
        app = application as GezerApp
        sekmeler = SekmeYoneticisi(getSharedPreferences("gezer", MODE_PRIVATE))
        uyap = UyapKoprusu(
            sekmeler,
            assets.open("uyap_kopru.js").bufferedReader().use { it.readText() },
            genisEkran = { genisEkran },
            bildir = ::bildir,
        )
        motor = Motor(this, sekmeler, uyap, app)
        sekmeler.webViewKur = motor::kur
        // Geri açılabilecek yerel adresler: çevrimdışı sayfa (.mht) ve İndirmeler'deki PDF.
        sekmeler.yerelArsiv = { a -> motor.arsivAdresiMi(a) || com.erkanoz.gezer.ui.PdfAdres.dosya(app.indirmeler.klasor, a) != null }
        // Sayfadan indirilen PDF iner inmez Gezer'de açılır (iki bölmede karşı bölmede).
        app.indirmeler.bitince = { i ->
            if (i.pdfMi && !i.gizli && System.currentTimeMillis() - i.zaman < 5 * 60_000L && !isFinishing) {
                pdfAc(i.dosyaAdi, kaynakAdres = i.kaynak)
            }
        }
        sekmeler.uyuyunca = motor::unuttur
        sekmeler.kapaninca = { s -> uyap.sekmeKapandi(s.id); s.webView?.let(motor::unuttur) }
        sekmeler.gizlilerBitti = { motor.gizliVeriyiSil(); gizliKilitli = false }
        sekmeler.gizliDesteklenmiyor = {
            bildir("Gizli sekme için Android System WebView’i güncelleyin.")
        }
        // Gizli sekmeler diske yazılmaz; uygulama onlar açıkken kapandıysa kalan gizli oturum verisi şimdi silinir.
        motor.gizliVeriyiSil(acilis = true)
        guncelleyici.gerekirseDenetle(app.ayarlar.guncellemeDenetle)
        getSystemService(android.net.ConnectivityManager::class.java)?.registerDefaultNetworkCallback(agIzleyici)
        androidx.core.content.ContextCompat.registerReceiver(this, pipAlici, android.content.IntentFilter(PIP_EYLEMI),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        sekmeler.geriYukle()
        oturumDurumu.oku(sekmeler.sekmeler)
        sekmeler.arsivle(app.ayarlar.arsivGun).let { n -> if (n > 0) bildir("$n eski sekme arşive kaldırıldı.") }
        esitlemeyiKur()
        niyetIsle(intent)

        // Sekme uyutma: dakikada bir, 10 dakikadır bakılmayan ya da 6'yı aşan canlı sekmeler.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    kotlinx.coroutines.delay(60_000)
                    motor.sekmeleriUyut(bosta = 10 * 60_000L, canliEnCok = 6)
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WindowInfoTracker.getOrCreate(this@MainActivity).windowLayoutInfo(this@MainActivity).collect { bilgi ->
                    katlama = bilgi.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
                }
            }
        }

        setContent {
            val koyu = com.erkanoz.gezer.ui.koyuTemaMi(app.ayarlar)
            androidx.compose.runtime.SideEffect { temaUygula(koyu) }
            GezerTema(koyu) {
                androidx.compose.runtime.CompositionLocalProvider(com.erkanoz.gezer.ui.LocalCam provides cam) { TarayiciEkrani(this) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        niyetIsle(intent)
    }

    private fun esitlemeyiKur() {
        val es = app.esitleme
        es.sekmeKaynagi = {
            sekmeler.sekmeler.filter { !it.gizli }.sortedByDescending { it.sonKullanim }
                .map { com.erkanoz.gezer.esitleme.SekmeRef(it.webView?.url ?: it.adres, it.gorunenBaslik) }
        }
        es.gelince = { p ->
            if (p.adres.isNotEmpty()) { if (ui.gelenSekmeler.none { it.id == p.id }) ui.gelenSekmeler.add(p) }
            else bildir("${p.gonderen}: ${p.baslik.ifBlank { p.metin }.take(80)} · Ayarlar › Eşitleme")
        }
    }

    override fun onStart() {
        super.onStart()
        if (::app.isInitialized) app.esitleme.onde(true)
    }

    /** Başka uygulamadan açılan bağlantı ya da arama. */
    private fun niyetIsle(i: Intent?) {
        // Eşleştirme kodu bağlantısı: yalnız kod alanı dolar, kullanıcı "Katıl"a basar.
        if (i?.action == Intent.ACTION_VIEW && i.data?.scheme.equals("gezer-esitle", ignoreCase = true)) {
            niyetleAcildi = true
            app.esitleme.bekleyenKod = i.data.toString()
            ui.panel = com.erkanoz.gezer.ui.Panel.ESITLEME
            return
        }
        if (i?.action == INDIRMELERI_AC) { niyetleAcildi = true; ui.panel = com.erkanoz.gezer.ui.Panel.INDIRMELER; return }
        // "AvukatOS'a ekle": başka uygulamadan paylaşılan PDF/resim dosyaları.
        if ((i?.action == Intent.ACTION_SEND || i?.action == Intent.ACTION_SEND_MULTIPLE) && i.type?.startsWith("text/") != true) {
            @Suppress("DEPRECATION")
            val uriler = if (i.action == Intent.ACTION_SEND_MULTIPLE) i.getParcelableArrayListExtra<android.net.Uri>(Intent.EXTRA_STREAM).orEmpty()
                else listOfNotNull(i.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM))
            if (uriler.isNotEmpty()) { ui.panel = com.erkanoz.gezer.ui.Panel.YOK; avukatos.dosyalariAl(uriler); return }
        }
        val adres = when (i?.action) {
            Intent.ACTION_VIEW -> i.data?.toString()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            Intent.ACTION_WEB_SEARCH -> i.getStringExtra(SearchManager.QUERY)?.let { aramaAdresi(it) }
            // Paylaşılan metinde bağlantı varsa o açılır, yoksa metin aranır.
            Intent.ACTION_SEND -> i.getStringExtra(Intent.EXTRA_TEXT)?.let { t ->
                Regex("https?://\\S+").find(t)?.value?.trimEnd('.', ',', ')', '"', '\'') ?: girdiyiAdreseCevir(t.take(500))
            }
            Intent.ACTION_PROCESS_TEXT -> i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.let { girdiyiAdreseCevir(it.take(500)) }
            else -> null
        }?.takeIf { it.isNotBlank() } ?: return
        niyetleAcildi = true
        ui.panel = com.erkanoz.gezer.ui.Panel.YOK
        // Ana ekrandaki "uygulama" kısayolu: o sitenin açık sekmesi varsa ona dön (oturum korunur), yoksa aç; çubuksuz.
        if (i?.getBooleanExtra(UYGULAMA, false) == true) {
            val alan = com.erkanoz.gezer.sekme.alanAdi(adres)
            val var_ = sekmeler.sekmeler.firstOrNull { !it.gizli && it.uygulama && it.alan == alan }
                ?: sekmeler.sekmeler.firstOrNull { !it.gizli && it.alan == alan }
            val s = var_?.also { if (sekmeler.bolunmus) sekmeler.yanYanaKapat(); sekmeler.goster(it) } ?: sekmeler.yeni(adres)
            s.uygulama = true
            return
        }
        val su = sekmeler.odakta
        if (su != null && su.baslangicSayfasi) sekmeler.ac(su, adres) else sekmeler.yeni(adres)
    }

    private val sesTanima = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val metin = r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        if (r.resultCode != RESULT_OK || metin.isNullOrBlank()) return@registerForActivityResult
        val adres = girdiyiAdreseCevir(metin)
        val su = sekmeler.odakta
        if (su != null && !su.gizli) sekmeler.ac(su, adres) else sekmeler.yeni(adres)
    }

    /** Sesle arama: telefonun konuşma tanıma ekranı (Türkçe). Söylenen adres gibiyse açılır, değilse aranır. */
    fun sesliAra() {
        val niyet = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Ne aramak istersin?")
        kilitAtla = true
        runCatching { sesTanima.launch(niyet) }.onFailure { bildir("Bu telefonda konuşma tanıma yok.") }
    }

    /** Telefonda bir VPN (ör. 1.1.1.1 WARP) etkin mi: ağ değiştikçe güncellenir. */
    var vpnAcik by mutableStateOf(false)
        private set

    /** Son bilinen varsayılan ağ ve VPN durumu: değişince yarım kalan sayfalar yeniden denenir. */
    private var sonAg: android.net.Network? = null
    private val yenidenDene = Runnable { yarimKalanlariYenile() }

    private val agIzleyici = object : android.net.ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(ag: android.net.Network, y: android.net.NetworkCapabilities) {
            val v = y.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)
            runOnUiThread {
                val degisti = (sonAg != null && sonAg != ag) || v != vpnAcik
                sonAg = ag
                vpnAcik = v
                if (degisti) agDegisti()
            }
        }
        override fun onLost(ag: android.net.Network) { runOnUiThread { vpnAcik = false } }
    }

    /**
     * Ağ değişti (VPN açıldı/kapandı, Wi-Fi ↔ mobil): o an yüklenen bağlantılar kopar.
     * Chrome bunları kendisi yeniden dener; WebView denemez. Ağın oturması için kısa
     * bir bekleme sonra hata almış ya da yarım kalmış sekmeler yeniden yüklenir.
     */
    private fun agDegisti() {
        window.decorView.removeCallbacks(yenidenDene)
        window.decorView.postDelayed(yenidenDene, 1500)
    }

    private fun yarimKalanlariYenile() {
        sekmeler.sekmeler.forEach { s ->
            val wv = s.webView ?: return@forEach
            if (s.hata != null || (s.ilerleme < 100 && s.adres.startsWith("http"))) { s.hata = null; wv.reload() }
        }
    }

    /** 1.1.1.1 uygulaması kuruluysa açar, değilse Play Store'daki sayfasına götürür. */
    fun warpAc() {
        kilitAtla = true
        val ac = packageManager.getLaunchIntentForPackage(WARP_PAKETI)
        if (ac != null) { startActivity(ac); return }
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$WARP_PAKETI"))) }
            .onFailure {
                // Play Store yok (ör. Google'sız telefon): mağaza sayfası Gezer'de açılır.
                ui.panel = com.erkanoz.gezer.ui.Panel.YOK
                sekmeler.yeni("https://play.google.com/store/apps/details?id=$WARP_PAKETI")
            }
    }

    /** Kurulu Folio paketi (normal ya da LifeOS Ofis sürümü); yoksa null. */
    fun folioPaketi(): String? = listOf("com.erkanoz.evrak_convert", "com.erkanoz.lifeos_ofis")
        .firstOrNull { packageManager.getLaunchIntentForPackage(it) != null }

    fun warpKurulu() = packageManager.getLaunchIntentForPackage(WARP_PAKETI) != null

    /**
     * Siteyi ana ekrana "uygulama" olarak ekle: sitenin simgesiyle kısayol; dokununca Gezer'de
     * çubuksuz, tam ekran açılır (AvukatOS gibi web uygulamaları için).
     */
    fun uygulamaYap(s: com.erkanoz.gezer.sekme.Sekme) {
        val adres = s.adres.takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: return
        val alan = s.alan
        val ad = s.baslik.substringBefore(" — ").substringBefore(" - ").substringBefore(" | ").trim().take(24)
            .ifBlank { alan.substringBefore('.').replaceFirstChar { it.uppercase() } }
        // Kısayol sitenin kök adresini açar (oturum çerezleri Gezer'de kalır).
        val kok = android.net.Uri.parse(adres).let { "${it.scheme}://${it.authority}/" }
        val ikon = app.ikonlar.ikonBitmap(adres)?.let { b ->
            // Uyarlanabilir simge: beyaz zemin, ortada sitenin simgesi.
            val boy = 432
            val tuval = android.graphics.Bitmap.createBitmap(boy, boy, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(tuval)
            c.drawColor(android.graphics.Color.WHITE)
            val ic = (boy * 0.42f).toInt()
            val sol = (boy - ic) / 2f
            c.drawBitmap(b, null, android.graphics.RectF(sol, sol, sol + ic, sol + ic), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
            androidx.core.graphics.drawable.IconCompat.createWithAdaptiveBitmap(tuval)
        } ?: androidx.core.graphics.drawable.IconCompat.createWithResource(this, R.mipmap.ic_launcher)
        val niyet = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(kok)).setClass(this, MainActivity::class.java)
            .putExtra(UYGULAMA, true).putExtra(android.provider.Browser.EXTRA_APPLICATION_ID, packageName)
        val kisayol = androidx.core.content.pm.ShortcutInfoCompat.Builder(this, "uygulama-$alan")
            .setShortLabel(ad).setLongLabel(ad).setIcon(ikon).setIntent(niyet).build()
        if (!androidx.core.content.pm.ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            bildir("Bu telefonun ana ekranı kısayol eklemeyi desteklemiyor."); return
        }
        androidx.core.content.pm.ShortcutManagerCompat.requestPinShortcut(this, kisayol, null)
        s.uygulama = true
    }

    /** Gezer varsayılan tarayıcı mı. */
    fun varsayilanMi(): Boolean = getSystemService(android.app.role.RoleManager::class.java)
        ?.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER) == true

    private val varsayilanIstegi = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        varsayilanDegisti++
        if (varsayilanMi()) bildir("Gezer artık varsayılan tarayıcı.")
    }
    /** Varsayılan tarayıcı isteğinden sonra arayüz yeniden baksın. */
    var varsayilanDegisti by mutableStateOf(0)

    /** Android'in "varsayılan tarayıcı" onay penceresi (Android 10+). Açılmazsa ayarlara gider. */
    fun varsayilanYap() {
        val rm = getSystemService(android.app.role.RoleManager::class.java)
        kilitAtla = true
        if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_BROWSER) && !rm.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER))
            varsayilanIstegi.launch(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_BROWSER))
        else runCatching { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
    }

    fun yerImiAktar() { kilitAtla = true; yerImiDosyasi.launch(arrayOf("text/html", "text/plain", "*/*")) }

    fun dosyaSec(niyet: Intent) { kilitAtla = true; dosyaSecimi.launch(niyet) }

    /**
     * İndirmeler'deki PDF'i Gezer'de aç: zaten açıksa o sekmeye geçer (sayfaya gider); değilse
     * iki bölmede karşı bölmede, tek bölmede yeni sekmede.
     */
    fun pdfAc(dosyaAdi: String, sayfa: Int = 0, kaynakAdres: String? = null) {
        val adres = com.erkanoz.gezer.ui.PdfAdres.adres(dosyaAdi, sayfa)
        val y = sekmeler
        val kaynak = if (kaynakAdres == null) y.odakta
            else listOfNotNull(y.etkin, y.yan).firstOrNull { !it.gizli && it.adres == kaynakAdres }
        if (kaynakAdres != null && kaynak == null) return
        val karsi = when (kaynak?.id) {
            y.etkinId -> y.yan
            y.yanId -> if (kaynak != null) y.etkin else null
            else -> null
        }
        val hedef = if (genisEkran) {
            if (kaynak != null && com.erkanoz.gezer.ui.PdfAdres.mi(kaynak.adres)) kaynak
            else karsi?.takeIf { !it.gizli && com.erkanoz.gezer.ui.PdfAdres.mi(it.adres) }
        } else null
        if (hedef != null) {
            if (sayfa > 0 || hedef.adres.substringBefore('#') != adres.substringBefore('#')) y.pdfIlerle(hedef, adres)
            y.bolmeyeOdaklan(hedef)
            y.kaydet()
            return
        }
        val acik = y.sekmeler.firstOrNull { com.erkanoz.gezer.ui.PdfAdres.mi(it.adres) && com.erkanoz.gezer.ui.PdfAdres.ad(it.adres) == dosyaAdi }
        if (acik != null) {
            if (sayfa > 0) { acik.adres = adres; acik.kurulumNo++ }
            if (acik.id == y.etkinId || acik.id == y.yanId) y.bolmeyeOdaklan(acik)
            else if (genisEkran && kaynak != null) y.karsiBolmeyeKoy(acik, kaynak)
            else y.goster(acik)
            return
        }
        if (genisEkran && kaynak != null) y.karsiBolmeyeKoy(y.yeni(adres, goster = false), kaynak)
        else y.yeni(adres)
    }

    fun bildir(metin: String) = Toast.makeText(this, metin, Toast.LENGTH_SHORT).show()

    fun tamEkranAc(gorunum: View, geri: WebChromeClient.CustomViewCallback) {
        if (tamEkranGorunum != null) { geri.onCustomViewHidden(); return }
        // Sitenin oynatıcısının üstüne hareket katmanı (çift dokun atla, kaydır ses/parlaklık, basılı tut 2×).
        val s = sekmeler.odakta
        val katman = com.erkanoz.gezer.video.VideoKatmani(this, gorunum, window,
            ciftDokunmaKendinde = s?.alan?.let { it.endsWith("youtube.com") || it == "youtu.be" } == true) { k ->
            sekmeler.odakta?.let { motor.videoKomut(it, k) }
        }
        tamEkranGorunum = katman
        tamEkranGeri = geri
        (window.decorView as FrameLayout).addView(katman, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        tamEkranVar = true
        pipGuncelle()
    }

    private var masaPaneli: View? = null

    /**
     * Tam ekran video ve MASA duruşu: video menteşenin üstünde kalır, alt yarıya
     * denetimler gelir. Masa duruşu bitince video yeniden bütün ekranı kaplar.
     * `ust`/`alt`: menteşenin pencere içindeki üst ve alt kenarı (piksel).
     */
    fun masaVideoDuzeni(masa: Boolean, ust: Int, alt: Int) {
        val g = tamEkranGorunum ?: return
        val kok = window.decorView as FrameLayout
        if (masa) {
            g.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ust)
            if (masaPaneli == null) {
                masaPaneli = androidx.compose.ui.platform.ComposeView(this).apply {
                    setContent { com.erkanoz.gezer.ui.MasaVideoPaneli(this@MainActivity) }
                }
                kok.addView(masaPaneli, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    .apply { topMargin = alt })
            } else (masaPaneli?.layoutParams as? FrameLayout.LayoutParams)?.let { it.topMargin = alt; masaPaneli?.layoutParams = it }
        } else {
            g.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            masaPaneli?.let { kok.removeView(it) }
            masaPaneli = null
        }
    }

    /** Compose tarafı (masa duruşunda video denetimleri) için gözlenebilir. */
    var tamEkranVar by mutableStateOf(false)
        private set

    /** Uygulama yüzen pencerede (resim içinde resim) mi. */
    var pipModu by mutableStateOf(false)
        private set
    private var pipSekmesi: com.erkanoz.gezer.sekme.Sekme? = null

    private val pipAlici = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context, i: Intent) {
            val s = pipSekmesi ?: sekmeler.odakta ?: return
            motor.videoKomut(s, i.getStringExtra("k") ?: return)
        }
    }

    private fun pipDugmesi(ikon: Int, ad: String, komut: String, no: Int) = android.app.RemoteAction(
        android.graphics.drawable.Icon.createWithResource(this, ikon), ad, ad,
        android.app.PendingIntent.getBroadcast(this, 700 + no, Intent(PIP_EYLEMI).setPackage(packageName).putExtra("k", komut),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT))

    /**
     * Yüzen pencere: tam ekran videoda ya da sayfada SESLİ bir video oynarken uygulamadan
     * çıkılırsa (ana ekran hareketi) video küçük pencerede sürer. Pencerede ⟲10 · oynat/durdur · 10⟳.
     */
    fun pipGuncelle() {
        val s = if (pipModu) pipSekmesi ?: sekmeler.odakta else sekmeler.odakta
        val uygun = app.ayarlar.videoYuzen && (tamEkranda || s?.videoSesli == true)
        val oynuyor = s?.videoSesli == true || (tamEkranda && s?.videoKanal == null)
        runCatching {
            setPictureInPictureParams(android.app.PictureInPictureParams.Builder()
                .setAspectRatio(s?.videoOran ?: android.util.Rational(16, 9))
                .setAutoEnterEnabled(uygun || pipModu)
                .setSeamlessResizeEnabled(true)
                .setActions(listOf(
                    pipDugmesi(android.R.drawable.ic_media_rew, "10 sn geri", "atla,-10", 0),
                    if (oynuyor) pipDugmesi(android.R.drawable.ic_media_pause, "Durdur", "oynat", 1)
                    else pipDugmesi(android.R.drawable.ic_media_play, "Oynat", "oynat", 1),
                    pipDugmesi(android.R.drawable.ic_media_ff, "10 sn ileri", "atla,10", 2),
                ))
                .build())
        }
    }

    override fun onPictureInPictureModeChanged(acik: Boolean, yeni: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(acik, yeni)
        if (acik) {
            pipSekmesi = sekmeler.odakta
            pipModu = true
            // Sayfadaki video (tam ekran değilse) pencereyi kaplasın; sayfanın geri kalanı görünmez.
            if (!tamEkranda) pipSekmesi?.let { motor.videoKomut(it, "pipAc") }
        } else {
            pipModu = false
            val s = pipSekmesi
            pipSekmesi = null
            if (s != null) {
                if (!tamEkranda) motor.videoKomut(s, "pipKapat")
                // Pencere kapatıldı (✕): etkinlik arka planda kaldı, video da dursun.
                if (lifecycle.currentState == androidx.lifecycle.Lifecycle.State.CREATED) motor.videoKomut(s, "dur")
            }
        }
        pipGuncelle()
    }

    fun tamEkranKapat() {
        val g = tamEkranGorunum ?: return
        masaPaneli?.let { (window.decorView as FrameLayout).removeView(it) }
        masaPaneli = null
        (window.decorView as FrameLayout).removeView(g)
        (g as? com.erkanoz.gezer.video.VideoKatmani)?.birak()
        // Videoda ayarlanan parlaklık yalnız video içindi.
        window.attributes = window.attributes.apply { screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
        tamEkranGorunum = null
        tamEkranGeri?.onCustomViewHidden()
        tamEkranGeri = null
        tamEkranVar = false
        pipGuncelle()
    }

    val tamEkranda: Boolean get() = tamEkranGorunum != null

    fun paylas(adres: String, baslik: String) {
        kilitAtla = true
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, adres).putExtra(Intent.EXTRA_SUBJECT, baslik), null))
    }

    fun disariAc(niyet: Intent) {
        kilitAtla = true
        runCatching { startActivity(niyet) }.onFailure { bildir("Bu dosyayı açacak uygulama yok.") }
    }

    /** Gezer'in kendi açtığı ekran (dosya seçici, yazdırma, paylaşma): dönüşte gizli sekmeler kilitlenmez. */
    private var kilitAtla = false

    private var sogukAcilis = false
    private var niyetleAcildi = false

    /**
     * Açılışta başlangıç sayfası: uygulama kapatılıp açıldıysa ya da 30 dk'dan uzun arka planda kaldıysa
     * odak boş başlangıç sayfasına geçer (zaten açık boş sekme varsa o kullanılır; yeni sekme yığılmaz).
     * Bağlantıyla açılışta, yüzen pencereden dönüşte ve kısa uygulama değişimlerinde dokunulmaz.
     */
    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("gezer", MODE_PRIVATE)
        val ayrilis = prefs.getLong("arkaPlanaGecis", 0L)
        val uzunAra = ayrilis > 0 && System.currentTimeMillis() - ayrilis > 30 * 60_000L
        val gerek = (sogukAcilis || uzunAra) && !niyetleAcildi && app.ayarlar.acilistaBaslangic && !pipModu
        sogukAcilis = false; niyetleAcildi = false
        if (ayrilis != 0L) prefs.edit().putLong("arkaPlanaGecis", 0L).apply()
        if (!gerek) return
        val su = sekmeler.odakta
        if (su == null || su.baslangicSayfasi || su.videoSesli) return
        ui.panel = com.erkanoz.gezer.ui.Panel.YOK
        val bos = sekmeler.sekmeler.firstOrNull { it.baslangicSayfasi && !it.gizli }
        if (bos != null) sekmeler.goster(bos) else sekmeler.yeni()
    }

    override fun onStop() {
        super.onStop()
        app.esitleme.onde(false)
        if (::sekmeler.isInitialized && !isInPictureInPictureMode) oturumDurumu.yaz(sekmeler.sekmeler)
        if (kilitAtla) { kilitAtla = false; return }
        // Yüzen pencerede video sürerken uygulama "ayrılmış" sayılmaz.
        if (!isInPictureInPictureMode) getSharedPreferences("gezer", MODE_PRIVATE).edit()
            .putLong("arkaPlanaGecis", System.currentTimeMillis()).apply()
        if (app.ayarlar.gizliKilit && sekmeler.gizliVar) gizliKilitli = true
    }

    override fun onPause() {
        super.onPause()
        geriCikis.sifirla()
        sekmeler.kaydet()
        app.indirmeler.kaydet()
        CookieManager.getInstance().flush()
    }

    private val geriCikis = GeriCikis()

    fun androidGeri() {
        tarayicidaGeri(cikisIcin = true)
        window.decorView.postOnAnimation { durumCubugunuGizle() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) durumCubugunuGizle()
    }

    private fun durumCubugunuGizle() {
        if (::app.isInitialized && hasWindowFocus() && !isFinishing && app.ayarlar.durumGizle) {
            window.insetsController?.hide(WindowInsets.Type.statusBars())
        }
    }

    fun tarayicidaGeri() = tarayicidaGeri(cikisIcin = false)

    private fun tarayicidaGeri(cikisIcin: Boolean) {
        val y = sekmeler
        val s = y.odakta
        when {
            tamEkranda -> tamEkranKapat()
            ui.baglam != null -> ui.baglamKapat()
            ui.qr != null -> ui.qr = null
            ui.siteDenetimi != null -> ui.siteDenetimi = null
            ui.yerlesim -> ui.yerlesim = false
            ui.panel != Panel.YOK -> { ui.panel = Panel.YOK; ui.suruklenen = null }
            s?.bulAcik == true -> { s.webView?.clearMatches(); s.bulAcik = false }
            s?.notAcik == true -> s.notAcik = false
            s?.okuma != null -> s.okuma = null
            cikisIcin && s?.baslangicSayfasi == true -> {
                if (geriCikis.basildi(s.id, SystemClock.elapsedRealtime())) moveTaskToBack(true)
                else bildir("Çıkmak için tekrar geri yap")
                return
            }
            s != null -> {
                cubukGizli = false
                val wv = s.webView ?: if (s.uykuDurumu != null) y.hazirla(s) else null
                if (com.erkanoz.gezer.ui.PdfAdres.mi(s.adres) && y.pdfGeri(s)) Unit
                else if (wv?.canGoBack() == true) wv.goBack()
                else y.odaktaBaslangicaDon()
            }
        }
        geriCikis.sifirla()
    }

    /**
     * Klavye kısayolları (klavye/fare bağlıyken, DeX gibi masaüstü kipinde):
     * Ctrl+T/N yeni, Ctrl+Shift+N gizli, Ctrl+W kapat, Ctrl+Shift+T geri aç, Ctrl+L adres,
     * Ctrl+R/F5 yenile, Ctrl+F bul, Ctrl+D yer imi, Ctrl+P yazdır, Ctrl+(Shift+)Tab ve Ctrl+1..9 sekme,
     * Alt+←/→ geri/ileri.
     */
    // ComponentActivity.dispatchKeyEvent lint'te yanlışlıkla "kısıtlı" görünür (bilinen AndroidX hatası).
    @android.annotation.SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(olay: android.view.KeyEvent): Boolean {
        if (olay.action == android.view.KeyEvent.ACTION_DOWN && kisayol(olay)) return true
        return super.dispatchKeyEvent(olay)
    }

    private fun kisayol(o: android.view.KeyEvent): Boolean {
        val y = sekmeler
        val s = y.odakta
        if (o.isAltPressed && !o.isCtrlPressed) when (o.keyCode) {
            K.KEYCODE_DPAD_LEFT -> { s?.webView?.takeIf { it.canGoBack() }?.goBack(); return true }
            K.KEYCODE_DPAD_RIGHT -> { s?.webView?.takeIf { it.canGoForward() }?.goForward(); return true }
        }
        if (o.keyCode == K.KEYCODE_F5) { s?.webView?.reload(); return true }
        if (!o.isCtrlPressed) return false
        val shift = o.isShiftPressed
        when (o.keyCode) {
            K.KEYCODE_T -> if (shift) y.geriAc() else y.yeni()
            K.KEYCODE_N -> y.yeni(gizli = shift)
            K.KEYCODE_W -> s?.let { y.kapat(it) }
            K.KEYCODE_L -> ui.adreseOdaklan++
            K.KEYCODE_R -> s?.webView?.reload()
            K.KEYCODE_F -> if (s?.webView != null) s.bulAcik = true
            K.KEYCODE_D -> s?.adres?.takeIf { it.startsWith("http") }?.let { a ->
                if (app.yerImleri.kayitli(a)) { app.yerImleri.cikar(a); bildir("Yer iminden çıkarıldı") }
                else { app.yerImleri.ekle(s.gorunenBaslik, a); bildir("Yer imlerine eklendi") }
            }
            K.KEYCODE_P -> s?.let { yazdir(it) }
            K.KEYCODE_H -> ui.panel = com.erkanoz.gezer.ui.Panel.GECMIS
            K.KEYCODE_J -> ui.panel = com.erkanoz.gezer.ui.Panel.INDIRMELER
            K.KEYCODE_TAB -> y.komsuyaGec(if (shift) -1 else 1)
            in K.KEYCODE_1..K.KEYCODE_8 -> y.sekmeler.getOrNull(o.keyCode - K.KEYCODE_1)?.let { y.goster(it) }
            K.KEYCODE_9 -> y.sekmeler.lastOrNull()?.let { y.goster(it) }
            else -> return false
        }
        return true
    }

    /** Sistem bellek istiyor: ekranda olmayan sekmelerin hepsi uyutulur (Gezer öldürülmesin). */
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
            level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
            motor.sekmeleriUyut(bosta = 0, canliEnCok = 0)
    }

    override fun onDestroy() {
        runCatching { getSystemService(android.net.ConnectivityManager::class.java)?.unregisterNetworkCallback(agIzleyici) }
        runCatching { unregisterReceiver(pipAlici) }
        sekmeler.sekmeler.forEach { s -> s.webView?.let { (it.parent as? ViewGroup)?.removeView(it); it.destroy() } }
        super.onDestroy()
    }
}

/** Ana ekran "uygulama" kısayolunun işareti. */
const val UYGULAMA = "com.erkanoz.gezer.UYGULAMA"

/** Cloudflare 1.1.1.1 (WARP) uygulamasının paket adı. */
const val WARP_PAKETI = "com.cloudflare.onedotonedotonedotone"

/** Adres çubuğuna yazılan: adres mi, arama mı? */
fun girdiyiAdreseCevir(girdi: String): String {
    val t = girdi.trim()
    if (t.isEmpty()) return ""
    if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(t) || t.startsWith("about:")) return t
    val adresGibi = !t.contains(' ') && (t.contains('.') || t.startsWith("localhost")) && !t.endsWith('.')
    return if (adresGibi) "https://$t" else aramaAdresi(t)
}

fun aramaAdresi(sorgu: String) = "https://www.google.com/search?q=" + Uri.encode(sorgu)
