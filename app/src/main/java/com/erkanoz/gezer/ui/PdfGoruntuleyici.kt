package com.erkanoz.gezer.ui

import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.sekme.Sekme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Gezer'in PDF görüntüleyicisi: İndirmeler'deki PDF bir sekmede (yan bölmede de) açılır.
 * Sekme adresi `gezer-pdf:<dosya adı>` (yalnız İndirmeler klasöründeki dosyalar).
 * Çizim Android'in PdfRenderer'ıyla; Android 15+'ta metin arama ve sayfa metninden alıntı.
 */
object PdfAdres {
    const val ON = "gezer-pdf:"

    fun mi(adres: String) = adres.startsWith(ON)

    fun adres(dosyaAdi: String, sayfa: Int = 0) = ON + android.net.Uri.encode(dosyaAdi) + if (sayfa > 0) "#sayfa=${sayfa + 1}" else ""

    /** Adresin gösterdiği dosya (İndirmeler klasörünün içinde ve var olan) ya da null. */
    fun dosya(klasor: File, adres: String): File? {
        if (!mi(adres)) return null
        val ad = android.net.Uri.decode(adres.removePrefix(ON).substringBefore('#'))
        return runCatching {
            val k = klasor.canonicalFile
            File(k, ad).canonicalFile.takeIf { it.parentFile == k && it.isFile }
        }.getOrNull()
    }

    /** `#sayfa=N` (1'den) → 0'dan sayfa sırası. */
    fun sayfa(adres: String): Int = adres.substringAfter("#sayfa=", "").toIntOrNull()?.minus(1)?.coerceAtLeast(0) ?: 0

    fun ad(adres: String) = android.net.Uri.decode(adres.removePrefix(ON).substringBefore('#'))
}

/** Açık bir PDF: sayfa çizimi, metin ve arama. PdfRenderer iş parçacığı güvenli değil: hepsi kilitle. */
private class PdfBelge(dosya: File) {
    private val fd = ParcelFileDescriptor.open(dosya, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(fd)
    private val kilit = Mutex()
    val sayfaSayisi = renderer.pageCount
    /** Sayfa en/boy oranları (genişlik/yükseklik), açılışta bir kez okunur. */
    val oranlar: FloatArray = FloatArray(sayfaSayisi) { i -> renderer.openPage(i).use { it.width.toFloat() / it.height.coerceAtLeast(1) } }
    private val onbellek = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    val metinVar = Build.VERSION.SDK_INT >= 35

    suspend fun ciz(i: Int, genislik: Int): Bitmap? = withContext(Dispatchers.IO) {
        val anahtar = "$i:$genislik"
        onbellek.get(anahtar)?.let { return@withContext it }
        kilit.withLock {
            runCatching {
                renderer.openPage(i).use { p ->
                    val g = genislik.coerceIn(200, 2000)
                    val y = (g / (p.width.toFloat() / p.height)).toInt().coerceAtLeast(1)
                    val b = Bitmap.createBitmap(g, y, Bitmap.Config.ARGB_8888)
                    b.eraseColor(AColor.WHITE)
                    p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    onbellek.put(anahtar, b)
                    b
                }
            }.getOrNull()
        }
    }

    /** Sayfanın düz metni (Android 15+). */
    suspend fun metin(i: Int): String = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 35) return@withContext ""
        kilit.withLock {
            runCatching { renderer.openPage(i).use { p -> p.textContents.joinToString("\n") { it.text } } }.getOrDefault("")
        }
    }

    /** Bütün belgede arama: (sayfa, sayfa koordinatında kutular). Android 15+. */
    suspend fun ara(soz: String): List<Pair<Int, List<RectF>>> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 35 || soz.isBlank()) return@withContext emptyList()
        val sonuc = mutableListOf<Pair<Int, List<RectF>>>()
        kilit.withLock {
            for (i in 0 until sayfaSayisi) runCatching {
                renderer.openPage(i).use { p ->
                    val g = p.width.toFloat(); val y = p.height.toFloat()
                    // Kutular sayfa noktalarında: 0..1 oranına çevrilir (çizim boyutundan bağımsız).
                    p.searchText(soz).forEach { m -> sonuc += i to m.bounds.map { r -> RectF(r.left / g, r.top / y, r.right / g, r.bottom / y) } }
                }
            }
        }
        sonuc
    }

    fun kapat() { runCatching { renderer.close() }; runCatching { fd.close() } }
}

