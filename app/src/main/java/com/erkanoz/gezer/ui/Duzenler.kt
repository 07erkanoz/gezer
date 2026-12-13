package com.erkanoz.gezer.ui

import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.SpaceDashboard
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.foundation.layout.aspectRatio
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.layout.FoldingFeature
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.ayar.Ayarlar
import com.erkanoz.gezer.ayar.DUVAR_RENKLERI
import com.erkanoz.gezer.sekme.Sekme
import kotlin.math.roundToInt

/** Duvar kâğıdı kökte (durum çubuğunun arkası dahil) çiziliyorsa yeni sekme sayfası kendi zeminini çizmez. */
val LocalDuvarKokte = compositionLocalOf { false }
internal val LocalSadeAnaSayfa = compositionLocalOf { false }
private val LocalDuvarAlani = compositionLocalOf { IntRect.Zero }

/** Duvar kâğıdının üstündeki yazıların renk takımı. */
fun camPaleti(a: Ayarlar) = if (a.duvarKoyu) CamKoyuPalet else CamAcikPalet

@Composable
fun DuvarKagidi(a: Ayarlar, modifier: Modifier) {
    val r = a.resim
    val h = a.hazirDuvar
    when {
        a.duvar == Ayarlar.RESIM && r != null -> Image(r, null, contentScale = ContentScale.Crop, modifier = modifier)
        h != null -> HazirDuvarCizimi(h, modifier)
        else -> Box(modifier.background(DUVAR_RENKLERI.getOrNull(a.duvar)?.renk ?: LocalPalet.current.murekkep))
    }
}

/** Hazır duvar kâğıdı: zemin + iç içe geçen yumuşak radyal lekeler. */
@Composable
fun HazirDuvarCizimi(d: com.erkanoz.gezer.ayar.HazirDuvar, modifier: Modifier) {
    // Lekeler alandan büyük: kırpılmazsa yan yana görünümde öteki bölmenin üstüne taşar.
    androidx.compose.foundation.Canvas(modifier.clipToBounds().background(d.zemin)) {
        val uzun = maxOf(size.width, size.height)
        d.lekeler.forEach { l ->
            val merkez = Offset(l.x * size.width, l.y * size.height)
            val yaricap = l.r * uzun
            drawCircle(
                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                    0f to l.renk.copy(alpha = 0.95f), 0.45f to l.renk.copy(alpha = 0.45f), 1f to l.renk.copy(alpha = 0f),
                    center = merkez, radius = yaricap),
                radius = yaricap, center = merkez,
            )
        }
    }
}

/**
 * Gezer'in kökü (Safari + Opera):
 *  - Sayfa(lar) bütün ekranı kaplar; kontroller altta YÜZEN tek bir şerittir.
 *    Açık ekranda şerit odaktaki bölmenin altında ortalanır.
 *  - Aşağı kaydırınca tarayıcı şeridi gizlenir, yukarı kaydırınca döner.
 *    Android çubuklarını tam ekran tercihi yönetir.
 *  - MASA (yarı katlı, menteşe yatay): sayfa üstte, kontroller altta.
 *  - Yeni sekmede duvar kâğıdı durum çubuğunun arkası dahil her yeri kaplar.
 */
