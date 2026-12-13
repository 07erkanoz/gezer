package com.erkanoz.gezer.ui

import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.SpaceDashboard
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.OfflinePin
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.girdiyiAdreseCevir
import com.erkanoz.gezer.kasa.DoldurTeklifi
import com.erkanoz.gezer.kasa.KayitBildirimi
import com.erkanoz.gezer.sekme.Sekme
import com.erkanoz.gezer.sekme.alanAdi
import com.erkanoz.gezer.uyap.UyapDonus
import kotlin.math.abs

/** Gezer'in açılır panelleri. SEKMELER: küçük sekme seçici. */
enum class Panel { YOK, SEKMELER, INDIRMELER, KASA, YERIMLERI, GORUNUM, GECMIS, KOLEKSIYONLAR, ALINTILAR, ESITLEME }

class ArayuzDurumu {
    var panel by mutableStateOf(Panel.YOK)
    var yaninaSekmeSec by mutableStateOf<Long?>(null)
    /** Sekme seçiciden sürüklenen sekme ve parmağın kök koordinatlardaki yeri. */
    var suruklenen by mutableStateOf<Sekme?>(null)
    var surukKonum by mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)
    /** Koleksiyonlar paneli bu sekmeyi eklemek için açıldıysa. */
    var koleksiyonaEkle by mutableStateOf<Sekme?>(null)
    /** Adres çubuğuna odaklan (Ctrl+L). Sayaç: her artışta bir kez. */
    var adreseOdaklan by mutableIntStateOf(0)
    var islenenAdresOdagi = 0
    /** Adres çubuğuna yazılıyor mu (klavye adres için açıksa çubuk gizlenmez). */
    var adresOdakli by mutableStateOf(false)
    /** Açık QR penceresinin adresi. */
    var qr by mutableStateOf<String?>(null)
    /** "Cihaza gönder" penceresi bu sayfa için açık. */
    var cihazaGonder by mutableStateOf<Pair<String, String>?>(null)
    /** Öteki cihazlardan gelen, henüz açılmamış ya da kapatılmamış sekmeler (en eskisi önce gösterilir). */
    val gelenSekmeler = androidx.compose.runtime.mutableStateListOf<com.erkanoz.gezer.esitleme.Paylasim>()
    var siteDenetimi by mutableStateOf<Pair<Long, String>?>(null)
    /** İki bölme yerleşim paneli (Windows döşeme gibi) açık mı. */
    var yerlesim by mutableStateOf(false)

    /** Uzun basma menüsü; parmak kaldırılmadan kaydırılırken parmağın ekrandaki yeri. */
    var baglam by mutableStateOf<BaglamIstegi?>(null)
        private set
    var baglamVurgu by mutableStateOf<androidx.compose.ui.geometry.Offset?>(null)
    val baglamAlanlari = HashMap<BaglamEylemi, androidx.compose.ui.geometry.Rect>()
    fun baglamAc(i: BaglamIstegi) { baglamAlanlari.clear(); baglamVurgu = null; baglam = i }
    fun baglamKapat() { baglam = null; baglamVurgu = null; baglamAlanlari.clear() }
    fun baglamSec(o: BaglamEylemi) { baglamKapat(); o.eylem() }
    /** Uzun basıp kaldırmadan kaydırılan parmak kalktı: üstünde durduğu seçenek seçilir. */
    fun baglamParmakKalkti(x: Float, y: Float) {
        val n = androidx.compose.ui.geometry.Offset(x, y)
        baglamVurgu = null
        baglamAlanlari.entries.firstOrNull { it.value.contains(n) }?.key?.let { baglamSec(it) }
    }
}

@Composable
fun IkonDugme(
    ikon: ImageVector,
    aciklama: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    renk: Color = Renk.Yazi,
    zemin: Color = Color.Transparent,
    boyut: Dp = 48.dp,
    etkin: Boolean = true,
    rozet: Boolean = false,
) {
    Box(
        modifier
            .size(boyut)
            .clip(RoundedCornerShape(14.dp))
            .background(zemin)
            .clickable(enabled = etkin, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = aciklama },
        contentAlignment = Alignment.Center,
    ) {
        Icon(ikon, null, tint = if (etkin) renk else Renk.Pasif.copy(alpha = 0.55f), modifier = Modifier.size(22.dp))
        if (rozet) Box(Modifier.align(Alignment.TopEnd).padding(9.dp).size(8.dp).clip(CircleShape).background(Renk.Yazi))
    }
}

