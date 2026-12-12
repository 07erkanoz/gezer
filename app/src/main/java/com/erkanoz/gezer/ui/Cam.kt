package com.erkanoz.gezer.ui

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Cam (mica) zemini. Bir katman (panel, menü, öneri listesi…) açılınca ana pencerenin
 * küçük bir anlık görüntüsü alınır (PixelCopy, 1/8 boy), BİR KEZ bulanıklaştırılır ve
 * katman yüzeylerinin arkasına ekrandaki yerine hizalanarak çizilir.
 *
 * Neden canlı bulanıklık değil: katman açıkken sayfa durur; sabit görüntü aynı görünür,
 * kare başına bulanıklık hesabı yoktur (akıcı), sistemin pencere bulanıklığını desteklemeyen
 * cihazlarda da çalışır. Katmanlar ayrı pencerede olduğundan görüntüye girmezler.
 */
class CamArka(private val etkinlik: Activity) {
    var goruntu by mutableStateOf<ImageBitmap?>(null)
        private set
    /** Görüntünün kapladığı ekran alanı (piksel). */
    var ekran = IntRect.Zero
        private set
    private var kullanan = 0
    private var surum = 0
    private val ana = Handler(Looper.getMainLooper())

    fun kullan(hizli: Boolean = false) {
        if (kullanan++ == 0) {
            val istek = ++surum
            val cekim = Runnable { if (istek == surum) yakala() }
            if (hizli) {
                // Menü ayrı pencerede çizilir. Sabit gecikme yerine ilk kareden sonra ana pencereyi kopyala.
                etkinlik.window.decorView.postOnAnimation { ana.post(cekim) }
            } else {
                ana.postDelayed(cekim, 80)
            }
        }
    }

    fun birak() {
        if (--kullanan <= 0) { kullanan = 0; surum++; goruntu = null }
    }

    private fun yakala() {
        val w = etkinlik.window ?: return
        val v = w.decorView
        if (v.width <= 0 || v.height <= 0) return
        val no = ++surum
        goruntu = null
        val yer = IntArray(2).also { v.getLocationOnScreen(it) }
        val alan = IntRect(yer[0], yer[1], yer[0] + v.width, yer[1] + v.height)
        val kucuk = Bitmap.createBitmap((v.width / OLCEK).coerceAtLeast(1), (v.height / OLCEK).coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        runCatching {
            PixelCopy.request(w, kucuk, { sonuc ->
                if (sonuc != PixelCopy.SUCCESS || no != surum) return@request
                isci.execute {
                    val b = runCatching { bulaniklastir(kucuk) }.getOrNull() ?: return@execute
                    ana.post { if (no == surum) { ekran = alan; goruntu = b.asImageBitmap() } }
                }
            }, ana)
        }
    }

    private companion object {
        const val OLCEK = 8
        val isci = Executors.newSingleThreadExecutor { r -> Thread(r, "GezerCam").apply { priority = Thread.NORM_PRIORITY - 1 } }

        /** Renkleri biraz canlandır (mica/iOS camı gibi), sonra üç geçişli kutu bulanıklığı (≈ Gauss). */
        fun bulaniklastir(kaynak: Bitmap): Bitmap {
            val g = kaynak.width; val y = kaynak.height
            val doygun = Bitmap.createBitmap(g, y, Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(doygun).drawBitmap(kaynak, 0f, 0f,
                Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.4f) }) })
            val p = IntArray(g * y)
            doygun.getPixels(p, 0, g, 0, 0, g, y)
            val ara = IntArray(g * y)
            val r = 5
            repeat(3) { kutu(p, ara, g, y, r); kutu(ara, p, y, g, r) }
            doygun.setPixels(p, 0, g, 0, 0, g, y)
            return doygun
        }

        /**
         * Satır boyunca kayan pencereli kutu bulanıklığı; sonucu DEVRİK yazar (bir sonraki geçiş
         * sütunları satır gibi işler). İki çağrı = yatay + dikey. Kenarlar uzatılır.
         */
        fun kutu(kay: IntArray, hed: IntArray, g: Int, y: Int, r: Int) {
            val pay = 2 * r + 1
            for (sat in 0 until y) {
                val bas = sat * g
                var a = 0; var kr = 0; var ye = 0; var ma = 0
                for (i in -r..r) {
                    val c = kay[bas + i.coerceIn(0, g - 1)]
                    a += c ushr 24; kr += (c shr 16) and 0xFF; ye += (c shr 8) and 0xFF; ma += c and 0xFF
                }
                for (x in 0 until g) {
                    hed[x * y + sat] = ((a / pay) shl 24) or ((kr / pay) shl 16) or ((ye / pay) shl 8) or (ma / pay)
                    val cik = kay[bas + (x - r).coerceIn(0, g - 1)]
                    val gir = kay[bas + (x + r + 1).coerceIn(0, g - 1)]
                    a += (gir ushr 24) - (cik ushr 24)
                    kr += ((gir shr 16) and 0xFF) - ((cik shr 16) and 0xFF)
                    ye += ((gir shr 8) and 0xFF) - ((cik shr 8) and 0xFF)
                    ma += (gir and 0xFF) - (cik and 0xFF)
                }
            }
        }
    }
}