@Composable
fun TarayiciEkrani(e: MainActivity) {
    val ui = e.ui
    val a = e.app.ayarlar
    val k = e.katlama
    val masa = k != null && k.state == FoldingFeature.State.HALF_OPENED &&
        k.orientation == FoldingFeature.Orientation.HORIZONTAL
    val genis = LocalConfiguration.current.screenWidthDp >= 600
    val y = e.sekmeler
    val odakta = y.odakta
    val tekGorunum = !masa && (!genis || !y.bolunmus || y.buyuk != 0)
    val duvarTam = tekGorunum && a.duvarVar && odakta?.baslangicSayfasi == true && !odakta.gizli
    // Tek bölmede gizli sekme: kök (durum çubuğunun arkası) koyu, simgeler beyaz.
    val gizliKok = tekGorunum && odakta?.gizli == true
    // Ekran koruması için gerçekten çizilen sekmeler:
    // masa duruşunda ve dar ekranda odaktaki (sağ bölmedeki de olabilir), açık ekranda iki bölme.
    val gorunenler = when {
        masa -> listOfNotNull(y.odakta)
        genis -> listOfNotNull(y.etkin, y.yan)
        else -> listOfNotNull(y.odakta ?: y.etkin)
    }
    // Gizli sayfa ekrandaysa ya da sekme seçicide gizli sekme önizlemesi varsa ekran görüntüsü alınmaz.
    val gizliEkranda = gorunenler.any { it.gizli } || (ui.panel == Panel.SEKMELER && y.sekmeler.any { it.gizli })
    val anaPalet = LocalPalet.current
    // Yeni sekmede şerit hiç gizlenmez (kaydırılacak sayfa yok).
    // Tam ekranda da tarayıcı şeridi kaydırmaya uyar ve menüden tam ekran kapatılabilir.
    // Sayfadaki bir yazı alanı için klavye açıldıysa şerit çekilir: yazılan alanın üstünü örtmesin.
    // İki işaret: sayfa "yazı alanına odaklandım" dedi ya da yerleşik klavye açık (adres çubuğu için değil).
    val imeAcik = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    // Yerleşik klavye inince (alan hâlâ odakta olsa da) yazma bitti sayılır.
    var oncekiIme by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(imeAcik) {
        if (oncekiIme && !imeAcik) e.sayfadaYaziliyor = false
        oncekiIme = imeAcik
    }
    val klavyeSayfada = (e.sayfadaYaziliyor || imeAcik) && !ui.adresOdakli && odakta?.baslangicSayfasi != true
    // Şerit tamamen gizlenir yalnız: sayfada yazı yazılırken ve uygulama kipinde. Kaydırınca KÜÇÜLÜR (Serit içinde).
    val gizli = klavyeSayfada || odakta?.uygulama == true
    val tamEkranVideo = e.tamEkranVar
    val sistemKipi = when {
        tamEkranVideo -> SistemCubuguKipi.VIDEO
        a.durumGizle -> SistemCubuguKipi.TARAYICI
        else -> SistemCubuguKipi.NORMAL
    }
    PencereCubuklari(sistemKipi)
    SideEffect {
        e.genisEkran = genis && !masa
        e.sistemSimgeleri(if (duvarTam) a.duvarKoyu else if (gizliKok) true else anaPalet.koyu)
        e.gizliGorunur(gizliEkranda)
        if (tamEkranVideo) e.masaVideoDuzeni(masa, k?.bounds?.top ?: 0, k?.bounds?.bottom ?: 0)
    }

    BackHandler(onBack = e::androidGeri)

    // Yüzen pencere: yalnız video (sayfadaki video betikle pencereyi kaplar); çubuk, panel yok.
    if (e.pipModu) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (!e.tamEkranVar) (e.sekmeler.odakta)?.let { if (it.webView != null) WebIcerik(e, it, Modifier.fillMaxSize()) }
        }
        return
    }
    var kokAlani by remember { mutableStateOf(IntRect.Zero) }
    CompositionLocalProvider(LocalSistemCubuguKipi provides sistemKipi) {
        Box(Modifier.fillMaxSize().background(if (gizliKok) Color(0xFF17151C) else anaPalet.murekkep)
            .onGloballyPositioned { kokAlani = IntRect(it.positionInRoot().pikselKonumu(), it.size) }) {
            if (duvarTam) DuvarKagidi(a, Modifier.fillMaxSize())
            CompositionLocalProvider(LocalDuvarKokte provides duvarTam, LocalDuvarAlani provides kokAlani) {
                Box(Modifier.fillMaxSize().windowInsetsPadding(tarayiciKenarPayi())) {
                    if (masa) MasaDuzeni(e, k!!) else Sayfalar(e, genis, gosterSerit = !gizli)
                }
            }
            // Yüzen indirme simgesi: sayfanın üstünde, adres çubuğunun dışında kalır.
            YuzenIndirme(e, ust = if (a.cubukUstte) UST_CUBUK + 8.dp else 8.dp, alt = if (a.cubukUstte) 8.dp else ALT_CUBUK + 8.dp)
            val panelAcik = ui.panel != Panel.YOK && ui.panel != Panel.SEKMELER
            // Katmanlar AYRI PENCEREDE açılır: WebView'ler kökteki Compose katmanlarının
            // üstüne çizilebiliyor; ayrı pencere her zaman en üstte kalır.
            if (ui.panel == Panel.SEKMELER || ui.suruklenen != null) UstKatman({ ui.panel = Panel.YOK; ui.suruklenen = null }, bulanik = ui.suruklenen == null) {
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    // Seçici ilk kareyi mevcut önizlemelerle çizer.
                    kotlinx.coroutines.delay(100)
                    y.gorunenOnizlemeyiAl(e.window, y.etkin)
                    y.gorunenOnizlemeyiAl(e.window, y.yan)
                }
                var g by remember { mutableIntStateOf(kokAlani.width.coerceAtLeast(1)) }
                Box(Modifier.fillMaxSize().onSizeChanged { g = it.width }) {
                    // Şeridin bulunduğu bölmenin ortası (ekran genişliğinin oranı olarak).
                    val o = y.bolmeOrani
                    val merkez = if (genis && !masa && y.bolunmus) (if (y.odakYan) o + (1f - o) / 2f else o / 2f) else 0.5f
                    SekmeSecici(e, yanYana = genis && !masa, altta = !a.cubukUstte, kokGenislik = g, merkezOrani = merkez)
                    ui.suruklenen?.let { BirakmaAlanlari(it, ui.surukKonum, g) }
                }
            }
            if (panelAcik) UstKatman({ ui.panel = Panel.YOK }, bulanik = true) { PanelKatmani(e, ui, genis && !masa) }
            ui.qr?.let { QrPenceresi(e, it) { ui.qr = null } }
            ui.cihazaGonder?.let { (adres, baslik) -> CihazaGonderPenceresi(e, adres, baslik) { ui.cihazaGonder = null } }
            ui.gelenSekmeler.firstOrNull()?.let { GelenSekmeKarti(e, it, ui.gelenSekmeler.size, Modifier.align(Alignment.BottomCenter)) { ui.gelenSekmeler.remove(it) } }
            ui.baglam?.let { BaglamMenusu(e, it) }
            ui.siteDenetimi?.let { (id, site) ->
                y.sekmeler.firstOrNull { it.id == id }?.let { SiteDenetimi(e, it, site) }
            }
            if (odakta?.uygulama == true && !masa) UygulamaDugmesi(e, odakta, Modifier.align(Alignment.TopEnd))
            if (ui.yerlesim) UstKatman({ ui.yerlesim = false }, bulanik = true) { YerlesimPaneli(e) { ui.yerlesim = false } }
        }
    }
}