@Composable
fun SekmeSayaci(sayi: Int, onClick: () -> Unit, boyut: Dp = 48.dp) {
    Box(
        Modifier.size(boyut).clip(RoundedCornerShape(16.dp)).border(2.dp, Renk.Yazi, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Sekmeler: $sayi açık" },
        contentAlignment = Alignment.Center,
    ) {
        Text(if (sayi > 99) ":D" else "$sayi", color = Renk.Yazi, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

fun gorunenAdres(adres: String): String = adres
    .removePrefix("https://").removePrefix("http://").removePrefix("www.").removeSuffix("/")

/**
 * Adres çubuğu: tek gri kutu. Dururken yalnız alan adı (Chrome gibi), dokununca
 * tam adres seçili gelir. Sağda sekme sayısı. Dururken sağa/sola KAYDIRMAK
 * önceki/sonraki sekmeye geçer.
 */
@Composable
fun AdresCubugu(
    e: MainActivity, sekme: Sekme?, modifier: Modifier = Modifier, yukseklik: Dp = 40.dp,
    etiket: String? = null, sekmeleriAc: (() -> Unit)? = null, zemin: Color = Renk.Panel2,
    anaSayfada: Boolean = false,
) {
    val odak = LocalFocusManager.current
    var odakli by remember { mutableStateOf(false) }
    var deger by remember(sekme?.id) { mutableStateOf(TextFieldValue("")) }
    var toplam by remember { mutableFloatStateOf(0f) }
    val esik = with(LocalDensity.current) { 64.dp.toPx() }
    val adres = sekme?.adres.orEmpty()
    val guvenli = adres.startsWith("https://")
    val kilitli = sekme?.gizli == true && e.gizliKilitli
    val kisa = when {
        kilitli -> "Kilitli"
        PdfAdres.mi(adres) -> "PDF · " + PdfAdres.ad(adres).removeSuffix(".pdf")
        adres.startsWith("file://") && adres.endsWith(".mht") ->
            "Çevrimdışı · " + android.net.Uri.decode(adres.substringAfterLast('/')).removeSuffix(".mht")
        else -> sekme?.alan?.ifBlank { gorunenAdres(adres) } ?: ""
    }

    fun git(girdi: String = deger.text, hazirAdres: String? = null) {
        val hedef = hazirAdres ?: girdiyiAdreseCevir(girdi)
        if (hedef.isBlank()) return
        val s = sekme ?: e.sekmeler.yeni()
        e.sekmeler.ac(s, hedef)
        odak.clearFocus()
    }
    // Yazarken: satır içi tamamlama (Chrome gibi), geçmiş/yer imi ve arama önerileri. Arama işi ana
    // iş parçacığında yapılmaz; her harfte klavye akıcı kalsın.
    var silindi by remember { mutableStateOf(false) }
    val yazilan = if (odakli) deger.text else ""
    val duzenleniyor = odakli && yazilan.isNotBlank() && yazilan != adres && !(kilitli && yazilan == kisa)
    var yerel by remember { mutableStateOf(emptyList<Oneri>()) }
    var arama by remember { mutableStateOf(emptyList<String>()) }
    androidx.compose.runtime.LaunchedEffect(yazilan, duzenleniyor) {
        if (!duzenleniyor) { yerel = emptyList(); return@LaunchedEffect }
        val imler = e.app.yerImleri.liste.map { Oneri(it.adres, it.baslik, true) }
        val gecmis = e.app.gecmis
        val kayitlar = gecmis.liste.toList()
        yerel = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { oneriler(imler, gecmis, kayitlar, yazilan) }
    }
    val aramaAcik = e.app.ayarlar.aramaOnerileri && sekme?.gizli != true
    androidx.compose.runtime.LaunchedEffect(yazilan, duzenleniyor, aramaAcik) {
        if (!duzenleniyor || !aramaAcik || yazilan.contains("://")) { arama = emptyList(); return@LaunchedEffect }
        kotlinx.coroutines.delay(120)
        aramaOnerileriGetir(yazilan.trim())?.let { arama = it }
    }
    val tamamlama = if (duzenleniyor && !silindi && deger.selection.collapsed && deger.selection.end == yazilan.length)
        satirIciTamamla(yazilan, yerel) else null

    val odakIstek = remember { androidx.compose.ui.focus.FocusRequester() }
    val istek = e.ui.adreseOdaklan
    androidx.compose.runtime.LaunchedEffect(istek) {
        if (istek != e.ui.islenenAdresOdagi && runCatching { odakIstek.requestFocus() }.getOrDefault(false)) {
            e.ui.islenenAdresOdagi = istek
        }
    }
    val sekil = RoundedCornerShape(if (anaSayfada) 22.dp else yukseklik / 2)
    val yaziBoyutu = if (anaSayfada) 17.sp else 15.sp

    Row(
        modifier
            .height(yukseklik)
            .clip(sekil)
            .background(if (odakli) Renk.Panel else zemin)
            .border(if (odakli) 1.5.dp else if (anaSayfada) 1.dp else 0.dp,
                if (odakli) Renk.Yazi.copy(alpha = 0.35f) else if (anaSayfada) Renk.Cizgi else Color.Transparent, sekil)
            .pointerInput(sekme?.id, odakli) {
                if (odakli) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { toplam = 0f },
                    onDragCancel = { toplam = 0f },
                    onDragEnd = {
                        if (abs(toplam) > esik) e.sekmeler.komsuyaGec(if (toplam < 0) 1 else -1)
                        toplam = 0f
                    },
                ) { c, d -> c.consume(); toplam += d }
            }
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // VPN açıkken kilit yerine VPN kilidi (yeşil): trafiğin VPN'den geçtiği bir bakışta görünsün.
        val vpn = e.vpnAcik && !odakli && adres.isNotBlank()
        val simge = when {
            odakli || adres.isBlank() -> Icons.Filled.Search
            vpn -> Icons.Filled.VpnLock
            guvenli -> Icons.Filled.Lock
            else -> Icons.Filled.Language
        }
        val simgeRengi = if (vpn) Color(0xFF2E9D5B) else Renk.Soluk
        val site = if (!odakli && !kilitli && sekme != null)
            remember(adres) { com.erkanoz.gezer.sekme.kokeni(adres) } else null
        if (site != null && sekme != null) {
            IkonDugme(simge, if (vpn) "Site bilgisi, VPN açık" else "Site bilgisi",
                { e.ui.siteDenetimi = sekme.id to site }, boyut = yukseklik, renk = simgeRengi)
        } else {
            Icon(simge, null, tint = simgeRengi, modifier = Modifier.size(if (anaSayfada) 22.dp else 15.dp))
        }
        BasicTextField(
            value = if (odakli) deger else TextFieldValue(kisa),
            onValueChange = {
                // Odaklanan dokunuş imleci ESKİ (kısa) metne koyar; tam adres seçiliyken bunu yok say.
                if (odakli && !(it.text == kisa && kisa != adres && (deger.text == adres || kilitli))) {
                    val sondanSilme = it.text.length == deger.text.length - 1 && deger.text.startsWith(it.text)
                    when {
                        // Tamamlama varken ilk geri silme yalnız tamamlamayı kaldırır (Chrome gibi).
                        tamamlama != null && sondanSilme -> { silindi = true; return@BasicTextField }
                        it.text.length < deger.text.length -> silindi = true
                        it.text != deger.text -> silindi = false
                    }
                    deger = it
                }
            },
            singleLine = true,
            textStyle = TextStyle(color = Renk.Yazi, fontSize = yaziBoyutu,
                fontWeight = if (odakli) FontWeight.Normal else FontWeight.Medium,
                // Dururken alan adı ortada (Safari gibi); yazarken soldan.
                textAlign = if (odakli) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.Center),
            cursorBrush = SolidColor(Renk.Yazi),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onGo = { if (tamamlama != null) git(hazirAdres = tamamlama.second) else git() }),
            visualTransformation = if (tamamlama != null) TamamlamaGorunumu(tamamlama.first, Renk.Yazi.copy(alpha = 0.16f))
                else androidx.compose.ui.text.input.VisualTransformation.None,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp)
                .focusRequester(odakIstek)
                .semantics { contentDescription = "Adres" }
                .onFocusChanged { f ->
                    if (f.isFocused && !odakli) { deger = if (kilitli) TextFieldValue("") else TextFieldValue(adres, TextRange(0, adres.length)); silindi = false }
                    odakli = f.isFocused
                    e.ui.adresOdakli = f.isFocused
                },
            decorationBox = { ic ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if ((odakli && deger.text.isEmpty()) || (!odakli && adres.isBlank()))
                        Text("Ara veya adres yaz", color = Renk.Soluk, fontSize = yaziBoyutu, maxLines = 1)
                    ic()
                }
            },
        )
        if (odakli) {
            if (deger.text.isNotEmpty())
                IkonDugme(Icons.Filled.Close, "Temizle", { deger = TextFieldValue("") }, boyut = 34.dp, renk = Renk.Soluk)
            else IkonDugme(Icons.Filled.Mic, "Sesle ara", { e.sesliAra() }, boyut = 34.dp, renk = Renk.Soluk)
            // Öneriler ayrı pencerede: çubuğun hangi yanında yer varsa orada.
            if (duzenleniyor) {
                val aranan = yazilan.trim()
                val satirlar = buildList<OneriSatiri> {
                    yerel.take(if (arama.isEmpty()) 6 else 4).forEach { add(OneriSatiri.Sayfa(it)) }
                    arama.filter { !it.equals(aranan, true) }.take(if (yerel.isEmpty()) 6 else 4).forEach { add(OneriSatiri.Arama(it)) }
                }
                if (satirlar.isNotEmpty()) OneriListesi(satirlar, sec = { o ->
                    when (o) {
                        is OneriSatiri.Sayfa -> git(hazirAdres = o.oneri.adres)
                        is OneriSatiri.Arama -> git(o.metin)
                        is OneriSatiri.BuSayfa -> {}
                    }
                }, doldur = { metin -> deger = TextFieldValue("$metin ", TextRange(metin.length + 1)); silindi = true })
                // Tamamlanan site önden getirilir: Git'e basınca hazır olsun.
                val aday = tamamlama?.second
                androidx.compose.runtime.LaunchedEffect(aday) {
                    if (aday != null) { kotlinx.coroutines.delay(300); e.motor.onYukle(aday) }
                }
            } else if (yazilan == adres && adres.startsWith("http") && !kilitli) {
                // Henüz yazılmadı: bu sayfanın satırı (kopyala, paylaş; dokun: düzenle).
                OneriListesi(listOf(OneriSatiri.BuSayfa(sekme?.baslik.orEmpty(), adres)), sec = {
                    deger = TextFieldValue(adres, TextRange(adres.length))
                }, doldur = {}, kopyala = { e.motor.kopyala(adres); odak.clearFocus() },
                    paylas = { e.paylas(adres, sekme?.baslik.orEmpty()); odak.clearFocus() })
            }
        } else {
            if (anaSayfada) IkonDugme(Icons.Filled.Mic, "Sesle ara", { e.sesliAra() }, boyut = 48.dp, renk = Renk.Soluk)
            if (etiket != null)
                Text(etiket, color = Renk.Soluk, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 4.dp).clip(RoundedCornerShape(6.dp)).background(Renk.Panel)
                        .padding(horizontal = 6.dp, vertical = 2.dp))
            if (sekme != null && sekme.ilerleme < 100 && adres.isNotBlank())
                IkonDugme(Icons.Filled.Close, "Durdur", { sekme.webView?.stopLoading() }, boyut = 34.dp, renk = Renk.Soluk)
            if (sekmeleriAc != null) {
                val sayi = e.sekmeler.sekmeler.size
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = sekmeleriAc)
                        .semantics { contentDescription = "Sekmeler: $sayi açık" },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(22.dp).border(1.5.dp, Renk.Yazi, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                        Text(if (sayi > 99) ":D" else "$sayi", color = Renk.Yazi, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private data class Oneri(val adres: String, val baslik: String, val yerImi: Boolean)

private sealed interface OneriSatiri {
    data class Sayfa(val oneri: Oneri) : OneriSatiri
    data class Arama(val metin: String) : OneriSatiri
    data class BuSayfa(val baslik: String, val adres: String) : OneriSatiri
}

/** Yer imleri ve geçmişten öneri. Arka planda çalışır; listeler ana iş parçacığında kopyalanıp verilir. */
private fun oneriler(imler: List<Oneri>, gecmis: com.erkanoz.gezer.gecmis.Gecmis,
                     kayitlar: List<com.erkanoz.gezer.gecmis.GecmisKaydi>, metin: String): List<Oneri> {
    val m = metin.trim()
    // Adresi yazılanla başlayan yer imi önce (alan adı yazılıyorsa doğrudan o site).
    val bulunan = imler.filter { it.adres.contains(m, true) || it.baslik.contains(m, true) }
        .sortedByDescending { gorunenAdres(it.adres).startsWith(m, true) }.take(3)
    val g = gecmis.ara(m, 8, kayitlar).map { Oneri(it.adres, it.baslik, false) }
    // Alan adıyla başlayan geçmiş kaydı, başlığında geçen yer iminden önce gelsin.
    val (basta, diger) = (bulunan + g).distinctBy { it.adres }.partition { gorunenAdres(it.adres).startsWith(m, true) }
    return (basta + diger).take(6)
}

/**
 * Satır içi tamamlama: yazılan, bir önerinin alan adının (ya da tam adresinin) başıysa kalanı.
 * İkinci değer gidilecek adres (alan adı tamamlandıysa sitenin kökü).
 */
private fun satirIciTamamla(yazilan: String, liste: List<Oneri>): Pair<String, String>? {
    if (yazilan.length < 2 || yazilan.any { it.isWhitespace() } || yazilan.contains("://")) return null
    for (o in liste) {
        val tam = gorunenAdres(o.adres)
        val alan = tam.substringBefore('/')
        if (alan.length > yazilan.length && alan.startsWith(yazilan, true)) {
            val kok = runCatching { android.net.Uri.parse(o.adres) }.getOrNull()
                ?.let { u -> u.scheme?.let { "$it://${u.host}/" } } ?: "https://$alan/"
            return alan.substring(yazilan.length) to kok
        }
        if (tam.length > yazilan.length && tam.startsWith(yazilan, true)) return tam.substring(yazilan.length) to o.adres
    }
    return null
}

/** Tamamlanan kısım yazının ardında seçili gibi görünür; imleç ve düzenleme yalnız yazılan kısımda. */
private class TamamlamaGorunumu(val ek: String, val zemin: Color) : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val n = text.length
        val metin = androidx.compose.ui.text.buildAnnotatedString {
            append(text)
            pushStyle(androidx.compose.ui.text.SpanStyle(background = zemin)); append(ek); pop()
        }
        return androidx.compose.ui.text.input.TransformedText(metin, object : androidx.compose.ui.text.input.OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset
            override fun transformedToOriginal(offset: Int) = minOf(offset, n)
        })
    }
    override fun equals(other: Any?) = other is TamamlamaGorunumu && other.ek == ek && other.zemin == zemin
    override fun hashCode() = ek.hashCode() * 31 + zemin.hashCode()
}

/** Google arama önerileri (Chrome'un kullandığı uç). Hata ya da zaman aşımında null: eski öneriler kalır. */
private suspend fun aramaOnerileriGetir(sorgu: String): List<String>? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    if (sorgu.isEmpty() || sorgu.length > 120) return@withContext emptyList()
    runCatching {
        val dil = java.util.Locale.getDefault().language.ifBlank { "tr" }
        val baglanti = java.net.URL("https://suggestqueries.google.com/complete/search?client=firefox&ie=utf-8&oe=utf-8&hl=$dil&q=" +
            java.net.URLEncoder.encode(sorgu, "UTF-8")).openConnection() as java.net.HttpURLConnection
        baglanti.connectTimeout = 2500; baglanti.readTimeout = 2500; baglanti.useCaches = false
        try {
            val d = org.json.JSONArray(baglanti.inputStream.bufferedReader(Charsets.UTF_8).readText()).getJSONArray(1)
            (0 until d.length()).map { d.getString(it) }
        } finally { baglanti.disconnect() }
    }.onFailure { if (com.erkanoz.gezer.BuildConfig.DEBUG) android.util.Log.w("Gezer", "arama önerisi alınamadı", it) }.getOrNull()
}