val LocalCam = staticCompositionLocalOf<CamArka?> { null }

/** Cam görüntüsünü, ekranda `sol/ust` noktasındaki bir yüzeyin içine hizalı çiz. */
private fun DrawScope.camCiz(cam: CamArka, g: ImageBitmap, yer: Offset, saydamlik: Float = 1f) {
    val e = cam.ekran
    drawImage(g, srcOffset = IntOffset.Zero, srcSize = IntSize(g.width, g.height),
        dstOffset = IntOffset((e.left - yer.x).roundToInt(), (e.top - yer.y).roundToInt()),
        dstSize = IntSize(e.width, e.height), alpha = saydamlik, filterQuality = FilterQuality.Low)
}

/**
 * Cam yüzey: arkada bulanık sayfa, üstünde `zemin` renginde yarı saydam bir örtü ve ışığı
 * yakalayan ince bir kenar. Görüntü gelene kadar (ilk kare) `zemin` opak çizilir; sonra
 * yumuşakça cama döner. Yalnız ayrı pencereli katmanlarda kullanılmalı (ana pencerenin
 * kendi görüntüsünü arkasına koyar).
 */
fun Modifier.cam(sekil: Shape, zemin: Color, kenar: Boolean = true, hizli: Boolean = false): Modifier = composed {
    val cam = LocalCam.current
    DisposableEffect(cam, hizli) { cam?.kullan(hizli); onDispose { cam?.birak() } }
    val g = cam?.goruntu
    val koyu = LocalPalet.current.koyu
    val oran by animateFloatAsState(if (g != null) 1f else 0f, tween(if (hizli) 90 else 220), label = "cam")
    var yer by remember { mutableStateOf(Offset.Zero) }
    val ortu = if (koyu) 0.76f else 0.8f
    val ilkOpaklik = if (hizli) 1f else zemin.alpha.coerceAtLeast(0.94f)
    this.onGloballyPositioned { yer = it.positionOnScreen() }
        .clip(sekil)
        .drawBehind {
            if (cam != null && g != null) {
                camCiz(cam, g, yer)
                drawRect(Color.Black.copy(alpha = if (koyu) 0.3f else 0.1f)) // arka deseni bastır: yazı okunsun
            }
            drawRect(zemin.copy(alpha = lerp(ilkOpaklik, ortu * zemin.alpha.coerceAtLeast(0.94f), oran)))
        }
        .then(if (kenar) Modifier.border(1.dp, Brush.verticalGradient(
            if (koyu) listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.04f))
            else listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.35f))), sekil) else Modifier)
}

/** Katmanın bütün arka planı: bulanık sayfa (kararan örtünün altında). */
fun Modifier.camArkaPlan(): Modifier = composed {
    val cam = LocalCam.current
    DisposableEffect(cam) { cam?.kullan(); onDispose { cam?.birak() } }
    val g = cam?.goruntu
    val oran by animateFloatAsState(if (g != null) 1f else 0f, tween(220), label = "camArka")
    var yer by remember { mutableStateOf(Offset.Zero) }
    this.onGloballyPositioned { yer = it.positionOnScreen() }
        .drawBehind {
            if (cam != null && g != null) {
                camCiz(cam, g, yer, oran)
                drawRect(Color.Black.copy(alpha = 0.22f * oran))
            }
        }
}

/**
 * Cam yüzeyin içi: kartlar ve kutular da yarı saydam olsun (cam üstünde opak kart kalmasın).
 * Cam görüntüsü yoksa takım olduğu gibi kalır.
 */
@Composable
fun CamIcerik(hemen: Boolean = false, icerik: @Composable () -> Unit) {
    val p = LocalPalet.current
    val camHazir = hemen || LocalCam.current?.goruntu != null
    val yeni = remember(p, camHazir) {
        if (!camHazir || p.murekkep == Color.Transparent) p
        else p.copy(panel = p.panel.copy(alpha = if (p.koyu) 0.72f else 0.8f), panel2 = p.panel2.copy(alpha = if (p.koyu) 0.78f else 0.86f))
    }
    CompositionLocalProvider(LocalPalet provides yeni, content = icerik)
}

/** Cam açılır menü: Material DropdownMenu, zemini cam. */
@Composable
fun CamMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    shape: Shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    androidx.compose.material3.DropdownMenu(
        expanded = expanded, onDismissRequest = onDismissRequest, shape = shape,
        containerColor = Color.Transparent, tonalElevation = 0.dp, shadowElevation = 12.dp,
        modifier = Modifier.cam(shape, Renk.Panel, hizli = true),
    ) {
        if (LocalSistemCubuguKipi.current != SistemCubuguKipi.NORMAL) PencereCubuklari()
        CamIcerik(hemen = true) { androidx.compose.foundation.layout.Column(content = content) }
    }
}