@Composable
fun PdfIcerik(e: MainActivity, sekme: Sekme, modifier: Modifier = Modifier) {
    val dosya = remember(sekme.adres) { PdfAdres.dosya(e.app.indirmeler.klasor, sekme.adres) }
    val belge by produceState<Result<PdfBelge>?>(null, dosya) {
        value = if (dosya == null) Result.failure(IllegalStateException("Dosya bulunamadı"))
        else withContext(Dispatchers.IO) { runCatching { PdfBelge(dosya) } }
    }
    // Kapatılacak olan BU etkinin belgesi (değer yakalanır; yoksa yeni açılan kapanırdı).
    val acik = belge
    DisposableEffect(acik) { onDispose { acik?.getOrNull()?.kapat() } }
    LaunchedEffect(dosya) { dosya?.let { sekme.baslik = it.name } }
    Box(modifier.background(Color(0xFF3A3B3F))) {
        val b = belge
        when {
            b == null -> Text("Açılıyor…", color = Color.White, modifier = Modifier.align(Alignment.Center))
            b.isFailure -> Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("PDF açılamadı", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(if (b.exceptionOrNull() is SecurityException) "Belge parola korumalı." else "Dosya bozuk ya da silinmiş olabilir.",
                    color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                if (dosya != null) Text("Başka uygulamada aç", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.15f))
                        .clickable { e.app.indirmeler.liste.firstOrNull { e.app.indirmeler.dosya(it) == dosya }?.let { e.disariAc(e.app.indirmeler.acmaNiyeti(it)) } }
                        .padding(horizontal = 18.dp, vertical = 10.dp))
            }
            else -> PdfSayfalari(e, sekme, b.getOrThrow(), dosya!!)
        }
    }
}