/**
 * Adres önerileri: odak çalmayan liste. Çubuğun hangi yanında daha çok boşluk varsa
 * (alt tarafta klavye düşülerek) oraya açılır ve o boşluğa sığacak kadar uzar; fazlası
 * kaydırılır. Böylece liste klavyenin ya da çubuğun üstüne binmez.
 */
@Composable
private fun OneriListesi(liste: List<OneriSatiri>, sec: (OneriSatiri) -> Unit, doldur: (String) -> Unit,
                         kopyala: () -> Unit = {}, paylas: () -> Unit = {}) {
    val koyu = LocalPalet.current.koyu
    val yogunluk = androidx.compose.ui.platform.LocalDensity.current
    val klavye by androidx.compose.runtime.rememberUpdatedState(androidx.compose.foundation.layout.WindowInsets.ime.getBottom(yogunluk))
    var alan by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val ekranYuksekligi = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
    val konumlayici = remember {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize,
                                           layoutDirection: androidx.compose.ui.unit.LayoutDirection, popupContentSize: androidx.compose.ui.unit.IntSize,
            ): androidx.compose.ui.unit.IntOffset {
                val x = anchorBounds.left.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                val bosluk = 16
                val ustBos = anchorBounds.top - bosluk * 2
                // windowSize görünür alandır (klavye zaten düşülmüş); klavye yalnız pencere onu kapsıyorsa düşülür.
                val gorunurAlt = if (windowSize.height > ekranYuksekligi - klavye + bosluk) ekranYuksekligi - klavye else windowSize.height
                val altBos = gorunurAlt - anchorBounds.bottom - bosluk * 2
                val yukari = ustBos >= altBos
                val yeni = maxOf(if (yukari) ustBos else altBos, 120)
                if (yeni != alan) alan = yeni
                val y = if (yukari) (anchorBounds.top - popupContentSize.height - bosluk).coerceAtLeast(bosluk) else anchorBounds.bottom + bosluk
                return androidx.compose.ui.unit.IntOffset(x, y)
            }
        }
    }
    androidx.compose.ui.window.Popup(popupPositionProvider = konumlayici,
        properties = androidx.compose.ui.window.PopupProperties(focusable = false)) {
        CompositionLocalProvider(LocalPalet provides if (koyu) KoyuPalet else AcikPalet) {
            Column(
                Modifier.widthIn(min = 300.dp, max = 560.dp)
                    .heightIn(max = with(yogunluk) { if (alan == Int.MAX_VALUE) 2000.dp else alan.toDp() })
                    .cam(RoundedCornerShape(18.dp), Renk.Panel)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(vertical = 6.dp),
            ) {
                liste.forEach { o ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button) { sec(o) }
                            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val (ikon, ust, alt) = when (o) {
                            is OneriSatiri.Sayfa -> Triple(if (o.oneri.yerImi) Icons.Filled.Bookmark else Icons.Filled.History,
                                o.oneri.baslik.ifBlank { gorunenAdres(o.oneri.adres) }, gorunenAdres(o.oneri.adres))
                            is OneriSatiri.Arama -> Triple(Icons.Filled.Search, o.metin, null)
                            is OneriSatiri.BuSayfa -> Triple(Icons.Filled.Language, o.baslik.ifBlank { gorunenAdres(o.adres) }, gorunenAdres(o.adres))
                        }
                        Icon(ikon, null, tint = Renk.Soluk, modifier = Modifier.size(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text(ust, color = Renk.Yazi, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (alt != null) Text(alt, color = Renk.Soluk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        when (o) {
                            // Öneriyi çubuğa al, yazmaya devam et (Chrome'daki ok).
                            is OneriSatiri.Arama -> IkonDugme(Icons.Outlined.NorthWest, "Çubuğa al", { doldur(o.metin) }, boyut = 40.dp, renk = Renk.Soluk)
                            is OneriSatiri.BuSayfa -> {
                                IkonDugme(Icons.Outlined.ContentCopy, "Adresi kopyala", kopyala, boyut = 40.dp, renk = Renk.Soluk)
                                IkonDugme(Icons.Outlined.Share, "Paylaş", paylas, boyut = 40.dp, renk = Renk.Soluk)
                            }
                            else -> {}
                        }
                    }
                }
            }
        }
    }
}

/** Sekmenin WebView'i. Aynı WebView düzen değişince (katlama) yeni kaba taşınır, sayfa yeniden yüklenmez. */
@Composable
fun WebIcerik(e: MainActivity, sekme: Sekme, modifier: Modifier = Modifier) {
    key(sekme.id, sekme.kurulumNo) {
        val wv = remember { e.sekmeler.hazirla(sekme) }
        AndroidView(
            factory = { ctx -> FrameLayout(ctx) },
            modifier = modifier,
            update = { kap ->
                if (wv.parent !== kap) {
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    kap.removeAllViews()
                    kap.addView(wv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                }
            },
        )
    }
}

/** Bir sekmenin içeriği ve üstündeki çubuklar (şifre doldurma/kaydetme, UYAP dönüşü). */
@Composable
fun SayfaAlani(e: MainActivity, sekme: Sekme, modifier: Modifier = Modifier) {
    val baslangic = sekme.adres.isBlank() && sekme.webView == null
    // Yeni sekmede zemin yok: duvar kâğıdı (kökte ya da bölmede) görünsün.
    if (sekme.gizli && e.gizliKilitli) { GizliKilitEkrani(e, modifier); return }
    if (PdfAdres.mi(sekme.adres)) {
        androidx.compose.runtime.key(sekme.kurulumNo) { PdfIcerik(e, sekme, modifier) }
        return
    }
    Box(modifier.background(if (baslangic) Color.Transparent else Renk.Beyaz)) {
        if (baslangic) BaslangicSayfasi(e, sekme, Modifier.fillMaxSize())
        else WebIcerik(e, sekme, Modifier.fillMaxSize())
        // Sayfa açılamadı: WebView'in boş hata sayfası yerine nedeni ve "Yeniden dene".
        sekme.hata?.let { neden ->
            Column(Modifier.fillMaxSize().background(Renk.Beyaz).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Filled.CloudOff, null, tint = Renk.GriYazi, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(16.dp))
                Text("Sayfa açılamadı", color = Renk.Koyu, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(neden, color = Renk.GriYazi, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text(gorunenAdres(sekme.adres), color = Renk.GriYazi, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(20.dp))
                androidx.compose.material3.Button(onClick = { sekme.hata = null; sekme.webView?.reload() },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Renk.Koyu, contentColor = Color.White)) {
                    Text("Yeniden dene")
                }
                Spacer(Modifier.height(10.dp))
                Text("Ağ değişince (VPN açılıp kapanınca) kendiliğinden yeniden denenir.", color = Renk.GriYazi, fontSize = 12.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        // Aşağı çekip yenileme göstergesi: çekildikçe iner ve döner; dolunca bırakmak yeniler.
        if (!baslangic && sekme.cekis > 0f) {
            val c = sekme.cekis
            Box(Modifier.align(Alignment.TopCenter).offset { androidx.compose.ui.unit.IntOffset(0, (c.coerceAtMost(1f) * 96.dp.roundToPx()).toInt()) }
                .size(44.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(if (c >= 1f) Renk.Ilerleme else Color.White),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Refresh, "Bırakınca yenilenir", tint = if (c >= 1f) Color.White else Color(0xFF2F5BE8),
                    modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = c * 300f; alpha = (0.3f + c).coerceAtMost(1f) })
            }
        }
        if (!baslangic && sekme.ilerleme < 100) LinearProgressIndicator(
            progress = { sekme.ilerleme / 100f },
            modifier = Modifier.fillMaxWidth().height(3.dp).align(Alignment.TopCenter),
            color = Renk.Ilerleme, trackColor = Color.Transparent, drawStopIndicator = {},
        )
        sekme.doldurTeklifi?.let { DoldurCubugu(e, sekme, it, Modifier.align(Alignment.TopCenter)) }
        sekme.kayitBildirimi?.let { KayitBildirimiCubugu(e, sekme, it, Modifier.align(Alignment.TopCenter)) }
        if (sekme.bulAcik && !baslangic) BulCubugu(sekme, Modifier.align(Alignment.TopCenter))
        if (!baslangic && !sekme.gizli) {
            val not = e.app.koleksiyonlar.not(sekme.adres)
            if (sekme.notAcik) NotKarti(e, sekme, Modifier.align(Alignment.BottomCenter))
            else if (not != null && (not.metin.isNotBlank() || not.vurgular.isNotEmpty()) && sekme.okuma == null)
                NotRozeti(not.vurgular.size, not.metin.isNotBlank(), Modifier.align(Alignment.TopEnd)) { sekme.notAcik = true }
        }
        sekme.okuma?.let { OkumaEkrani(sekme, it, Modifier.fillMaxSize()) }
        sekme.uyapDonus?.let { UyapDonusKarti(e, sekme, it, Modifier.fillMaxSize()) }
    }
}

/** Sayfada bul: üstte ince çubuk; yazdıkça eşleşmeler boyanır, oklarla gezilir. */
@Composable
private fun BulCubugu(sekme: Sekme, modifier: Modifier) {
    val wv = sekme.webView
    var metin by remember(sekme.id) { mutableStateOf("") }
    val odak = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { odak.requestFocus() }
    fun kapat() { wv?.clearMatches(); sekme.bulAcik = false; sekme.bulSonuc = 0 to 0 }
    Row(
        modifier.padding(8.dp).widthIn(max = 560.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp))
            .background(Renk.Panel).border(1.dp, Renk.Cizgi, RoundedCornerShape(24.dp)).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = metin,
            onValueChange = { metin = it; if (it.isEmpty()) { wv?.clearMatches(); sekme.bulSonuc = 0 to 0 } else wv?.findAllAsync(it) },
            singleLine = true,
            textStyle = TextStyle(color = Renk.Yazi, fontSize = 15.sp),
            cursorBrush = SolidColor(Renk.Yazi),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { wv?.findNext(true) }),
            modifier = Modifier.weight(1f).focusRequester(odak).semantics { contentDescription = "Sayfada bul" },
            decorationBox = { ic -> Box(contentAlignment = Alignment.CenterStart) {
                if (metin.isEmpty()) Text("Sayfada bul", color = Renk.Soluk, fontSize = 15.sp)
                ic()
            } },
        )
        val (etkin, toplam) = sekme.bulSonuc
        if (metin.isNotEmpty()) Text(if (toplam == 0) "Yok" else "$etkin/$toplam", color = Renk.Soluk, fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 6.dp))
        IkonDugme(Icons.Filled.KeyboardArrowUp, "Önceki", { wv?.findNext(false) }, boyut = 40.dp, etkin = toplam > 0)
        IkonDugme(Icons.Filled.KeyboardArrowDown, "Sonraki", { wv?.findNext(true) }, boyut = 40.dp, etkin = toplam > 0)
        IkonDugme(Icons.Filled.Close, "Kapat", { kapat() }, boyut = 40.dp, renk = Renk.Soluk)
    }
}