/** Tam ekran, saydam, karartmasız ayrı pencere. Geri tuşu `kapat`ı çağırır. */
@Composable
fun UstKatman(kapat: () -> Unit, bulanik: Boolean = false, icerik: @Composable () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = kapat,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val pencere = (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        val koyu = LocalPalet.current.koyu
        val anaPencere = androidx.activity.compose.LocalActivity.current?.window
        SideEffect {
            val bayrak = android.view.WindowManager.LayoutParams.FLAG_SECURE
            val guvenli = anaPencere != null && anaPencere.attributes.flags and bayrak != 0
            if (guvenli) pencere?.addFlags(bayrak) else pencere?.clearFlags(bayrak)
        }
        androidx.compose.runtime.DisposableEffect(pencere, koyu) {
            pencere?.let { w ->
                w.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(w, false)
                w.addFlags(android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                // Diyalog penceresi durum/gezinme çubuğunun yerine temasından gelen SİYAH bir zemin
                // görünümü koyar ve onu içeriğin ÜSTÜNE çizer; Android 15+ renk ayarını yok sayar.
                // Bayrak açık kalmalı (kapalıysa sistem opak siyah çizer); zemin görünümleri saydam.
                w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
                w.decorView.post {
                    listOf(android.R.id.statusBarBackground, android.R.id.navigationBarBackground).forEach { id ->
                        w.decorView.findViewById<android.view.View>(id)?.apply {
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            alpha = 0f
                        }
                    }
                }
                w.isStatusBarContrastEnforced = false
                w.isNavigationBarContrastEnforced = false
                androidx.core.view.WindowCompat.getInsetsController(w, w.decorView).apply {
                    isAppearanceLightStatusBars = !koyu
                    isAppearanceLightNavigationBars = !koyu
                }
                w.setDimAmount(0f)
                w.setWindowAnimations(0)
                w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            }
            onDispose {}
        }
        PencereCubuklari()
        // Arkada sayfa buzlu cam gibi görünür (uygulama içi; sistemin pencere bulanıklığına bağlı değil).
        Box(Modifier.fillMaxSize()) {
            if (bulanik) Box(Modifier.matchParentSize().camArkaPlan())
            icerik()
        }
    }
}

fun sekmeleriAc(e: MainActivity): () -> Unit = {
    e.ui.panel = if (e.ui.panel == Panel.SEKMELER) Panel.YOK else Panel.SEKMELER
}

// ── SAYFALAR + YÜZEN ŞERİT ───────────────────────────────────────────────────

/** Tek sayfa ya da yan yana iki sayfa; şerit odaktaki bölmenin altında yüzer. */
@Composable
private fun Sayfalar(e: MainActivity, genis: Boolean, gosterSerit: Boolean) {
    val y = e.sekmeler
    val sol = y.etkin ?: return
    val sag = if (genis) y.yan else null
    if (sag == null) {
        val s = if (genis) sol else (y.odakta ?: sol)
        Bolme(e, s, Modifier.fillMaxSize(), seritBurada = true, gosterSerit)
        return
    }
    // Geçici büyütme: bir bölme tam ekran, öbürü kenarda tutamak olarak bekler (dokun: geri dön).
    if (y.buyuk != 0) {
        val buyukSol = y.buyuk == 1
        Box(Modifier.fillMaxSize()) {
            Bolme(e, if (buyukSol) sol else sag, Modifier.fillMaxSize(), seritBurada = true, gosterSerit)
            KenarTutamagi(e, sagda = buyukSol, oteki = if (buyukSol) sag else sol,
                modifier = Modifier.align(if (buyukSol) Alignment.CenterEnd else Alignment.CenterStart))
        }
        return
    }
    // Ekranı fiziksel olarak AYIRAN dikey menteşe (Surface Duo gibi): bölmeler menteşenin iki yanına
    // oturur, ayırıcı menteşenin kendisidir (sürüklenmez). Kesintisiz katlanır ekranlarda bu yok.
    val mentese = e.katlama?.takeIf { it.orientation == FoldingFeature.Orientation.VERTICAL && it.isSeparating }
    var kokX by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { kokX = it.positionInWindow().x.toInt() }) {
        val genislik = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        if (mentese != null) {
            val yog = LocalDensity.current
            val solPx = (mentese.bounds.left - kokX).coerceIn(1, constraints.maxWidth - 1)
            val boslukPx = mentese.bounds.width().coerceAtLeast(with(yog) { 6.dp.roundToPx() })
            Row(Modifier.fillMaxSize()) {
                Bolme(e, sol, Modifier.width(with(yog) { solPx.toDp() }).fillMaxHeight(), seritBurada = !y.odakYan, gosterSerit, tekBolme = false)
                Box(Modifier.width(with(yog) { boslukPx.toDp() }).fillMaxHeight().background(Color.Black))
                Bolme(e, sag, Modifier.weight(1f).fillMaxHeight(), seritBurada = y.odakYan, gosterSerit, tekBolme = false)
            }
            return@BoxWithConstraints
        }
        // Sürüklerken sayfalar yeniden boyutlanmaz (takılmanın sebebi buydu): yalnız önizleme
        // çizilir, bırakınca bir kez uygulanır. ⅓ · ½ · ⅔ noktalarına oturur; kenara itilen bölme kapanır.
        var surukOran by remember { mutableStateOf<Float?>(null) }
        Row(Modifier.fillMaxSize()) {
            Bolme(e, sol, Modifier.weight(y.bolmeOrani).fillMaxHeight(), seritBurada = !y.odakYan, gosterSerit, tekBolme = false)
            Box(Modifier.width(6.dp).fillMaxHeight().background(Color(0xFF0B0B0D)))
            Bolme(e, sag, Modifier.weight(1f - y.bolmeOrani).fillMaxHeight(), seritBurada = y.odakYan, gosterSerit, tekBolme = false)
        }
        surukOran?.let { BolmeOnizlemesi(it, genislik) }
        Ayirici(
            e = e,
            x = with(LocalDensity.current) { ((surukOran ?: y.bolmeOrani) * genislik).toDp() },
            basla = { surukOran = y.bolmeOrani },
            surukle = { dx -> surukOran = ((surukOran ?: y.bolmeOrani) + dx / genislik).coerceIn(0.04f, 0.96f) },
            birak = { hiz ->
                val o = surukOran
                surukOran = null
                when {
                    o == null -> Unit
                    // Hızlı fırlatma: fırlatılan yöndeki bölme... değil, karşı bölme öne çıkar (sağa fırlat → sol tam ekran).
                    kotlin.math.abs(hiz) > 2200f -> { y.buyuk = if (hiz > 0) 1 else 2 }
                    o < 0.14f -> y.tekBolme(sagKalsin = true)
                    o > 0.86f -> y.tekBolme(sagKalsin = false)
                    else -> y.bolmeOrani = YERLESIMLER.firstOrNull { kotlin.math.abs(it - o) < 0.045f } ?: o.coerceIn(0.2f, 0.8f)
                }
            },
            vazgec = { surukOran = null },
        )
    }
}

