package com.erkanoz.gezer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.indirme.Durum
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Yüzen indirme simgesi. Yalnız söyleyecek bir şey varken görünür:
 *  - İndirme sürerken / duraklatılmışken: ilerleme halkası, yüzde; birden çoksa sayı rozeti.
 *  - Biri bitince 4 sn yeşil tik, sonra kaybolur.
 *  - Görülmemiş hata varsa: kırmızı, İndirmeler açılana kadar kalır.
 * Dokun: İndirmeler. Sürükle: kenara yapışır, yeri hatırlanır. Uzun bas: gizle.
 * Ayar İndirmeler panelinde (varsayılan açık).
 */
@Composable
fun YuzenIndirme(e: MainActivity, ust: androidx.compose.ui.unit.Dp, alt: androidx.compose.ui.unit.Dp) {
    val a = e.app.ayarlar
    val y = e.app.indirmeler
    val ui = e.ui
    if (!a.indirmeSimgesi) return

    val aktifler = y.liste.filter { it.durum == Durum.SURUYOR || it.durum == Durum.DURAKLADI }
    var yeniBitti by remember { mutableStateOf(false) }
    LaunchedEffect(y.sonBitis) {
        if (y.sonBitis == 0L || System.currentTimeMillis() - y.sonBitis > 4000) return@LaunchedEffect
        yeniBitti = true
        delay(4000)
        yeniBitti = false
    }
    // İndirmeler açıldıysa hata görüldü sayılır.
    LaunchedEffect(ui.panel) { if (ui.panel == Panel.INDIRMELER) y.gorulmemisHata = false }

    // Duraklatılmış indirmeler tek başına simgeyi ekranda tutmaz (günlerce asılı kalmasın);
    // yalnız biri inerken, yeni bitince ya da görülmemiş hata varken görünür.
    var menuAcik by remember { mutableStateOf(false) }
    val gorunur = ui.panel == Panel.YOK && !e.tamEkranVar &&
        (aktifler.any { it.durum == Durum.SURUYOR } || yeniBitti || y.gorulmemisHata || menuAcik)

    val suren = aktifler.filter { it.durum == Durum.SURUYOR }
    val hepsiDurdu = aktifler.isNotEmpty() && suren.isEmpty()
    // Toplam ilerleme: boyu bilinmeyen biri varsa belirsiz halka.
    val oran: Float? = if (aktifler.isNotEmpty() && aktifler.all { it.toplam > 0 })
        (aktifler.sumOf { it.inen }.toFloat() / aktifler.sumOf { it.toplam }).coerceIn(0f, 1f) else null
    val gosterilenOran by animateFloatAsState(oran ?: 0f, label = "indirmeOrani")

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(top = ust, bottom = alt)) {
        val yog = LocalDensity.current
        val boy = 46.dp
        val pay = 10.dp
        val boyPx = with(yog) { boy.toPx() }
        val payPx = with(yog) { pay.toPx() }
        val genislik = constraints.maxWidth.toFloat()
        val yukseklik = constraints.maxHeight.toFloat()
        val enSol = payPx
        val enSag = (genislik - boyPx - payPx).coerceAtLeast(enSol)
        val enAlt = (yukseklik - boyPx - payPx).coerceAtLeast(payPx)
        val kapsam = rememberCoroutineScope()
        val x = remember { Animatable(if (a.indirmeSimgesiSagda) enSag else enSol) }
        val yy = remember { Animatable(payPx + (enAlt - payPx) * a.indirmeSimgesiY) }
        // Ekran boyu değişince (katlama, döndürme) kayıtlı oranla yeniden yerleş.
        LaunchedEffect(genislik, yukseklik) {
            x.snapTo(if (a.indirmeSimgesiSagda) enSag else enSol)
            yy.snapTo(payPx + (enAlt - payPx) * a.indirmeSimgesiY)
        }
        val titresim = LocalHapticFeedback.current

        AnimatedVisibility(
            visible = gorunur,
            enter = scaleIn(initialScale = 0.6f) + fadeIn(),
            exit = scaleOut(targetScale = 0.6f) + fadeOut(),
            modifier = Modifier.offset { IntOffset(x.value.roundToInt(), yy.value.roundToInt()) },
        ) {
            val zemin = when {
                y.gorulmemisHata && aktifler.isEmpty() -> Renk.Kirmizi
                yeniBitti && aktifler.isEmpty() -> Renk.Yesil
                else -> Renk.Panel
            }
            val onPlan = if (zemin == Renk.Panel) Renk.Yazi else Color.White
            Box(
                Modifier.size(boy).shadow(6.dp, CircleShape).clip(CircleShape).background(zemin)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { ui.panel = Panel.INDIRMELER },
                            onLongPress = { titresim.performHapticFeedback(HapticFeedbackType.LongPress); menuAcik = true },
                        )
                    }
                    .pointerInput(genislik, yukseklik) {
                        detectDragGestures(
                            onDrag = { d, s ->
                                d.consume()
                                kapsam.launch {
                                    x.snapTo((x.value + s.x).coerceIn(enSol, enSag))
                                    yy.snapTo((yy.value + s.y).coerceIn(payPx, enAlt))
                                }
                            },
                            onDragEnd = {
                                val sagda = x.value + boyPx / 2 > genislik / 2
                                val o = ((yy.value - payPx) / (enAlt - payPx).coerceAtLeast(1f)).coerceIn(0f, 1f)
                                a.indirmeSimgesiYer(sagda, o)
                                kapsam.launch { x.animateTo(if (sagda) enSag else enSol, spring(dampingRatio = 0.7f, stiffness = 500f)) }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    aktifler.isNotEmpty() -> {
                        val halkaRengi = if (hepsiDurdu) Renk.Pasif else Renk.Ilerleme
                        if (oran != null) CircularProgressIndicator(progress = { gosterilenOran }, Modifier.size(40.dp),
                            color = halkaRengi, trackColor = Renk.Panel2, strokeWidth = 3.dp, gapSize = 0.dp)
                        else CircularProgressIndicator(Modifier.size(40.dp), color = halkaRengi, trackColor = Renk.Panel2, strokeWidth = 3.dp)
                        when {
                            hepsiDurdu -> Icon(Icons.Filled.Pause, "Duraklatıldı", tint = onPlan, modifier = Modifier.size(18.dp))
                            oran != null -> Text("${(oran * 100).toInt()}", color = onPlan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            else -> Icon(Icons.Filled.Download, "İniyor", tint = onPlan, modifier = Modifier.size(18.dp))
                        }
                    }
                    y.gorulmemisHata -> Icon(Icons.Filled.ErrorOutline, "İndirme hatası", tint = onPlan, modifier = Modifier.size(22.dp))
                    else -> Icon(Icons.Filled.Check, "İndirme bitti", tint = onPlan, modifier = Modifier.size(22.dp))
                }
                if (aktifler.size > 1) Box(
                    Modifier.align(Alignment.TopEnd).size(16.dp).clip(CircleShape).background(Renk.Ilerleme),
                    contentAlignment = Alignment.Center,
                ) { Text("${aktifler.size}", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                DropdownMenu(expanded = menuAcik, onDismissRequest = { menuAcik = false }) {
                    DropdownMenuItem(text = { Text("İndirmeleri aç") }, onClick = { menuAcik = false; ui.panel = Panel.INDIRMELER })
                    if (suren.isNotEmpty()) DropdownMenuItem(text = { Text("Tümünü duraklat") },
                        onClick = { menuAcik = false; suren.forEach { y.duraklat(it) } })
                    if (hepsiDurdu) DropdownMenuItem(text = { Text("Tümünü sürdür") },
                        onClick = { menuAcik = false; aktifler.forEach { y.surdur(it) } })
                    DropdownMenuItem(text = { Text("Simgeyi gizle") }, onClick = {
                        menuAcik = false; a.indirmeSimgesiSec(false)
                        e.bildir("Simge gizlendi. İndirmeler sayfasından yeniden açabilirsin.")
                    })
                }
            }
        }
    }
}