/** Uygulamaya dönünce gizli sekmelerin üstünde: sayfa gösterilmez, kilit açılınca gelir. */
@Composable
private fun GizliKilitEkrani(e: MainActivity, modifier: Modifier) {
    Column(modifier.background(Color(0xFF121316)), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Icon(Icons.Filled.Lock, null, tint = Color.White, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(14.dp))
        Text("Gizli sekmeler kilitli", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(18.dp))
        Button(onClick = { e.kimlikDogrula("Gizli sekmeleri aç") { e.gizliKilitli = false } },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)) { Text("Kilidi aç") }
        TextButton(onClick = { e.sekmeler.gizlileriKapat() }) { Text("Gizli sekmeleri kapat", color = Color.White.copy(alpha = 0.7f)) }
    }
}

/** Sayfanın sağ üstünde küçük rozet: bu sayfaya not ya da vurgu eklenmiş. */
@Composable
private fun NotRozeti(vurgu: Int, notVar: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.padding(10.dp).clip(RoundedCornerShape(50)).background(Color(0xFFFFE36E)).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Filled.EditNote, null, tint = Color(0xFF16191E), modifier = Modifier.size(16.dp))
        Text(listOfNotNull(if (notVar) "Not" else null, if (vurgu > 0) "$vurgu vurgu" else null).joinToString(" · "),
            color = Color(0xFF16191E), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Sayfa notu: altta açılan kart. Yazılan her şey hemen kaydedilir. */
@Composable
private fun NotKarti(e: MainActivity, sekme: Sekme, modifier: Modifier) {
    val k = e.app.koleksiyonlar
    val adres = sekme.webView?.url ?: sekme.adres
    val not = k.not(adres)
    var metin by remember(adres) { mutableStateOf(not?.metin.orEmpty()) }
    val odak = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (metin.isEmpty()) runCatching { odak.requestFocus() } }
    Column(
        modifier.padding(start = 10.dp, end = 10.dp, bottom = 74.dp).widthIn(max = 560.dp).fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)).background(Renk.Panel).border(1.dp, Renk.Cizgi, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sayfa notu", color = Renk.Yazi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            IkonDugme(Icons.Filled.Close, "Kapat", { sekme.notAcik = false }, boyut = 36.dp, renk = Renk.Soluk)
        }
        not?.vurgular?.takeLast(3)?.forEach { v ->
            Text("“$v”", color = Renk.Soluk, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFFFFE36E).copy(alpha = 0.18f)).padding(8.dp))
        }
        BasicTextField(
            value = metin,
            onValueChange = { metin = it; k.notYaz(adres, sekme.gorunenBaslik, it) },
            textStyle = TextStyle(color = Renk.Yazi, fontSize = 15.sp),
            cursorBrush = SolidColor(Renk.Yazi),
            modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(12.dp)).background(Renk.Panel2).padding(10.dp)
                .focusRequester(odak).semantics { contentDescription = "Not" },
            decorationBox = { ic -> Box { if (metin.isEmpty()) Text("Bu sayfa için not yaz…", color = Renk.Soluk, fontSize = 15.sp); ic() } },
        )
        Text("Notlar ve vurgular yalnız bu telefonda saklanır; Koleksiyonlar ekranında hepsi bir arada.", color = Renk.Soluk, fontSize = 11.sp)
    }
}

