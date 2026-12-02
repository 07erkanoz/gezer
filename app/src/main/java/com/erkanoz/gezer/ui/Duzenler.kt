package com.erkanoz.gezer.ui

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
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
 *  - Aşağı kaydırınca şerit gizlenir, yukarı kaydırınca döner. Android'in durum
 *    çubukları kaydırmayla değişmez (sayfa boyu oynamasın): sayfa açıkken gizli.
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
    val duvarTam = !masa && a.duvarVar && odakta != null && odakta.baslangicSayfasi && !odakta.gizli && !y.bolunmus
    // Tek bölmede gizli sekme: kök (durum çubuğunun arkası) koyu, simgeler beyaz.
    val gizliKok = !masa && odakta?.gizli == true && !y.bolunmus
    val gizliEkranda = listOfNotNull(y.etkin, if (genis && !masa) y.yan else null).any { it.gizli }
    val anaPalet = LocalPalet.current
    // Yeni sekmede şerit hiç gizlenmez (kaydırılacak sayfa yok).
    // Tam ekranda da şerit kaydırmaya uyar: girişte gizlenir, yukarı çekince ya da geri tuşuyla döner
    // (yoksa "Tam ekrandan çık" düğmesi de gizli menüde kalır, çıkılamaz).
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
    val gizli = (e.cubukGizli && odakta?.baslangicSayfasi != true && !masa) || klavyeSayfada
    // Sistem çubukları kaydırmayla DEĞİŞMEZ (değişirse sayfa boyu oynar, bölmeler birlikte zıplar):
    // sayfa açıkken (ayar açıksa) hep gizli, yeni sekmede ve panellerde görünür.
    // Yan yanada iki bölmeye birlikte bakılır: odak bölme değişince çubuklar oynamasın.
    val gorunenler = listOfNotNull(y.etkin, if (genis && !masa) y.yan else null)
    val sistemGizli = e.tamEkranKipi || (a.durumGizle && !masa && gorunenler.any { !it.baslangicSayfasi })
    val tamEkranVideo = e.tamEkranVar
    SideEffect {
        e.genisEkran = genis && !masa
        e.sistemCubuklari(sistemGizli)
        e.sistemSimgeleri(if (duvarTam) a.duvarKoyu else if (gizliKok) true else anaPalet.koyu)
        e.gizliGorunur(gizliEkranda)
        if (tamEkranVideo) e.masaVideoDuzeni(masa, k?.bounds?.top ?: 0, k?.bounds?.bottom ?: 0)
    }

    BackHandler {
        val s = y.odakta
        when {
            e.tamEkranda -> e.tamEkranKapat()
            ui.panel != Panel.YOK -> ui.panel = Panel.YOK
            s?.bulAcik == true -> { s.webView?.clearMatches(); s.bulAcik = false }
            s?.notAcik == true -> s.notAcik = false
            s?.okuma != null -> s.okuma = null
            e.cubukGizli -> e.cubukGizli = false
            s?.webView?.canGoBack() == true -> s.webView?.goBack()
            s?.disaridan == true -> { y.kapat(s); e.moveTaskToBack(true) }
            e.tamEkranKipi -> e.tamEkranKipi = false
            else -> e.moveTaskToBack(true)
        }
    }

    var kokGenislik by remember { mutableIntStateOf(1) }
    Box(Modifier.fillMaxSize().background(if (gizliKok) Color(0xFF17151C) else anaPalet.murekkep).onSizeChanged { kokGenislik = it.width }) {
        if (duvarTam) DuvarKagidi(a, Modifier.fillMaxSize())
        CompositionLocalProvider(LocalDuvarKokte provides duvarTam) {
            // Tam ekranda çentik payı da bırakılmaz: yalnız (görünürse) sistem çubukları ve klavye.
            val kenar = if (sistemGizli) WindowInsets.systemBars.union(WindowInsets.ime) else WindowInsets.safeDrawing
            Box(Modifier.fillMaxSize().windowInsetsPadding(kenar)) {
                if (masa) MasaDuzeni(e, k!!) else Sayfalar(e, genis, gosterSerit = !gizli)
            }
        }
        val panelAcik = ui.panel != Panel.YOK && ui.panel != Panel.SEKMELER
        // Katmanlar AYRI PENCEREDE açılır: WebView'ler kökteki Compose katmanlarının
        // üstüne çizilebiliyor; ayrı pencere her zaman en üstte kalır.
        if (ui.panel == Panel.SEKMELER || ui.suruklenen != null) UstKatman({ ui.panel = Panel.YOK; ui.suruklenen = null }) {
            var g by remember { mutableIntStateOf(kokGenislik) }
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
        SideEffect {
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
                // Panellerin arkasında sayfa buzlu cam gibi görünür (Android 12+, cihaz destekliyorsa).
                if (bulanik && android.os.Build.VERSION.SDK_INT >= 31 && w.windowManager.isCrossWindowBlurEnabled) {
                    w.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.attributes = w.attributes.apply { blurBehindRadius = 48 }
                }
                w.setWindowAnimations(0)
                w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            }
        }
        icerik()
    }
}