/** Bölme: çerçevesiz. Herhangi bir dokunuş odağı bu bölmeye taşır (tüketilmez). */
@Composable
private fun Bolme(e: MainActivity, s: Sekme, modifier: Modifier, seritBurada: Boolean, gosterSerit: Boolean, tekBolme: Boolean = true) {
    Box(
        modifier.clipToBounds().pointerInput(s.id) {
            awaitPointerEventScope {
                while (true) {
                    val olay = awaitPointerEvent(PointerEventPass.Initial)
                    if (olay.type == PointerEventType.Press) e.sekmeler.bolmeyeOdaklan(s)
                }
            }
        },
    ) {
        val a = e.app.ayarlar
        val sade = a.yeniAnaSayfa && a.kompaktAnaSayfa && tekBolme && !s.gizli && s.baslangicSayfasi
        val ustte = a.cubukUstte && !sade
        // Her bölmenin kendi çubuğu var; odaktaki tam, öbürü sade (dokununca odak oraya geçer).
        val sabit = s.baslangicSayfasi || (seritBurada && e.ui.adresOdakli)
        CompositionLocalProvider(LocalSadeAnaSayfa provides sade) {
            SayfaAlani(e, s, Modifier.fillMaxSize().cubukPayi(s, ustte, gosterSerit, sabit))
            if (sade) {
                if (gosterSerit && WindowInsets.ime.getBottom(LocalDensity.current) == 0) {
                    SadeAnaSayfaDugmeleri(e, Modifier.align(Alignment.BottomEnd))
                }
            } else {
                Serit(e, s, gosterSerit, odakli = seritBurada, sabit = sabit, tekBolme = tekBolme,
                    modifier = Modifier.align(if (ustte) Alignment.TopCenter else Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun SadeAnaSayfaDugmeleri(e: MainActivity, modifier: Modifier) {
    val palet = if (e.koyuTema) KoyuPalet else AcikPalet
    CompositionLocalProvider(LocalPalet provides palet) {
        val sekil = RoundedCornerShape(18.dp)
        Row(modifier.padding(end = 14.dp, bottom = 4.dp).clip(sekil)
            .background(palet.panel.copy(alpha = 0.88f)).border(1.dp, palet.cizgi, sekil),
            verticalAlignment = Alignment.CenterVertically) {
            IkonDugme(Icons.Filled.Add, "Yeni sekme", { e.sekmeler.yeni() }, boyut = 48.dp)
            SekmeSayaciKucuk(e)
            MenuDugmesi(e, e.ui, boyut = 48.dp)
        }
    }
}

/** Çubuk yükseklikleri: A (üstte, Chrome gibi) ve C (altta ince şerit, Opera gibi). */
private val UST_CUBUK = 56.dp
private val ALT_CUBUK = 52.dp

/**
 * Sayfa çubuğun ALTINA yerleşir, üstüne binmez (sitenin kendi menüsü örtülmez):
 * - Çubuk yerindeyken sayfa çubuğun bıraktığı alana sığar (altta sabit öğeler de görünür).
 * - Çubuk çekilirken sayfa tam boya geçer; üst kipte çubukla birlikte yukarı kayar.
 * Değer yalnız yerleşim aşamasında okunur: kaydırırken yeniden oluşturma yok.
 */
private fun Modifier.cubukPayi(s: Sekme, ustte: Boolean, aktif: Boolean, sabit: Boolean): Modifier = layout { olc, kisit ->
    val pay = if (aktif) (if (ustte) UST_CUBUK else ALT_CUBUK).roundToPx() else 0
    val kk = if (pay == 0 || sabit) 0f else s.cubukK
    val h = kisit.maxHeight
    val ic = if (pay > 0 && kk == 0f) (h - pay).coerceAtLeast(0) else h
    val p = olc.measure(kisit.copy(minHeight = ic, maxHeight = ic))
    val y = if (ustte) Math.round(pay * (1f - kk)) else 0
    s.sayfaKaymasi = y; s.kaymaUst = if (ustte) pay else 0; s.kaymaSabit = sabit
    layout(kisit.maxWidth, h) { p.place(0, y) }
}



/**
 * Adres çubuğu — kenara yapışık, tam genişlik, opak nötr yüzey (sayfa rengini almaz):
 * A: üstte (Chrome gibi), C: altta ince şerit (Opera gibi). Kaydırınca `s.cubukK` ile parmağı
 * izleyerek kenardan dışarı çekilir; değer yalnız çizim aşamasında okunur.
 * Odakta olmayan bölmenin çubuğu sade: yalnız site simgesi ve adı.
 */
@Composable
private fun Serit(e: MainActivity, s: Sekme, goster: Boolean, odakli: Boolean, sabit: Boolean, tekBolme: Boolean, modifier: Modifier) {
    val a = e.app.ayarlar
    val yuzen = a.yeniAnaSayfa && s.baslangicSayfasi && !s.gizli && odakli && tekBolme
    val koyu = when {
        s.gizli -> true
        yuzen -> LocalPalet.current.koyu
        s.baslangicSayfasi && a.duvarVar -> a.duvarKoyu
        else -> LocalPalet.current.koyu
    }
    val ustte = a.cubukUstte
    val boy = if (ustte) UST_CUBUK else ALT_CUBUK
    AnimatedVisibility(
        visible = goster,
        modifier = modifier.then(if (yuzen) Modifier.padding(horizontal = 10.dp) else Modifier),
        enter = slideInVertically { if (ustte) -it else it },
        exit = slideOutVertically { if (ustte) -it else it },
    ) {
        CompositionLocalProvider(LocalPalet provides if (koyu) CamKoyuPalet else CamAcikPalet) {
            val yuzey = if (koyu) Color(0xFF202124) else Color(0xFFF6F6F8)
            val cizgi = if (koyu) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
            val alan = if (koyu) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
            val seritSekli = RoundedCornerShape(24.dp)
            Box(
                Modifier.then(if (yuzen) Modifier.widthIn(max = 520.dp) else Modifier)
                    .fillMaxWidth().height(boy)
                    .graphicsLayer {
                        val kk = if (sabit) 0f else s.cubukK
                        translationY = (if (ustte) -size.height else size.height) * kk
                        alpha = if (odakli) 1f else 0.92f
                    }
                    .then(if (yuzen) Modifier.padding(vertical = 3.dp).clip(seritSekli).border(1.dp, cizgi, seritSekli) else Modifier)
                    .background(if (yuzen) Color.Transparent else yuzey),
            ) {
                if (yuzen) {
                    if (LocalDuvarKokte.current) BulanikSeritDuvari(a, Modifier.matchParentSize())
                    Box(Modifier.matchParentSize().background(yuzey.copy(alpha = if (koyu) 0.62f else 0.77f)))
                }
                // İnce ayırıcı: sayfaya bakan kenarda.
                if (!yuzen) Box(Modifier.align(if (ustte) Alignment.BottomStart else Alignment.TopStart).fillMaxWidth().height(1.dp).background(cizgi))
                if (odakli) Row(
                    Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GeriDugmesi(e, boyut = 44.dp)
                    if (s.sabit) Box(Modifier.size(36.dp).clip(RoundedCornerShape(50)).clickable {
                        s.sabit = false; e.sekmeler.kaydet(); e.bildir("Sabitleme kaldırıldı.")
                    }.semantics { contentDescription = "Sabit bölme: dokun, sabitlemeyi kaldır" }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.PushPin, null, tint = Renk.Yazi, modifier = Modifier.size(18.dp))
                    }
                    AdresCubugu(e, s, Modifier.weight(1f), yukseklik = if (ustte) 40.dp else 36.dp,
                        etiket = if (s.gizli) "Gizli" else null, zemin = alan)
                    SekmeSayaciKucuk(e, boyut = 44.dp)
                    MenuDugmesi(e, e.ui, boyut = 44.dp)
                } else Row(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(50)).background(alan)
                        .padding(horizontal = 14.dp)
                        .semantics { contentDescription = "${s.alan}: dokun, bu bölmeye geç" },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (s.sabit) Icon(Icons.Filled.PushPin, "Sabit", tint = Renk.Soluk, modifier = Modifier.size(15.dp))
                    val ikon = if (s.gizli) null else e.app.ikonlar.ikon(s.adres)
                    when {
                        s.gizli -> Icon(Icons.Filled.VisibilityOff, null, tint = Renk.Soluk, modifier = Modifier.size(14.dp))
                        ikon != null -> androidx.compose.foundation.Image(ikon, null, Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)))
                        s.adres.startsWith("https://") -> Icon(Icons.Filled.Lock, null, tint = Renk.Soluk, modifier = Modifier.size(13.dp))
                    }
                    Text(when {
                        s.baslangicSayfasi -> "Yeni sekme"
                        PdfAdres.mi(s.adres) -> "PDF · " + PdfAdres.ad(s.adres).removeSuffix(".pdf")
                        else -> s.alan.ifBlank { gorunenAdres(s.adres) }
                    }, color = Renk.Soluk,
                        fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                // Yükleme çizgisi: sayfaya bakan kenarda.
                val ilerleme = s.ilerleme
                if (!s.baslangicSayfasi && ilerleme < 100) Box(
                    Modifier.align(if (ustte) Alignment.BottomStart else Alignment.TopStart).fillMaxWidth(ilerleme / 100f).height(2.dp).background(Renk.Ilerleme))
            }
        }
    }
}

private fun Offset.pikselKonumu() = IntOffset(x.roundToInt(), y.roundToInt())

/** Şeridin altında, ana sayfayla aynı koordinatlardaki duvar kâğıdı. */
@Composable
private fun BulanikSeritDuvari(a: Ayarlar, modifier: Modifier) {
    val duvar = LocalDuvarAlani.current
    if (duvar.size == IntSize.Zero) return
    // Hazır duvarlar zaten yumuşak gradyan. Fotoğrafın ayrıntıları bu katmanda bulanıklaşır.
    var serit by remember { mutableStateOf(IntOffset.Zero) }
    Layout(
        content = { DuvarKagidi(a, if (a.resim != null && a.duvar == Ayarlar.RESIM) Modifier.blur(18.dp) else Modifier) },
        modifier = modifier.onGloballyPositioned { serit = it.positionInRoot().pikselKonumu() },
    ) { icerik, kisit ->
        val arka = icerik.single().measure(Constraints.fixed(duvar.width, duvar.height))
        layout(kisit.maxWidth, kisit.maxHeight) {
            arka.place(duvar.left - serit.x, duvar.top - serit.y)
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SekmeSayaciKucuk(e: MainActivity, boyut: Dp = 48.dp) {
    val sayi = e.sekmeler.sekmeler.size
    Box(
        Modifier.size(boyut).clip(RoundedCornerShape(12.dp))
            .combinedClickable(role = Role.Button, onClick = sekmeleriAc(e),
                onLongClick = if (e.genisEkran) ({ e.ui.yerlesim = true }) else null, onLongClickLabel = "Yerleşim")
            .semantics { contentDescription = "Sekmeler: $sayi açık" },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(21.dp).border(1.6.dp, Renk.Yazi, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
            Text(if (sayi > 99) ":D" else "$sayi", color = Renk.Yazi, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Bölme oranının oturduğu noktalar: ⅓ · ½ · ⅔. */
private val YERLESIMLER = listOf(1f / 3f, 0.5f, 2f / 3f)

/**
 * Bölmeler arası tutamak. Görünen çizgi ince, dokunma alanı geniş (28 dp).
 * Sürükle: oranı ayarla (ızgaraya oturur, kenara itince o bölme kapanır).
 * Dokun: hazır yerleşimler menüsü. Çift dokun: eşitle.
 */
@Composable
private fun Ayirici(e: MainActivity, x: Dp, basla: () -> Unit, surukle: (Float) -> Unit, birak: (Float) -> Unit, vazgec: () -> Unit) {
    val y = e.sekmeler
    var menu by remember { mutableStateOf(false) }
    Box(
        Modifier.offset(x = x - 14.dp).width(28.dp).fillMaxHeight()
            .pointerInput(Unit) {
                // Hız parmağın TOPLAM yolundan ölçülür (tutamak da kaydığı için yerel konum işe yaramaz).
                // Kısa bir harekette hız ölçer yeterli nokta toplayamaz: ortalama hız da (yol / süre) bakılır.
                val iz = androidx.compose.ui.input.pointer.util.VelocityTracker()
                var yol = 0f
                var bas = 0L
                var son = 0L
                detectHorizontalDragGestures(
                    onDragStart = { iz.resetTracking(); yol = 0f; bas = 0L; basla() },
                    onDragEnd = {
                        val sure = (son - bas).coerceAtLeast(16L)
                        val ortalama = yol / sure * 1000f
                        val anlik = iz.calculateVelocity().x
                        birak(if (kotlin.math.abs(ortalama) > kotlin.math.abs(anlik)) ortalama else anlik)
                    },
                    onDragCancel = { vazgec() },
                ) { c, dx ->
                    if (bas == 0L) bas = c.previousUptimeMillis
                    son = c.uptimeMillis
                    yol += dx; iz.addPosition(c.uptimeMillis, androidx.compose.ui.geometry.Offset(yol, 0f)); c.consume(); surukle(dx)
                }
            }
            // Dokun / uzun bas: yerleşim paneli. Çift dokun: odaktaki bölme tam ekran (tekrar: geri).
            .pointerInput(Unit) {
                detectTapGestures(onTap = { e.ui.yerlesim = true }, onLongPress = { e.ui.yerlesim = true },
                    onDoubleTap = { y.buyuk = if (y.odakYan) 2 else 1 })
            }
            .semantics { contentDescription = "Bölme ayırıcı: sürükle; hızlı fırlat: bir bölme öne; dokun: yerleşimler; çift dokun: tam ekran" },
        contentAlignment = Alignment.Center,
    ) {
        // Tutamak: ortada yuvarlak, kolay görülür.
        Box(Modifier.width(18.dp).height(64.dp).clip(RoundedCornerShape(9.dp)).background(Color.Black.copy(alpha = 0.42f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center) {
            Box(Modifier.width(4.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.7f)))
        }
        CamMenu(expanded = menu, onDismissRequest = { menu = false }) {
            @Composable
            fun oge(metin: String, eylem: () -> Unit) =
                androidx.compose.material3.DropdownMenuItem(text = { Text(metin) }, onClick = { menu = false; eylem() })
            oge("Eşit  ½ | ½") { y.bolmeOrani = 0.5f }
            oge("Sol geniş  ⅔ | ⅓") { y.bolmeOrani = 2f / 3f }
            oge("Sağ geniş  ⅓ | ⅔") { y.bolmeOrani = 1f / 3f }
            oge("Yer değiştir") { y.bolmeleriDegistir() }
            oge("Yalnız sol") { y.tekBolme(sagKalsin = false) }
            oge("Yalnız sağ") { y.tekBolme(sagKalsin = true) }
        }
    }
}

/** Sürüklerken: yeni oranın önizlemesi (yüzde etiketleri; kenarda "kapanır" uyarısı). */
@Composable
private fun BolmeOnizlemesi(oran: Float, genislik: Float) {
    val sekil = RoundedCornerShape(18.dp)
    val oturan = YERLESIMLER.firstOrNull { kotlin.math.abs(it - oran) < 0.045f }
    val gosterilen = oturan ?: oran
    Row(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (sol in listOf(true, false)) {
            val pay = if (sol) gosterilen else 1f - gosterilen
            val kapanir = (sol && oran < 0.14f) || (!sol && oran > 0.86f)
            Box(
                Modifier.weight(pay.coerceAtLeast(0.001f)).fillMaxHeight().clip(sekil)
                    .background(Color.White.copy(alpha = if (kapanir) 0.06f else 0.22f))
                    .border(2.dp, Color.White.copy(alpha = if (kapanir) 0.3f else 0.85f), sekil),
                contentAlignment = Alignment.Center,
            ) {
                if (pay > 0.08f) Text(
                    if (kapanir) "Kapanır" else "%${(pay * 100).roundToInt()}",
                    color = Color(0xFF16191E), fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/** Sekme sürüklenirken ekranın iki yarısı: bırakılan yarıda yan yana açılır. */
@Composable
private fun BirakmaAlanlari(s: Sekme, konum: Offset, genislik: Int) {
    val solda = konum.x < genislik / 2f
    val koyu = Color(0xFF16191E)
    Row(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (sol in listOf(true, false)) {
            val secili = sol == solda
            val sekil = RoundedCornerShape(18.dp)
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(sekil)
                    .background(Color.White.copy(alpha = if (secili) 0.5f else 0.14f))
                    .border(2.dp, Color.White.copy(alpha = if (secili) 0.95f else 0.45f), sekil),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (sol) "Sola bırak" else "Sağa bırak", color = koyu, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp))
            }
        }
    }
    val yog = LocalDensity.current
    Box(
        Modifier.offset { IntOffset((konum.x - with(yog) { 90.dp.toPx() }).roundToInt(), (konum.y - with(yog) { 22.dp.toPx() }).roundToInt()) }
            .width(180.dp).height(44.dp).clip(RoundedCornerShape(12.dp)).background(Color.White)
            .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(s.gorunenBaslik, color = koyu, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun harf(s: Sekme): String = (s.alan.ifBlank { s.baslik }).firstOrNull()?.uppercase() ?: "+"

// ── MASA MODU ────────────────────────────────────────────────────────────────

@Composable
private fun MasaDuzeni(e: MainActivity, k: FoldingFeature) {
    val y = e.sekmeler
    val s = y.odakta
    val ui = e.ui
    var kokY by remember { mutableFloatStateOf(0f) }
    val yog = LocalDensity.current
    val ust = with(yog) { (k.bounds.top - kokY).coerceAtLeast(120f).toDp() }
    val mentese = with(yog) { k.bounds.height().toDp() }
    Column(Modifier.fillMaxSize().onGloballyPositioned { kokY = it.positionInWindow().y }) {
        if (s != null) SayfaAlani(e, s, Modifier.fillMaxWidth().height(ust))
        Spacer(Modifier.fillMaxWidth().height(mentese).background(Color(0xFF0B0B0D)))
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GeriDugmesi(e, boyut = 48.dp)
                AdresCubugu(e, s, Modifier.weight(1f), yukseklik = 46.dp, etiket = if (s?.gizli == true) "Gizli" else null)
                SekmeSayaciKucuk(e)
                MenuDugmesi(e, ui, boyut = 48.dp)
            }
            // Sayfada video varsa denetimleri burada: video üstte, parmak altta.
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { VideoDenetimi(e) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HizliDugme(Icons.Filled.Add, "Yeni sekme", Modifier.weight(1f)) { y.yeni() }
                HizliDugme(Icons.Filled.Bookmarks, "Yer imleri", Modifier.weight(1f)) { ui.panel = Panel.YERIMLERI }
                HizliDugme(Icons.Filled.Download, "İndirmeler", Modifier.weight(1f)) { ui.panel = Panel.INDIRMELER }
                HizliDugme(Icons.Filled.Key, "Şifreler", Modifier.weight(1f)) { ui.panel = Panel.KASA }
            }
        }
    }
}

@Composable
private fun HizliDugme(ikon: ImageVector, metin: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(60.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Panel2).clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(ikon, null, tint = Renk.Yazi, modifier = Modifier.size(20.dp))
        Text(metin, color = Renk.Yazi, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}


/** Bir bölme tam ekrandayken öbürü kenarda bekler: dokun ya da içeri çek → eski yerleşime dön; uzun bas → yerleşim paneli. */
@Composable
private fun KenarTutamagi(e: MainActivity, sagda: Boolean, oteki: Sekme, modifier: Modifier) {
    val y = e.sekmeler
    val sekil = if (sagda) RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp) else RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
    Column(
        modifier.width(34.dp).height(140.dp).clip(sekil).background(Color.Black.copy(alpha = 0.45f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), sekil)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { y.buyuk = 0 }, onLongPress = { e.ui.yerlesim = true })
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { c, dx -> c.consume(); if ((sagda && dx < -8f) || (!sagda && dx > 8f)) y.buyuk = 0 }
            }
            .semantics { contentDescription = "Öbür bölme: ${oteki.gorunenBaslik}. Dokun: iki bölmeye dön" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        val ikon = e.app.ikonlar.ikon(oteki.adres)
        Box(Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (ikon != null) Color.White else Color(0xFF3A3A40)),
            contentAlignment = Alignment.Center) {
            if (ikon != null) androidx.compose.foundation.Image(ikon, null, Modifier.size(16.dp))
            else Text(harf(oteki), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Icon(if (sagda) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
            tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(22.dp))
    }
}

/** Yerleşim seçeneği: oran (iki bölme) ya da tek/büyük bölme. */
private data class Yerlesim(val ad: String, val sol: Float, val buyuk: Int = 0)

private val YERLESIM_SECENEKLERI = listOf(
    Yerlesim("Eşit", 0.5f), Yerlesim("Sol geniş", 2f / 3f), Yerlesim("Sağ geniş", 1f / 3f),
    Yerlesim("Sol öne", 1f, buyuk = 1), Yerlesim("Sağ öne", 0f, buyuk = 2),
)

/**
 * İki bölme yerleşim paneli (Windows'taki döşeme gibi): küçük ekran çizimlerinden biri
 * seçilir; altta öbür bölmeye konacak sayfa (son kullanılanlar, önizlemeli) seçilir.
 * Ayırıcıya dokununca / uzun basınca, sekme düğmesine uzun basınca ya da menüden açılır.
 */
@Composable
fun YerlesimPaneli(e: MainActivity, kapat: () -> Unit) {
    val y = e.sekmeler
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f))
        .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { kapat() },
        contentAlignment = Alignment.Center) {
        val sekil = RoundedCornerShape(28.dp)
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(20.dp).shadow(24.dp, sekil)
                .cam(sekil, Renk.Murekkep)
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Yerleşim", color = Renk.Yazi, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (y.bolunmus) {
                    androidx.compose.material3.TextButton(onClick = { y.buyuk = 0; y.bolmeleriDegistir(); kapat() }) { Text("Yer değiştir", color = Renk.Yazi) }
                    androidx.compose.material3.TextButton(onClick = { y.tekBolme(sagKalsin = y.odakYan); kapat() }) { Text("Tek bölme", color = Renk.Yazi) }
                }
            }
            // Döşeme seçenekleri: her biri küçük bir ekran çizimi.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                YERLESIM_SECENEKLERI.forEach { d ->
                    val secili = y.bolunmus && (if (d.buyuk != 0) y.buyuk == d.buyuk else y.buyuk == 0 && kotlin.math.abs(y.bolmeOrani - d.sol) < 0.03f)
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (secili) Renk.Panel2 else Color.Transparent)
                        .clickable {
                            if (d.buyuk != 0) { if (!y.bolunmus) y.yanYanaAc(y.sonKullanilanDiger()); y.buyuk = d.buyuk }
                            else y.yerlesimUygula(d.sol)
                            kapat()
                        }.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth().aspectRatio(1.45f).clip(RoundedCornerShape(10.dp)).border(1.5.dp, Renk.Cizgi, RoundedCornerShape(10.dp)).padding(5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val dolu = Renk.Yazi.copy(alpha = if (secili) 0.85f else 0.55f)
                            val bos = Renk.Yazi.copy(alpha = 0.14f)
                            when (d.buyuk) {
                                1 -> { Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(dolu)); Box(Modifier.width(5.dp).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(bos)) }
                                2 -> { Box(Modifier.width(5.dp).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(bos)); Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(dolu)) }
                                else -> {
                                    Box(Modifier.weight(d.sol).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(dolu))
                                    Box(Modifier.weight(1f - d.sol).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(dolu.copy(alpha = dolu.alpha * 0.6f)))
                                }
                            }
                        }
                        Text(d.ad, color = Renk.Yazi, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
            // Öbür bölmede ne olsun: son kullanılan sayfalar (önizlemeli) ya da yeni sekme.
            val odakta = y.odakta
            val adaylar = y.sekmeler.filter { it.id != odakta?.id && !it.gizli && it.adres.startsWith("http") }
                .sortedByDescending { it.sonKullanim }.take(10)
            Text(if (y.bolunmus) "Öbür bölmeye" else "Yanına aç", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Column(Modifier.width(120.dp).clip(RoundedCornerShape(14.dp)).background(Renk.Panel)
                        .clickable { if (y.bolunmus) y.yanaKoy(y.yeni(goster = false)) else y.yanYanaAc(); y.buyuk = 0; kapat() }) {
                        Box(Modifier.fillMaxWidth().height(84.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Add, null, tint = Renk.Yazi, modifier = Modifier.size(28.dp))
                        }
                        Text("Yeni sekme", color = Renk.Yazi, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
                    }
                }
                items(adaylar.size) { i ->
                    val s = adaylar[i]
                    Column(Modifier.width(120.dp).clip(RoundedCornerShape(14.dp)).background(Renk.Panel)
                        .clickable { if (y.bolunmus) y.yanaKoy(s) else y.yanYanaAc(s); y.buyuk = 0; kapat() }) {
                        Box(Modifier.fillMaxWidth().height(84.dp).background(Renk.Panel2), contentAlignment = Alignment.Center) {
                            val o = s.onizleme
                            val ikon = e.app.ikonlar.ikon(s.adres)
                            if (o != null) androidx.compose.foundation.Image(o, null, Modifier.fillMaxSize(),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop, alignment = Alignment.TopCenter)
                            else if (ikon != null) androidx.compose.foundation.Image(ikon, null, Modifier.size(32.dp))
                            else Text(harf(s), color = Renk.Yazi, fontSize = 18.sp)
                        }
                        Text(s.gorunenBaslik, color = Renk.Yazi, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(8.dp))
                    }
                }
            }
            CalismaAlanlari(e, kaydedilebilir = true, kapat = kapat)
            Text("İpucu: ayırıcıyı hızla bir yana fırlat → öbür bölme öne çıkar; kenardaki tutamağa dokun → geri. Çift dokun: tam ekran.",
                color = Renk.Soluk, fontSize = 12.sp)
        }
    }
}


/**
 * Uygulama kipinde (ana ekran kısayolu) adres çubuğu yok: sağ üstte küçük, yarı saydam
 * bir düğme kalır. Yenile, paylaş ve "Gezer'de aç" (çubuğu geri getirir).
 */
@Composable
private fun UygulamaDugmesi(e: MainActivity, s: Sekme, modifier: Modifier) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier.windowInsetsPadding(tarayiciKenarPayi()).padding(top = 6.dp, end = 6.dp)) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(17.dp)).background(Color.Black.copy(alpha = 0.28f))
            .clickable { menu = true }, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.MoreVert, "Uygulama menüsü", tint = Color.White, modifier = Modifier.size(20.dp))
        }
        CamMenu(expanded = menu, onDismissRequest = { menu = false }) {
            androidx.compose.material3.DropdownMenuItem(text = { Text("Yenile") }, onClick = { menu = false; s.webView?.reload() })
            androidx.compose.material3.DropdownMenuItem(text = { Text("Paylaş") }, onClick = { menu = false; e.paylas(s.adres, s.gorunenBaslik) })
            androidx.compose.material3.DropdownMenuItem(text = { Text("Gezer'de aç") }, onClick = { menu = false; s.uygulama = false; e.cubukGizli = false })
        }
    }
}

/**
 * Çalışma alanları (kayıtlı sekme çiftleri). Yerleşim panelinde ekrandaki çift adla kaydedilir;
 * başlangıç sayfasında yalnız liste. Dokun: çift aynı düzenle açılır. Uzun bas: adlandır / sil.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun CalismaAlanlari(
    e: MainActivity, kaydedilebilir: Boolean, kapat: () -> Unit, modifier: Modifier = Modifier,
    anaSayfada: Boolean = false, kompakt: Boolean = false, baslikGoster: Boolean = true,
) {
    val y = e.sekmeler
    val ciftler = y.siraliCiftler
    val ekrandaki = y.ekrandakiCift()
    val kaydetVar = kaydedilebilir && y.bolunmus && y.etkin?.gizli != true && y.yan?.gizli != true
    if (ciftler.isEmpty() && !kaydetVar) return
    var ad by remember { mutableStateOf("") }
    var adlandirilan by remember { mutableStateOf<com.erkanoz.gezer.sekme.SekmeCifti?>(null) }
    var duzenlenenOturum by remember { mutableStateOf<com.erkanoz.gezer.sekme.SekmeCifti?>(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (anaSayfada) 6.dp else 10.dp)) {
        if (baslikGoster) {
            if (anaSayfada) {
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                    Text("Çalışma alanları", color = Renk.Yazi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            } else Text("Çalışma alanları", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (kaydetVar) {
            if (ekrandaki != null) Text("Ekrandaki düzen kayıtlı: “${ekrandaki.ad}”", color = Renk.Soluk, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val ipucu = "${y.etkin?.alan.orEmpty()} + ${y.yan?.alan.orEmpty()}"
                androidx.compose.foundation.text.BasicTextField(
                    ad, { ad = it.take(60) }, singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = Renk.Yazi, fontSize = 15.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Renk.Yazi),
                    modifier = Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(50)).background(Renk.Panel)
                        .padding(horizontal = 16.dp).wrapContentHeight(Alignment.CenterVertically),
                    decorationBox = { ic -> Box { if (ad.isEmpty()) Text("Ad (ör. Dava + evrak) · $ipucu", color = Renk.Soluk, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); ic() } },
                )
                androidx.compose.material3.Button(onClick = {
                    y.ciftKaydet(ad)?.let { e.bildir("Kaydedildi: ${it.ad}") }
                    ad = ""
                }, colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Renk.Yazi, contentColor = Renk.Murekkep)) {
                    Text(if (ekrandaki != null && ad.isBlank()) "Güncelle" else "Kaydet")
                }
            }
        }
        if (ciftler.isNotEmpty()) androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ciftler.size, key = { ciftler[it].id }) { i ->
                val c = ciftler[i]
                var menu by remember { mutableStateOf(false) }
                Box {
                    val genislik = when {
                        anaSayfada && ciftler.size == 1 -> Modifier.fillParentMaxWidth()
                        kompakt -> Modifier.fillParentMaxWidth(0.94f)
                        else -> Modifier.width(184.dp)
                    }
                    val sekil = RoundedCornerShape(16.dp)
                    val kart = genislik.clip(sekil).background(Renk.Panel)
                        .then(if (anaSayfada) Modifier.border(1.dp, Renk.Cizgi, sekil) else Modifier)
                        .combinedClickable(onClick = { y.ciftAc(c); kapat() }, onLongClick = { menu = true })
                        .padding(if (kompakt) 6.dp else 12.dp)
                    val bolmeler: @Composable RowScope.() -> Unit = {
                        listOf(c.sol to c.sabitSol, c.sag to c.sabitSag).forEachIndexed { j, (adres, sabit) ->
                            val boyut = if (kompakt) Modifier.size(44.dp)
                                else Modifier.weight(if (j == 0) c.oran else 1f - c.oran).fillMaxHeight()
                            val taraf = if (j == 0) "Sol bölme" else "Sağ bölme"
                            val alan = com.erkanoz.gezer.sekme.alanAdi(adres)
                            Box(
                                boyut.clip(RoundedCornerShape(8.dp)).background(Renk.Panel2)
                                    .then(if (anaSayfada) Modifier.clickable(role = Role.Button) {
                                        y.ciftAc(c, sagOdakli = j == 1)
                                        kapat()
                                    }.semantics { contentDescription = "$taraf: ${alan.ifBlank { c.ad }}" } else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                val ikon = e.app.ikonlar.ikon(adres)
                                if (ikon != null) Image(ikon, null, Modifier.size(20.dp).clip(RoundedCornerShape(4.dp)))
                                else Text(alan.take(1).uppercase(), color = Renk.Yazi, fontSize = 14.sp)
                                if (sabit) Icon(Icons.Filled.PushPin, null, tint = Renk.Soluk,
                                    modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(11.dp))
                            }
                        }
                    }
                    val adVeRaptiye: @Composable RowScope.() -> Unit = {
                        Text(c.ad, Modifier.weight(1f), color = Renk.Yazi, fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IkonDugme(
                            if (c.sabit) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            if (c.sabit) "Sabitlemeyi kaldır" else "Ana sayfaya sabitle",
                            {
                                y.ciftSabitle(c.id, !c.sabit)
                                e.bildir(if (c.sabit) "Sabitleme kaldırıldı" else "Ana sayfaya sabitlendi")
                            },
                            boyut = if (kompakt) 44.dp else 36.dp, renk = if (c.sabit) Renk.Yazi else Renk.Soluk,
                        )
                    }
                    if (kompakt) {
                        Row(kart, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), content = bolmeler)
                            adVeRaptiye()
                        }
                    } else {
                        Column(kart, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), content = bolmeler)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, content = adVeRaptiye)
                            Text("${com.erkanoz.gezer.sekme.alanAdi(c.sol)} · ${com.erkanoz.gezer.sekme.alanAdi(c.sag)}", color = Renk.Soluk,
                                fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    CamMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Aç") }, onClick = { menu = false; y.ciftAc(c); kapat() })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Oturum sekmelerini seç") },
                            onClick = { menu = false; duzenlenenOturum = c })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Yeniden adlandır") }, onClick = { menu = false; adlandirilan = c })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Sil") }, onClick = { menu = false; y.ciftSil(c); e.bildir("Silindi: ${c.ad}") })
                    }
                }
            }
        }
    }
    duzenlenenOturum?.let { CalismaSekmesiSecimi(e, it) { duzenlenenOturum = null } }
    adlandirilan?.let { c ->
        var yeniAd by remember(c.id) { mutableStateOf(c.ad) }
        GezerUyariPenceresi(
            onDismissRequest = { adlandirilan = null },
            title = { Text("Çalışma alanının adı") },
            text = { androidx.compose.material3.OutlinedTextField(yeniAd, { yeniAd = it.take(60) }, singleLine = true) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { y.ciftAdlandir(c, yeniAd); adlandirilan = null }) { Text("Kaydet") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { adlandirilan = null }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun CalismaSekmesiSecimi(e: MainActivity, c: com.erkanoz.gezer.sekme.SekmeCifti, kapat: () -> Unit) {
    val y = e.sekmeler
    val adaylar = y.ciftAdaylari(c)
    var secilenler by remember(c.id) { mutableStateOf(c.ekSekmeler.map { it.adres }.toSet()) }
    GezerUyariPenceresi(
        onDismissRequest = kapat,
        title = { Text("Oturum sekmeleri") },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 320.dp)) {
                if (adaylar.isEmpty()) item { Text("Eklenebilecek başka açık sekme yok.") }
                items(adaylar.size, key = { adaylar[it].adres }) { i ->
                    val aday = adaylar[i]
                    val secili = aday.adres in secilenler
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Checkbox) {
                        secilenler = if (secili) secilenler - aday.adres else secilenler + aday.adres
                    }, verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = secili, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                        Text(aday.baslik.ifBlank { aday.adres }, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { y.ciftSekmeleriniKaydet(c, secilenler); kapat() }) { Text("Kaydet") }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = kapat) { Text("Vazgeç") } },
    )
}