@Composable
private fun DoldurCubugu(e: MainActivity, sekme: Sekme, t: DoldurTeklifi, modifier: Modifier) {
    var sira by remember(t) { mutableIntStateOf(0) }
    val kayit = t.kayitlar[sira % t.kayitlar.size]
    Row(
        modifier.padding(8.dp).widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Renk.Murekkep.copy(alpha = 0.96f)).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Key, null, tint = Renk.Yazi, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text("Kayıtlı giriş", color = Renk.Soluk, fontSize = 12.sp)
            Text(kayit.kullanici.ifBlank { "(kullanıcı adı yok)" }, color = Renk.Yazi, fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (t.kayitlar.size > 1) TextButton(onClick = { sira++ }) { Text("Başka", color = Renk.Soluk) }
        Button(onClick = { e.motor.doldur(sekme, kayit) }, colors = ButtonDefaults.buttonColors(containerColor = Renk.Yazi, contentColor = Renk.Murekkep)) { Text("Doldur") }
        IkonDugme(Icons.Filled.Close, "Kapat", { sekme.doldurTeklifi = null }, boyut = 40.dp, renk = Renk.Soluk)
    }
}

/** Sessiz kayıttan sonra birkaç saniye görünen ince bildirim. */
@Composable
private fun KayitBildirimiCubugu(e: MainActivity, sekme: Sekme, b: KayitBildirimi, modifier: Modifier) {
    androidx.compose.runtime.LaunchedEffect(b) {
        kotlinx.coroutines.delay(7000)
        if (sekme.kayitBildirimi === b) sekme.kayitBildirimi = null
    }
    Row(
        modifier.padding(8.dp).widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1C1C1F).copy(alpha = 0.94f)).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Filled.Key, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            Text(if (b.onceki != null) "Şifre güncellendi" else "Şifre kaydedildi", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("${alanAdi(b.koken)} · ${b.kullanici.ifBlank { "kullanıcı adı yok" }}", color = Color.White.copy(alpha = 0.7f),
                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TextButton(onClick = { e.motor.kaydiGeriAl(sekme, asla = false) }) { Text("Geri al", color = Color.White) }
        TextButton(onClick = { e.motor.kaydiGeriAl(sekme, asla = true) }) { Text("Asla", color = Color.White.copy(alpha = 0.7f)) }
    }
}