@Composable
private fun PdfSayfalari(e: MainActivity, sekme: Sekme, belge: PdfBelge, dosya: File) {
    val liste = rememberLazyListState(initialFirstVisibleItemIndex = PdfAdres.sayfa(sekme.adres).coerceIn(0, (belge.sayfaSayisi - 1).coerceAtLeast(0)))
    val kapsam = rememberCoroutineScope()
    var olcek by remember { mutableFloatStateOf(1f) }
    var kayX by remember { mutableFloatStateOf(0f) }
    var araAcik by remember { mutableStateOf(false) }
    var soz by remember { mutableStateOf("") }
    var sonuclar by remember { mutableStateOf<List<Pair<Int, List<RectF>>>>(emptyList()) }
    var sira by remember { mutableStateOf(0) }
    var metinSayfasi by remember { mutableStateOf<Int?>(null) }
    // Sayfa adresi (alıntı ve geri yükleme için): görünen sayfa.
    LaunchedEffect(liste.firstVisibleItemIndex) {
        sekme.adres = PdfAdres.adres(dosya.name, liste.firstVisibleItemIndex)
    }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val genislikPx = constraints.maxWidth
        val yog = LocalDensity.current
        // İki parmak: yakınlaştır/kaydır. Tek parmak dikey kaydırma listeye kalır; yakınken yatay kaydırma bizde.
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val olay = awaitPointerEvent()
                            val parmak = olay.changes.count { it.pressed }
                            if (parmak >= 2) {
                                olcek = (olcek * olay.calculateZoom()).coerceIn(1f, 4f)
                                kayX += olay.calculatePan().x
                                olay.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else if (olcek > 1f) {
                                val p = olay.calculatePan()
                                if (kotlin.math.abs(p.x) > kotlin.math.abs(p.y)) { kayX += p.x; olay.changes.forEach { it.consume() } }
                            }
                            val sinir = genislikPx * (olcek - 1f) / 2f
                            kayX = kayX.coerceIn(-sinir, sinir)
                        } while (olay.changes.any { it.pressed })
                    }
                }
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { olcek = if (olcek > 1.2f) 1f else 2f; kayX = 0f }) }
                .graphicsLayer { scaleX = olcek; scaleY = olcek; translationX = kayX; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f) },
        ) {
            LazyColumn(state = liste, contentPadding = PaddingValues(top = 64.dp, bottom = 96.dp, start = 8.dp, end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(belge.sayfaSayisi) { i ->
                    // Yakınlaşınca daha keskin çizim (en çok 2× genişlik).
                    val cizim = (genislikPx * olcek.coerceAtMost(2f)).toInt()
                    val bmp by produceState<Bitmap?>(null, i, cizim) { value = belge.ciz(i, cizim) }
                    val vurgular = sonuclar.filter { it.first == i }
                    Box(Modifier.fillMaxWidth().aspectRatio(belge.oranlar[i].coerceIn(0.2f, 5f)).background(Color.White)) {
                        bmp?.let { Image(it.asImageBitmap(), "Sayfa ${i + 1}", Modifier.fillMaxSize()) }
                        if (vurgular.isNotEmpty()) Canvas(Modifier.fillMaxSize()) {
                            vurgular.forEachIndexed { j, (_, kutular) ->
                                val etkin = sonuclar.indexOf(vurgular[j]) == sira
                                kutular.forEach { r ->
                                    drawRect(if (etkin) Color(0x99FF9800) else Color(0x66FFEB3B),
                                        Offset(r.left * size.width, r.top * size.height),
                                        Size((r.right - r.left) * size.width, (r.bottom - r.top) * size.height))
                                }
                            }
                        }
                    }
                }
            }
        }
        // Üst araç çubuğu: sayfa no · ara · sayfa metni (alıntı) · başka uygulamada aç.
        Row(
            Modifier.align(Alignment.TopCenter).padding(10.dp).clip(RoundedCornerShape(50)).background(Color(0xE6202124))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${liste.firstVisibleItemIndex + 1} / ${belge.sayfaSayisi}", color = Color.White, fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 10.dp))
            if (araAcik) {
                val odak = remember { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(Unit) { odak.requestFocus() }
                BasicTextField(soz, { soz = it }, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = {
                        kapsam.launch {
                            sonuclar = belge.ara(soz); sira = 0
                            if (sonuclar.isEmpty()) e.bildir("Bulunamadı") else liste.animateScrollToItem(sonuclar[0].first)
                        }
                    }),
                    modifier = Modifier.width(150.dp).padding(horizontal = 6.dp).focusRequester(odak),
                    decorationBox = { ic -> Box { if (soz.isEmpty()) Text("Belgede ara", color = Color.White.copy(alpha = 0.5f), fontSize = 14.sp); ic() } })
                if (sonuclar.isNotEmpty()) {
                    Text("${sira + 1}/${sonuclar.size}", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                    PdfDugme(Icons.Filled.KeyboardArrowUp, "Önceki") {
                        sira = (sira - 1 + sonuclar.size) % sonuclar.size; kapsam.launch { liste.animateScrollToItem(sonuclar[sira].first) }
                    }
                    PdfDugme(Icons.Filled.KeyboardArrowDown, "Sonraki") {
                        sira = (sira + 1) % sonuclar.size; kapsam.launch { liste.animateScrollToItem(sonuclar[sira].first) }
                    }
                }
                PdfDugme(Icons.Filled.Close, "Aramayı kapat") { araAcik = false; soz = ""; sonuclar = emptyList() }
            } else {
                if (belge.metinVar) PdfDugme(Icons.Filled.Search, "Belgede ara") { araAcik = true }
                if (belge.metinVar) PdfDugme(Icons.Filled.FormatQuote, "Sayfa metni: seç ve alıntıla") { metinSayfasi = liste.firstVisibleItemIndex }
                PdfDugme(Icons.Filled.OpenInNew, "Başka uygulamada aç") {
                    e.app.indirmeler.liste.firstOrNull { e.app.indirmeler.dosya(it) == dosya }?.let { e.disariAc(e.app.indirmeler.acmaNiyeti(it)) }
                }
            }
        }
    }
    metinSayfasi?.let { i -> SayfaMetni(e, belge, dosya, i) { metinSayfasi = null } }
}

