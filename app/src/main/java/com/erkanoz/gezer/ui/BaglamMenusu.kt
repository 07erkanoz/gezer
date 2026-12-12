package com.erkanoz.gezer.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkanoz.gezer.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Uzun basma menüsünde bir seçenek. `hizli`: üstteki simgeli sırada. */
class BaglamEylemi(val ad: String, val ikon: ImageVector, val hizli: Boolean = false, val eylem: () -> Unit)

/**
 * Uzun basma isteği: neye basıldı, başlık ve parmağın ekrandaki yeri.
 * `gorsel`: önizleme için görsel adresi (http/data), yoksa site simgesi.
 */
class BaglamIstegi(
    val baslik: String,
    val altBaslik: String,
    val simgeAdresi: String?,
    val gorsel: String?,
    val eylemler: List<BaglamEylemi>,
    val x: Float,
    val y: Float,
    val sekme: com.erkanoz.gezer.sekme.Sekme,
)

/**
 * Uzun basma menüsü: parmağın yanında açılan kart.
 *  - Üstte önizleme (görselin küçüğü ya da site simgesi + başlık + adres).
 *  - Altında en sık işler simgeli bir sırada, geri kalanı liste.
 *  - Parmağı kaldırmadan bir seçeneğe kaydırıp bırakmak da seçer.
 */