@Composable
private fun UyapDonusKarti(e: MainActivity, sekme: Sekme, d: UyapDonus, modifier: Modifier) {
    Box(modifier.background(Renk.Zemin).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(20.dp).widthIn(max = 440.dp).clip(RoundedCornerShape(22.dp)).background(Renk.Beyaz).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val (ikon, renk) = when (d.tur) {
                UyapDonus.Tur.TAMAM -> Icons.Filled.CheckCircle to Color(0xFF157A52)
                UyapDonus.Tur.HATA -> Icons.Filled.ErrorOutline to Renk.Kirmizi
                UyapDonus.Tur.UYARI -> Icons.Filled.WarningAmber to Color(0xFFA4470F)
            }
            Icon(ikon, null, tint = renk, modifier = Modifier.size(40.dp))
            Text(d.baslik, color = Renk.Koyu, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(d.metin, color = Renk.GriYazi, fontSize = 15.sp)
            d.yedekAdres?.let { adres ->
                Button(onClick = { e.motor.kopyala(adres, hassas = true); e.bildir("Dönüş adresi kopyalandı.") },
                    colors = ButtonDefaults.buttonColors(containerColor = Renk.Vurgu), modifier = Modifier.fillMaxWidth()) {
                    Text("Dönüş adresini kopyala")
                }
            }
            OutlinedButton(onClick = { e.sekmeler.kapat(sekme) }, modifier = Modifier.fillMaxWidth()) {
                Text("Sekmeyi kapat", color = Renk.Koyu)
            }
        }
    }
}