@Composable
private fun PdfDugme(ikon: androidx.compose.ui.graphics.vector.ImageVector, ad: String, tikla: () -> Unit) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(50)).clickable(onClick = tikla), contentAlignment = Alignment.Center) {
        Icon(ikon, ad, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/** Sayfanın metni: seç, "Alıntıla" (dosya adı + sayfa no ile) ya da kopyala. */
@Composable
private fun SayfaMetni(e: MainActivity, belge: PdfBelge, dosya: File, sayfa: Int, kapat: () -> Unit) {
    val metin by produceState<String?>(null, sayfa) { value = belge.metin(sayfa) }
    var deger by remember(metin) { mutableStateOf(TextFieldValue(metin.orEmpty())) }
    UstKatman(kapat, bulanik = true) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)).clickable(interactionSource = null, indication = null, onClick = kapat),
            contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth(0.92f).heightIn(max = 640.dp).clip(RoundedCornerShape(24.dp)).background(Renk.Panel)
                    .clickable(interactionSource = null, indication = null) {}.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.TextSnippet, null, tint = Renk.Soluk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${dosya.name} · s. ${sayfa + 1}", color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
                Text("Alıntılamak istediğin bölümü seç.", color = Renk.Soluk, fontSize = 12.sp)
                when {
                    metin == null -> Text("Okunuyor…", color = Renk.Soluk)
                    metin!!.isBlank() -> Text("Bu sayfada seçilebilir metin yok (taranmış belge olabilir).", color = Renk.Soluk)
                    else -> BasicTextField(deger, { deger = it.copy(text = deger.text) }, readOnly = true,
                        textStyle = TextStyle(color = Renk.Yazi, fontSize = 15.sp, lineHeight = 22.sp),
                        modifier = Modifier.weight(1f, fill = false).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Renk.Panel2)
                            .verticalScroll(rememberScrollState()).padding(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    val secili = deger.selection.let { s -> if (s.collapsed) "" else deger.text.substring(s.min, s.max) }.trim()
                    Spacer(Modifier.weight(1f))
                    Text("Kopyala", color = Renk.Yazi, fontSize = 15.sp, modifier = Modifier.clip(RoundedCornerShape(50))
                        .clickable { e.motor.kopyala(secili.ifBlank { deger.text }); e.bildir("Kopyalandı") }.padding(horizontal = 14.dp, vertical = 10.dp))
                    Text(if (secili.isBlank()) "Sayfayı alıntıla" else "Alıntıla", color = Renk.Murekkep, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Renk.Yazi).clickable {
                            val m = secili.ifBlank { deger.text }
                            if (m.isNotBlank()) {
                                e.app.koleksiyonlar.alintiEkle(PdfAdres.adres(dosya.name, sayfa), "${dosya.name}, s. ${sayfa + 1}", m, metneBaglanti = false)
                                e.bildir("Alıntılandı · Koleksiyonlar › Alıntılar")
                                kapat()
                            }
                        }.padding(horizontal = 16.dp, vertical = 10.dp))
                }
            }
        }
    }
}