@Composable
fun BaglamMenusu(e: MainActivity, ist: BaglamIstegi) {
    val ui = e.ui
    val kapat = { ui.baglamKapat() }
    UstKatman(kapat) {
        val acilis = remember(ist) { Animatable(0f) }
        LaunchedEffect(ist) { acilis.animateTo(1f, tween(160)) }
        val yogunluk = androidx.compose.ui.platform.LocalDensity.current
        val yog = yogunluk.density
        // Kart durum ve gezinme çubuklarının altına girmesin.
        val kenar = tarayiciKenarPayi()
        val ustSinir = kenar.getTop(yogunluk)
        val altSinir = kenar.getBottom(yogunluk)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f * acilis.value))
            .clickable(interactionSource = null, indication = null, onClick = kapat)) {
            var ustteAcildi by remember { mutableStateOf(false) }
            Column(
                Modifier
                    .layout { olc, kisit ->
                        val pay = (16 * yog).toInt()
                        val gen = minOf((304 * yog).toInt(), kisit.maxWidth - 2 * pay)
                        val ust = pay + ustSinir
                        val alt = kisit.maxHeight - pay - altSinir
                        val p = olc.measure(kisit.copy(minWidth = gen, maxWidth = gen, minHeight = 0,
                            maxHeight = (alt - ust).coerceAtLeast(0)))
                        val x = (ist.x - gen / 2f).toInt().coerceIn(pay, (kisit.maxWidth - gen - pay).coerceAtLeast(pay))
                        val bosluk = (20 * yog).toInt()
                        val altta = ist.y + bosluk + p.height < alt
                        ustteAcildi = !altta
                        val y = (if (altta) ist.y.toInt() + bosluk else ist.y.toInt() - bosluk - p.height)
                            .coerceIn(ust, (alt - p.height).coerceAtLeast(ust))
                        layout(kisit.maxWidth, kisit.maxHeight) { p.place(x, y) }
                    }
                    .graphicsLayer {
                        val k = acilis.value
                        alpha = k; scaleX = 0.92f + 0.08f * k; scaleY = 0.92f + 0.08f * k
                        transformOrigin = TransformOrigin(0.5f, if (ustteAcildi) 1f else 0f)
                    }
                    .shadow(18.dp, RoundedCornerShape(24.dp))
                    .cam(RoundedCornerShape(24.dp), Renk.Panel)
                    .clickable(interactionSource = null, indication = null) {},
            ) {
                Onizleme(e, ist)
                val hizlilar = ist.eylemler.filter { it.hizli }
                val digerleri = ist.eylemler.filterNot { it.hizli }
                if (hizlilar.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly) {
                    hizlilar.forEach { HizliDugme(e, it, Modifier.weight(1f)) }
                }
                if (digerleri.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(Renk.Cizgi))
                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                        digerleri.forEach { Satir(e, it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Onizleme(e: MainActivity, ist: BaglamIstegi) {
    // WebView ayarları yalnız ana iş parçacığında okunur: tarayıcı kimliği önce alınır.
    val kimlik = remember(ist) { ist.sekme.webView?.settings?.userAgentString }
    val resim by produceState<ImageBitmap?>(null, ist) {
        value = ist.gorsel?.let { adres ->
            val cerez = if (adres.startsWith("http")) e.motor.cerez(ist.sekme, adres) else null
            kucukResim(adres, kimlik, cerez)
        }
    }
    val r = resim
    if (r != null) {
        Image(r, null, Modifier.fillMaxWidth().heightIn(max = 140.dp).background(Color.Black.copy(alpha = 0.06f)),
            contentScale = ContentScale.Fit)
    }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (r == null) {
            val ikon = ist.simgeAdresi?.let { e.app.ikonlar.ikon(it) }
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Renk.Panel2), contentAlignment = Alignment.Center) {
                if (ikon != null) Image(ikon, null, Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)))
                else Icon(if (ist.gorsel != null) Icons.Filled.Image else Icons.Filled.Language, null, tint = Renk.Soluk, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(ist.baslik, color = Renk.Yazi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (ist.altBaslik.isNotBlank()) Text(ist.altBaslik, color = Renk.Soluk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Parmak bu öğenin üstünde mi (kaldırmadan kaydırırken). Bölgeyi de kaydeder. */
@Composable
private fun Modifier.parmakHedefi(e: MainActivity, o: BaglamEylemi): Pair<Modifier, Boolean> {
    var alan by remember { mutableStateOf(Rect.Zero) }
    val v = e.ui.baglamVurgu
    val ustunde = v != null && alan.contains(v)
    val dokunma = LocalHapticFeedback.current
    LaunchedEffect(ustunde) { if (ustunde) dokunma.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    return this.onGloballyPositioned { k -> alan = k.boundsInWindow(); e.ui.baglamAlanlari[o] = alan } to ustunde
}

@Composable
private fun HizliDugme(e: MainActivity, o: BaglamEylemi, modifier: Modifier) {
    val (m, ustunde) = modifier.parmakHedefi(e, o)
    Column(
        m.clip(RoundedCornerShape(16.dp)).background(if (ustunde) Renk.Panel2 else Color.Transparent)
            .clickable { e.ui.baglamSec(o) }.padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(50)).background(Renk.Panel2), contentAlignment = Alignment.Center) {
            Icon(o.ikon, null, tint = Renk.Yazi, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(o.ad, color = Renk.Yazi, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Satir(e: MainActivity, o: BaglamEylemi) {
    val (m, ustunde) = Modifier.parmakHedefi(e, o)
    Row(
        m.fillMaxWidth().padding(horizontal = 6.dp).clip(RoundedCornerShape(14.dp))
            .background(if (ustunde) Renk.Panel2 else Color.Transparent)
            .clickable { e.ui.baglamSec(o) }.padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(o.ikon, null, tint = Renk.Soluk, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(o.ad, color = Renk.Yazi, fontSize = 15.sp)
    }
}

/** Önizleme görseli: küçültülerek okunur (en çok 6 MB, kenar ~480 px). */
private suspend fun kucukResim(adres: String, kimlik: String?, cerez: String?): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val bayt: ByteArray = if (adres.startsWith("data:")) {
            val v = adres.substringAfter(',')
            if (adres.substringBefore(',').endsWith(";base64")) android.util.Base64.decode(v, android.util.Base64.DEFAULT)
            else java.net.URLDecoder.decode(v, "UTF-8").toByteArray()
        } else {
            val c = (java.net.URL(adres).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 5000; readTimeout = 8000
                instanceFollowRedirects = false
                cerez?.let { setRequestProperty("Cookie", it) }
                kimlik?.let { setRequestProperty("User-Agent", it) }
            }
            try {
                if (c.responseCode !in 200..299) return@runCatching null
                c.inputStream.use { g ->
                    val cikti = java.io.ByteArrayOutputStream(); val t = ByteArray(32 * 1024)
                    while (true) { val n = g.read(t); if (n < 0) break; cikti.write(t, 0, n); if (cikti.size() > 6 * 1024 * 1024) return@runCatching null }
                    cikti.toByteArray()
                }
            } finally { c.disconnect() }
        }
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bayt, 0, bayt.size, o)
        var ornek = 1
        while (maxOf(o.outWidth, o.outHeight) / (ornek * 2) >= 480) ornek *= 2
        BitmapFactory.decodeByteArray(bayt, 0, bayt.size, BitmapFactory.Options().apply { inSampleSize = ornek })?.asImageBitmap()
    }.getOrNull()
}