/** Menüdeki simge + yazı kutucuğu (dört yan yana). */
@Composable
private fun Kutucuk(ikon: ImageVector, metin: String, etkin: Boolean = true, secili: Boolean = false, onClick: () -> Unit) {
    // Yumuşak yuvarlak zemin üstünde ince çizgili simge; seçiliyse zemin dolu, simge ters renk.
    val p = LocalPalet.current
    val renk = if (etkin) Renk.Yazi else Renk.Pasif.copy(alpha = 0.55f)
    Column(
        Modifier.width(76.dp).clip(RoundedCornerShape(14.dp))
            .clickable(enabled = etkin, role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                .background(if (secili) p.yazi else p.panel2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(ikon, null, tint = if (secili) p.panel else renk, modifier = Modifier.size(21.dp))
        }
        Text(metin, color = if (etkin) Renk.Yazi.copy(alpha = 0.85f) else renk, fontSize = 11.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

/**
 * ⋮ menüsü: kısa tutulur. Üstte simge şeridi, altında dörderli kutucuklar.
 * Sayfa işleri yalnız bir sayfa açıkken görünür; nadir işler (tam ekran,
 * yan yana) duruma göre tek satırda.
 */
@Composable
fun MenuDugmesi(e: MainActivity, ui: ArayuzDurumu, boyut: Dp = 44.dp, zemin: Color = Color.Transparent) {
    var acik by remember { mutableStateOf(false) }
    var yaziAcik by remember { mutableStateOf(false) }
    val s = e.sekmeler.odakta
    val adres = s?.adres.orEmpty()
    val sayfa = adres.startsWith("http") && s?.webView != null
    val suren = e.app.indirmeler.surenSayisi
    Box {
        IkonDugme(Icons.Filled.MoreVert, "Menü", { acik = true; yaziAcik = false }, boyut = boyut, zemin = zemin, rozet = suren > 0)
        // Çubuk cam/koyu takımdayken (duvar kâğıdı, gizli sekme) menü zemini de ona uysun:
        // yoksa açık tema zemininde beyaz yazı kalır, menü boş görünür.
        GezerTema(LocalPalet.current.koyu) {
        CamMenu(expanded = acik, onDismissRequest = { acik = false }, shape = RoundedCornerShape(20.dp)) {
            fun kapat(eylem: () -> Unit): () -> Unit = { acik = false; eylem() }
            @Composable
            fun satir(icerik: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) =
                Row(Modifier.padding(horizontal = 6.dp), content = icerik)

            // Simge şeridi
            Row(Modifier.padding(horizontal = 8.dp).width(300.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                IkonDugme(Icons.AutoMirrored.Outlined.ArrowForward, "İleri", kapat { s?.webView?.goForward() }, etkin = s?.ileriGidebilir == true)
                IkonDugme(Icons.Outlined.Refresh, "Yenile", kapat { s?.webView?.reload() }, etkin = sayfa)
                val kayitli = e.app.yerImleri.kayitli(adres)
                IkonDugme(if (kayitli) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, if (kayitli) "Yer iminden çıkar" else "Yer imi ekle",
                    kapat { if (kayitli) e.app.yerImleri.cikar(adres) else e.app.yerImleri.ekle(s?.gorunenBaslik.orEmpty(), adres) }, etkin = sayfa)
                IkonDugme(Icons.Outlined.Search, "Sayfada bul", kapat { s?.bulAcik = true }, etkin = sayfa)
                IkonDugme(Icons.Outlined.Share, "Paylaş", kapat { e.paylas(adres, s?.gorunenBaslik.orEmpty()) }, etkin = sayfa)
            }
            androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 4.dp), color = Renk.Cizgi)
            satir {
                Kutucuk(Icons.Outlined.Add, "Yeni sekme", onClick = kapat { e.sekmeler.yeni() })
                Kutucuk(Icons.Outlined.VisibilityOff, "Gizli sekme", onClick = kapat { e.sekmeler.yeni(gizli = true) })
                Kutucuk(Icons.Outlined.History, "Geçmiş", onClick = kapat { ui.panel = Panel.GECMIS })
                Kutucuk(Icons.Outlined.Download, if (suren > 0) "İndirme ($suren)" else "İndirmeler", onClick = kapat { ui.panel = Panel.INDIRMELER })
            }
            satir {
                Kutucuk(Icons.Outlined.Bookmarks, "Yer imleri", onClick = kapat { ui.panel = Panel.YERIMLERI })
                Kutucuk(Icons.Outlined.CollectionsBookmark, "Koleksiyon", onClick = kapat { ui.koleksiyonaEkle = null; ui.panel = Panel.KOLEKSIYONLAR })
                Kutucuk(Icons.Outlined.Key, "Şifreler", onClick = kapat { ui.panel = Panel.KASA })
                Kutucuk(Icons.Outlined.Settings, "Ayarlar", onClick = kapat { ui.panel = Panel.GORUNUM })
            }
            if (sayfa && s != null) {
                androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 4.dp), color = Renk.Cizgi)
                satir {
                    Kutucuk(Icons.AutoMirrored.Outlined.MenuBook, "Okuma", secili = s.okuma != null, onClick = kapat { e.motor.okumaModu(s) })
                    Kutucuk(Icons.Outlined.Translate, "Çevir", onClick = kapat { e.motor.cevir(s) })
                    Kutucuk(Icons.Outlined.FormatSize, "Yazı %${e.app.ayarlar.yaziBoyutu(s.alan)}", secili = yaziAcik, onClick = { yaziAcik = !yaziAcik })
                    EngelKutucugu(e, s)
                }
                if (yaziAcik) YaziBoyutuSatiri(e, s)
                satir {
                    Kutucuk(Icons.Outlined.EditNote, "Not", onClick = kapat { s.notAcik = true })
                    Kutucuk(Icons.Outlined.LibraryAdd, "Koleksiyona", onClick = kapat { ui.koleksiyonaEkle = s; ui.panel = Panel.KOLEKSIYONLAR })
                    Kutucuk(Icons.Outlined.Screenshot, "Görüntü", onClick = kapat { e.motor.ekranGoruntusu(s) })
                    Kutucuk(Icons.Outlined.Print, "PDF", onClick = kapat { e.yazdir(s) })
                }
                satir {
                    // Sabit bölme: bu sayfa yerinde kalır, bağlantılar karşı bölmede açılır.
                    Kutucuk(Icons.Outlined.PushPin, if (s.sabit) "Sabit" else "Sabitle", secili = s.sabit, onClick = kapat {
                        s.sabit = !s.sabit
                        e.sekmeler.kaydet()
                        e.bildir(if (s.sabit) "Sabitlendi: bu sayfadaki bağlantılar yan bölmede açılacak." else "Sabitleme kaldırıldı.")
                    })
                    Kutucuk(Icons.Outlined.SpaceDashboard, "Çalışma alanı", onClick = kapat { ui.yerlesim = true })
                    Kutucuk(Icons.Outlined.FormatQuote, "Alıntılar", onClick = kapat { ui.panel = Panel.ALINTILAR })
                    if (e.app.esitleme.bagli) Kutucuk(Icons.Outlined.Devices, "Cihazda aç",
                        onClick = kapat { ui.cihazaGonder = adres to s.gorunenBaslik })
                }
                satir {
                    Kutucuk(Icons.Outlined.OfflinePin, "Çevrimdışı", onClick = kapat { e.motor.cevrimdisiKaydet(s) })
                    Kutucuk(Icons.Outlined.QrCode2, "QR kod", onClick = kapat { ui.qr = s.adres })
                    Kutucuk(Icons.Outlined.Computer, "Masaüstü", secili = s.masaustu, onClick = kapat { e.motor.masaustuDegistir(s) })
                    Kutucuk(Icons.Outlined.Mic, "Sesle ara", onClick = kapat { e.sesliAra() })
                }
            }
            androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 4.dp), color = Renk.Cizgi)
            satir {
                val tamEkranda = e.app.ayarlar.durumGizle
                Kutucuk(if (tamEkranda) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                    if (tamEkranda) "Tam ekr. çık" else "Tam ekran", secili = tamEkranda,
                    onClick = kapat {
                        e.app.ayarlar.durumGizleSec(!tamEkranda)
                    })
                if (e.genisEkran) Kutucuk(Icons.Outlined.VerticalSplit, "Yerleşim", secili = e.sekmeler.bolunmus,
                    onClick = kapat { ui.yerlesim = true })
                if (e.genisEkran && e.sekmeler.bolunmus) Kutucuk(Icons.Outlined.SwapHoriz, "Yer değiştir", onClick = kapat { e.sekmeler.bolmeleriDegistir() })
                else if (e.sekmeler.kapananlar.isNotEmpty()) Kutucuk(Icons.Outlined.Restore, "Geri aç", onClick = kapat { e.sekmeler.geriAc() })
                if (sayfa && s != null) Kutucuk(Icons.Outlined.AddToHomeScreen, "Uygulama yap", onClick = kapat { e.uygulamaYap(s) })
                if (!sayfa) Kutucuk(Icons.Outlined.FormatQuote, "Alıntılar", onClick = kapat { ui.panel = Panel.ALINTILAR })
            }
        }
        }
    }
}