fun sekmeleriAc(e: MainActivity): () -> Unit = {
    e.sekmeler.onizlemeAl(e.sekmeler.odakta)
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
        Box(Modifier.fillMaxSize()) {
            SayfaAlani(e, s, Modifier.fillMaxSize().then(ustKayma(e, s, gosterSerit)))
            Serit(e, gosterSerit, Modifier.align(if (e.app.ayarlar.cubukUstte) Alignment.TopCenter else Alignment.BottomCenter))
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val genislik = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        // Sürüklerken sayfalar yeniden boyutlanmaz (takılmanın sebebi buydu): yalnız önizleme
        // çizilir, bırakınca bir kez uygulanır. ⅓ · ½ · ⅔ noktalarına oturur; kenara itilen bölme kapanır.
        var surukOran by remember { mutableStateOf<Float?>(null) }
        Row(Modifier.fillMaxSize()) {
            Bolme(e, sol, Modifier.weight(y.bolmeOrani).fillMaxHeight(), seritBurada = !y.odakYan, gosterSerit)
            Box(Modifier.width(6.dp).fillMaxHeight().background(Color(0xFF0B0B0D)))
            Bolme(e, sag, Modifier.weight(1f - y.bolmeOrani).fillMaxHeight(), seritBurada = y.odakYan, gosterSerit)
        }
        surukOran?.let { BolmeOnizlemesi(it, genislik) }
        Ayirici(
            e = e,
            x = with(LocalDensity.current) { ((surukOran ?: y.bolmeOrani) * genislik).toDp() },
            basla = { surukOran = y.bolmeOrani },
            surukle = { dx -> surukOran = ((surukOran ?: y.bolmeOrani) + dx / genislik).coerceIn(0.04f, 0.96f) },
            birak = {
                val o = surukOran
                surukOran = null
                when {
                    o == null -> Unit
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
private fun Bolme(e: MainActivity, s: Sekme, modifier: Modifier, seritBurada: Boolean, gosterSerit: Boolean) {
    Box(
        modifier.pointerInput(s.id) {
            awaitPointerEventScope {
                while (true) {
                    val olay = awaitPointerEvent(PointerEventPass.Initial)
                    if (olay.type == PointerEventType.Press) e.sekmeler.bolmeyeOdaklan(s)
                }
            }
        },
    ) {
        SayfaAlani(e, s, Modifier.fillMaxSize().then(if (seritBurada) ustKayma(e, s, gosterSerit) else Modifier))
        if (seritBurada) Serit(e, gosterSerit, Modifier.align(if (e.app.ayarlar.cubukUstte) Alignment.TopCenter else Alignment.BottomCenter))
    }
}

/**
 * Çubuk üstteyken sayfa, çubuk görünürken onun yüksekliği kadar AŞAĞI KAYAR
 * (Chrome gibi): sitenin üst menüsü çubuğun altında kalmaz. Sayfanın boyu
 * değişmez (yeniden düzen yok, zıplama yok); yalnız yeri kayar.
 */
@Composable
private fun ustKayma(e: MainActivity, s: Sekme, gosterSerit: Boolean): Modifier {
    val ustte = e.app.ayarlar.cubukUstte
    val hedef = if (ustte && gosterSerit && !s.baslangicSayfasi) 72.dp else 0.dp
    val kayma by androidx.compose.animation.core.animateDpAsState(hedef, label = "ustKayma")
    if (!ustte && kayma == 0.dp) return Modifier
    return Modifier.offset { androidx.compose.ui.unit.IntOffset(0, kayma.roundToPx()) }
}

/** Yüzen şerit: geri · adres · sekmeler · menü. Kaydırınca aşağı kayıp kaybolur. */
@Composable
private fun Serit(e: MainActivity, goster: Boolean, modifier: Modifier) {
    val s = e.sekmeler.odakta
    val a = e.app.ayarlar
    // Yeni sekmede şerit duvar kâğıdına uyar (koyu zeminde koyu cam); sayfalarda temaya.
    val koyu = when {
        s?.gizli == true -> true // gizli sekme her zaman koyu
        s?.baslangicSayfasi == true && a.duvarVar -> a.duvarKoyu
        else -> LocalPalet.current.koyu
    }
    AnimatedVisibility(
        visible = goster,
        modifier = modifier,
        enter = slideInVertically { if (a.cubukUstte) -it else it } + fadeIn(),
        exit = slideOutVertically { if (a.cubukUstte) -it else it } + fadeOut(),
    ) {
        CompositionLocalProvider(LocalPalet provides if (koyu) CamKoyuPalet else CamAcikPalet) {
            val sekil = RoundedCornerShape(26.dp)
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp).widthIn(max = 560.dp).fillMaxWidth().height(52.dp)
                    .clip(sekil).background(if (koyu) SeritKoyu else SeritAcik)
                    .border(1.dp, if (koyu) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f), sekil)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GeriDugmesi(e, boyut = 44.dp)
                AdresCubugu(e, s, Modifier.weight(1f), yukseklik = 40.dp, etiket = if (s?.gizli == true) "Gizli" else null,
                    zemin = if (koyu) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f))
                SekmeSayaciKucuk(e, boyut = 44.dp)
                MenuDugmesi(e, e.ui, boyut = 44.dp)
            }
        }
    }
}

@Composable
fun SekmeSayaciKucuk(e: MainActivity, boyut: Dp = 48.dp) {
    val sayi = e.sekmeler.sekmeler.size
    Box(
        Modifier.size(boyut).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = sekmeleriAc(e))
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
private fun Ayirici(e: MainActivity, x: Dp, basla: () -> Unit, surukle: (Float) -> Unit, birak: () -> Unit, vazgec: () -> Unit) {
    val y = e.sekmeler
    var menu by remember { mutableStateOf(false) }
    Box(
        Modifier.offset(x = x - 14.dp).width(28.dp).fillMaxHeight()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { basla() },
                    onDragEnd = { birak() },
                    onDragCancel = { vazgec() },
                ) { c, dx -> c.consume(); surukle(dx) }
            }
            .pointerInput(Unit) { detectTapGestures(onTap = { menu = true }, onDoubleTap = { y.bolmeOrani = 0.5f }) }
            .semantics { contentDescription = "Bölme ayırıcı: sürükle, dokununca yerleşimler, çift dokununca eşitle" },
        contentAlignment = Alignment.Center,
    ) {
        // Tutamak: ortada yuvarlak, kolay görülür.
        Box(Modifier.width(18.dp).height(64.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF2A2A2E)),
            contentAlignment = Alignment.Center) {
            Box(Modifier.width(4.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.7f)))
        }
        androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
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