/** Menüde: engelleyici bu sitede açık mı, kaç istek kesildi. Dokununca bu site için açar/kapatır. */
@Composable
private fun EngelKutucugu(e: MainActivity, s: Sekme) {
    val a = e.app.ayarlar
    val alan = s.alan
    var acik by remember(alan) { mutableStateOf(!a.engelIstisna(alan)) }
    if (!a.engelle) { Kutucuk(Icons.Outlined.Shield, "Engel kapalı", etkin = false) {}; return }
    Kutucuk(Icons.Outlined.Shield, if (acik) "Engel ${s.engellenen}" else "Engel kapalı", secili = acik) {
        acik = !acik
        a.engelIstisnaSec(alan, !acik)
        e.motor.engelleyiciGuncelle(s)
        s.webView?.reload()
    }
}

/** Menüde: bu sitenin yazı boyutu (site başına hatırlanır). */
@Composable
private fun YaziBoyutuSatiri(e: MainActivity, s: Sekme) {
    val alan = s.alan
    var yuzde by remember(alan) { mutableIntStateOf(e.app.ayarlar.yaziBoyutu(alan)) }
    Row(Modifier.padding(start = 16.dp, end = 8.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.FormatSize, null, tint = Renk.Soluk, modifier = Modifier.size(20.dp))
        Text("Yazı boyutu", color = Renk.Yazi, fontSize = 14.sp, modifier = Modifier.padding(start = 12.dp).weight(1f))
        IkonDugme(Icons.Filled.Remove, "Küçült", { yuzde = (yuzde - 10).coerceAtLeast(50); e.motor.yaziBoyutu(s, yuzde) }, boyut = 36.dp)
        Text("%$yuzde", color = Renk.Yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(44.dp).clickable { yuzde = 100; e.motor.yaziBoyutu(s, 100) },
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        IkonDugme(Icons.Filled.Add, "Büyüt", { yuzde = (yuzde + 10).coerceAtMost(250); e.motor.yaziBoyutu(s, yuzde) }, boyut = 36.dp)
    }
}

/** Geri / ileri / yeni sekme / indirmeler — üç düzende ortak. */
@Composable
fun GeriDugmesi(e: MainActivity, boyut: Dp = 48.dp, zemin: Color = Color.Transparent) {
    val s = e.sekmeler.odakta
    IkonDugme(Icons.AutoMirrored.Filled.ArrowBack, "Geri", e::tarayicidaGeri, boyut = boyut, zemin = zemin,
        etkin = s != null && !s.baslangicSayfasi)
}

@Composable
fun IleriDugmesi(e: MainActivity, boyut: Dp = 48.dp, zemin: Color = Color.Transparent) {
    val s = e.sekmeler.odakta
    IkonDugme(Icons.AutoMirrored.Filled.ArrowForward, "İleri", { s?.webView?.goForward() }, boyut = boyut, zemin = zemin,
        etkin = s?.ileriGidebilir == true)
}

@Composable
fun IndirmeDugmesi(e: MainActivity, ui: ArayuzDurumu, boyut: Dp = 48.dp) {
    IkonDugme(Icons.Filled.Download, "İndirmeler", { ui.panel = Panel.INDIRMELER }, boyut = boyut,
        rozet = e.app.indirmeler.surenSayisi > 0)
}


/** Sayfanın QR kodu: başka telefonla okutup aynı sayfayı açmak için. */
@Composable
fun QrPenceresi(e: MainActivity, adres: String, kapat: () -> Unit) {
    val resim = remember(adres) {
        runCatching {
            val m = com.google.zxing.qrcode.QRCodeWriter().encode(adres, com.google.zxing.BarcodeFormat.QR_CODE, 600, 600,
                mapOf(com.google.zxing.EncodeHintType.MARGIN to 1))
            val b = android.graphics.Bitmap.createBitmap(m.width, m.height, android.graphics.Bitmap.Config.ARGB_8888)
            for (x in 0 until m.width) for (y in 0 until m.height) b.setPixel(x, y, if (m[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            b.asImageBitmap()
        }.getOrNull()
    }
    GezerUyariPenceresi(
        onDismissRequest = kapat,
        title = { Text("Sayfanın QR kodu") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (resim != null) androidx.compose.foundation.Image(resim, "QR kod", Modifier.size(240.dp).clip(RoundedCornerShape(12.dp)),
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.None)
                else Text("Adres QR koda sığmadı.", color = Renk.Soluk)
                Text(gorunenAdres(adres), color = Renk.Soluk, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = kapat) { Text("Kapat") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { e.paylas(adres, ""); kapat() }) { Text("Bağlantıyı paylaş") } },
    )
}
