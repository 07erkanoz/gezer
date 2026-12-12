package com.erkanoz.gezer.ui

import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.ui.focus.focusRequester
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.windowInsetsPadding
import com.erkanoz.gezer.ayar.TemaSecimi
import com.erkanoz.gezer.ayar.BaglantiAcma
import com.erkanoz.gezer.ayar.DUVAR_RENKLERI
import com.erkanoz.gezer.ayar.Ayarlar
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.R
import com.erkanoz.gezer.yerimi.YerImi
import com.erkanoz.gezer.girdiyiAdreseCevir
import com.erkanoz.gezer.indirme.Durum
import com.erkanoz.gezer.indirme.Indirme
import com.erkanoz.gezer.kasa.Kayit
import com.erkanoz.gezer.sekme.Sekme
import com.erkanoz.gezer.sekme.alanAdi

/**
 * Paneller sayfanın üstünde yüzen bir yaprak olarak açılır: arkada sayfa buzlu ve
 * kararmış görünür, yaprak aşağıdan kayarak gelir. Kapakta (dar) tam genişlik alt
 * yaprak, açık ekranda ortada yuvarlak köşeli kart. Boşluğa dokununca kapanır.
 */
@Composable
fun PanelKatmani(e: MainActivity, ui: ArayuzDurumu, genis: Boolean) {
    val gorunur = remember { androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true } }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f))
        .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { ui.panel = Panel.YOK }
        .windowInsetsPadding(tarayiciKenarPayi()),
        contentAlignment = if (genis) Alignment.Center else Alignment.BottomCenter) {
        androidx.compose.animation.AnimatedVisibility(
            visibleState = gorunur,
            enter = androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(140)) { it / 12 } +
                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(110)),
        ) {
        val sekil = if (genis) RoundedCornerShape(28.dp) else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        Column(
            Modifier.then(if (genis) Modifier.widthIn(max = 760.dp).fillMaxWidth().fillMaxHeight(0.92f) else Modifier.fillMaxWidth().fillMaxHeight(0.94f))
                .shadow(24.dp, sekil).cam(sekil, Renk.Murekkep, kenar = genis)
                // Yaprağın içine dokunmak kapatmasın.
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {},
        ) {
            if (!genis) Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 40.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(Renk.Cizgi))
            }
            CamIcerik { when (ui.panel) {
                Panel.GORUNUM -> GorunumPaneli(e, ui)
                Panel.INDIRMELER -> IndirmelerPaneli(e, ui)
                Panel.KASA -> KasaPaneli(e, ui)
                Panel.YERIMLERI -> YerImleriPaneli(e, ui)
                Panel.GECMIS -> GecmisPaneli(e, ui)
                Panel.KOLEKSIYONLAR -> KoleksiyonlarPaneli(e, ui)
                Panel.ALINTILAR -> KoleksiyonlarPaneli(e, ui, yalnizAlintilar = true)
                Panel.ESITLEME -> EsitlemePaneli(e, ui)
                Panel.YOK, Panel.SEKMELER -> Unit
            } }
        }
        }
    }
}

@Composable
internal fun PanelBasligi(baslik: String, ui: ArayuzDurumu, eylem: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(baslik, color = Renk.Yazi, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        eylem()
        IkonDugme(Icons.Filled.Close, "Kapat", { ui.panel = Panel.YOK }, zemin = Renk.Panel, boyut = 44.dp)
    }
}

@Composable
internal fun AramaKutusu(deger: String, degisti: (String) -> Unit, ipucu: String, modifier: Modifier = Modifier,
                        acik: Boolean = false, onGo: (() -> Unit)? = null, seffaf: Boolean = false,
                        odak: androidx.compose.ui.focus.FocusRequester? = null) {
    Row(
        modifier.height(if (seffaf) 40.dp else 48.dp).clip(RoundedCornerShape(50)).background(if (acik) Renk.Beyaz else if (seffaf) CamIc else Renk.Panel)
            .then(if (acik) Modifier.border(1.dp, Renk.Cizgi, RoundedCornerShape(50)) else Modifier)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, null, tint = if (acik) Renk.GriYazi else Renk.Soluk, modifier = Modifier.size(18.dp))
        BasicTextField(
            value = deger, onValueChange = degisti, singleLine = true,
            textStyle = TextStyle(color = if (acik) Renk.Koyu else Renk.Yazi, fontSize = 15.sp),
            cursorBrush = SolidColor(Renk.Vurgu),
            keyboardOptions = KeyboardOptions(keyboardType = if (onGo != null) KeyboardType.Uri else KeyboardType.Text,
                imeAction = if (onGo != null) ImeAction.Go else ImeAction.Search, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onGo = { onGo?.invoke() }),
            modifier = Modifier.weight(1f).padding(start = 10.dp)
                .then(if (odak != null) Modifier.focusRequester(odak) else Modifier)
                .semantics { contentDescription = ipucu },
            decorationBox = { ic ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (deger.isEmpty()) Text(ipucu, color = if (acik) Renk.GriYazi else Renk.Pasif, fontSize = 15.sp)
                    ic()
                }
            },
        )
    }
}

// ── GÖRÜNÜM: tema ve yeni sekme arka planı ──────────────────────────────────

@Composable
private fun ColumnScope.GorunumPaneli(e: MainActivity, ui: ArayuzDurumu) {
    val a = e.app.ayarlar
    PanelBasligi("Ayarlar", ui)
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Tema", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel2).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(TemaSecimi.SISTEM to "Sistem", TemaSecimi.ACIK to "Açık", TemaSecimi.KOYU to "Koyu").forEach { (t, ad) ->
                val secili = a.tema == t
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (secili) Renk.Panel else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(role = Role.Button) { a.temaSec(t) }, contentAlignment = Alignment.Center) {
                    Text(ad, color = if (secili) Renk.Yazi else Renk.Soluk, fontSize = 14.sp,
                        fontWeight = if (secili) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        AnahtarSatiri("Yeni ana sayfa düzeni",
            "Kapattığında klasik ana sayfaya dönersin.", a.yeniAnaSayfa) { a.yeniAnaSayfaSec(it) }
        if (a.yeniAnaSayfa) AnahtarSatiri("Sade ana sayfa",
            "Aramayı ve büyük kısayolları öne çıkarır. Sekmeler ve çalışma alanları dokununca açılır.", a.kompaktAnaSayfa) {
            a.kompaktAnaSayfaSec(it)
        }
        Spacer(Modifier.height(6.dp))
        Text("Başka siteye giden bağlantılar", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel2).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(BaglantiAcma.AYNI_SEKME to "Aynı sekme", BaglantiAcma.YENI_SEKME to "Yeni sekme", BaglantiAcma.YAN_BOLME to "Yan bölme")
                .forEach { (b, ad) ->
                    val secili = a.baglanti == b
                    Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (secili) Renk.Panel else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable(role = Role.Button) { a.baglantiSec(b) }, contentAlignment = Alignment.Center) {
                        Text(ad, color = if (secili) Renk.Yazi else Renk.Soluk, fontSize = 14.sp,
                            fontWeight = if (secili) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
        }
        Text("Yan bölme yalnız telefon açıkken; kapalıyken yeni sekmede açılır. Bağlantıya uzun basınca her zaman seçenek çıkar.",
            color = Renk.Soluk, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Text("Yeni sekme arka planı", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            @Composable
            fun dosem(secili: Boolean, aciklama: String, onClick: () -> Unit, ic: @Composable () -> Unit) {
                val sekil = RoundedCornerShape(16.dp)
                Box(Modifier.size(64.dp).clip(sekil).border(if (secili) 3.dp else 1.dp, if (secili) Renk.Yazi else Renk.Cizgi, sekil)
                    .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = aciklama },
                    contentAlignment = Alignment.Center) { ic() }
            }
            dosem(a.duvar == Ayarlar.RESIM, "Kendi resmini seç", { e.duvarResmiSec() }) {
                val r = a.resim
                if (r != null) androidx.compose.foundation.Image(r, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize())
                else Icon(Icons.Filled.AddPhotoAlternate, null, tint = Renk.Yazi)
            }
            com.erkanoz.gezer.ayar.HAZIR_DUVARLAR.forEachIndexed { i, d ->
                dosem(a.duvar == Ayarlar.HAZIR + i, d.ad, { a.renkSec(Ayarlar.HAZIR + i) }) { HazirDuvarCizimi(d, Modifier.fillMaxSize()) }
            }
            DUVAR_RENKLERI.forEachIndexed { i, d ->
                dosem(a.duvar == i, d.ad, { a.renkSec(i) }) { Box(Modifier.fillMaxSize().background(d.renk)) }
            }
            dosem(a.duvar == Ayarlar.YOK, "Arka plan yok", { a.renkSec(Ayarlar.YOK) }) {
                Text("Yok", color = Renk.Soluk, fontSize = 13.sp)
            }
        }
        if (a.resim != null) TextButton(onClick = { e.duvarResmiSec() }) { Text("Başka resim seç", color = Renk.Yazi) }
        Spacer(Modifier.height(6.dp))
        Text("Görünüm", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text("Adres çubuğu", color = Renk.Yazi, fontSize = 15.sp)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel2).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(true to "Üstte · Chrome gibi", false to "Altta · ince şerit").forEach { (ust, ad) ->
                val secili = a.cubukUstte == ust
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (secili) Renk.Yazi else Color.Transparent).clickable { a.cubukUstteSec(ust) },
                    contentAlignment = Alignment.Center) {
                    Text(ad, color = if (secili) Renk.Murekkep else Renk.Yazi, fontSize = 14.sp, fontWeight = if (secili) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        AnahtarSatiri("Açılışta başlangıç sayfası",
            "Uygulamayı kapatıp açınca ya da 30 dakikadan uzun ara verince boş başlangıç sayfası gelir; açık sekmeler \"Kaldığın yerden\"de durur. Kısa süre başka uygulamaya geçip dönünce sayfan yerinde kalır.", a.acilistaBaslangic) {
            a.acilistaBaslangicSec(it)
        }
        AnahtarSatiri("Arama önerileri",
            "Adres çubuğuna yazarken Google'ın arama önerileri de çıkar; bunun için yazdığın Google'a gönderilir. Gizli sekmede hiç gönderilmez. Kapalıysa yalnız geçmiş ve yer imlerinden öneri gelir.", a.aramaOnerileri) {
            a.aramaOnerileriSec(it)
        }
        AnahtarSatiri("Bağlantıları uygulamada aç",
            "Play Store, YouTube, Haritalar gibi bir uygulamanın bağlantısına dokununca o uygulama açılır. Kapalıysa her şey Gezer'de açılır. Gizli sekmede hep Gezer'de kalır.", a.uygulamadaAc) {
            a.uygulamadaAcSec(it)
        }
        AnahtarSatiri("Kullanılmayan sekmeleri uyut",
            "10 dakikadır bakılmayan sekmeler belleği boşaltır (en çok 6 sekme canlı kalır). Dokununca kaldığı yerden, geçmişi ve kaydırma yeriyle açılır. Ses çalan, yazı yazılmış ve AvukatOS sekmeleri uyutulmaz.", a.sekmeUyut) {
            a.sekmeUyutSec(it)
        }
        AnahtarSatiri("Video yüzen pencerede sürsün",
            "Sesli bir video oynarken uygulamadan çıkınca video küçük pencerede oynamaya devam eder. Tam ekran videoda çift dokun: 10 sn atla; solda kaydır: parlaklık, sağda: ses; basılı tut: 2× hız.", a.videoYuzen) {
            a.videoYuzenSec(it); e.pipGuncelle()
        }
        AnahtarSatiri("Tam ekran",
            "Ana sayfa, siteler ve panellerde üstteki saat ve pil çubuğunu gizler. Alt gezinme alanı görünür kalır.", a.durumGizle) { a.durumGizleSec(it) }
        AnahtarSatiri("Sayfaları koyulaştır",
            "Uygulama koyu temadayken siteler de koyu açılır; koyu görünümü olmayanlar koyulaştırılır. Kapalıyken her site kendi açık renginde açılır. Yeni açılan sekmelerde geçerli olur.", a.sayfaKoyu) {
            a.sayfaKoyuSec(it); e.sayfaTemasiniYenile()
        }
        Text("Eşitleme", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        EsitlemeSatiri(e, ui)
        Text("Yedek", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        var yedekKipi by remember { mutableStateOf<Boolean?>(null) } // true: oluştur, false: geri yükle
        Text("Ayarlar, sekmeler, çalışma alanları, yer imleri, koleksiyonlar, alıntılar, notlar ve geçmiş tek dosyada, senin parolanla şifreli. " +
            "Şifre kasası telefonun kilidine bağlı olduğu için yedeğe girmez.", color = Renk.Soluk, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { yedekKipi = true }, enabled = !e.yedekSuruyor,
                colors = ButtonDefaults.buttonColors(containerColor = Renk.Yazi, contentColor = Renk.Murekkep)) { Text(if (e.yedekSuruyor) "İşleniyor…" else "Yedek oluştur") }
            TextButton(onClick = { yedekKipi = false }, enabled = !e.yedekSuruyor) { Text("Yedekten geri yükle", color = Renk.Yazi) }
        }
        yedekKipi?.let { olustur -> YedekParolasi(olustur, kapat = { yedekKipi = null }) { p -> if (olustur) e.yedekOlustur(p) else e.yedektenYukle(p) } }
        Text("Gizlilik", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        var gecmisiTemizle by remember { mutableStateOf(false) }
        TextButton(
            onClick = { gecmisiTemizle = true },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel),
        ) {
            Icon(Icons.Filled.History, null, tint = Renk.Yazi, modifier = Modifier.size(20.dp))
            Text("Geçmişi temizle", color = Renk.Yazi, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp))
        }
        if (gecmisiTemizle) GecmisTemizlemePenceresi(e) { gecmisiTemizle = false }
        AnahtarSatiri("Reklam ve izleyici engelleyici",
            "${java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("tr")).format(e.app.engelleyici.sayi)} reklam ve izleyici alanı. Bir sitede kapatmak için menüde anahtarı kullan.", a.engelle) { a.engelleSec(it) }
        AnahtarSatiri("Gizli sekmeleri kilitle",
            "Uygulamadan çıkıp dönünce gizli sekmeler parmak izi ya da ekran kilidiyle açılır.", a.gizliKilit) { a.gizliKilitSec(it) }
        VarsayilanSatiri(e)
        VpnSatiri(e)
        GuncellemeBolumu(e)
        Text("Kullanılmayan sekmeleri arşivle", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel2).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(0 to "Kapalı", 1 to "1 gün", 7 to "1 hafta", 30 to "1 ay").forEach { (g, ad) ->
                val secili = a.arsivGun == g
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (secili) Renk.Panel else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(role = Role.Button) { a.arsivGunSec(g) }, contentAlignment = Alignment.Center) {
                    Text(ad, color = if (secili) Renk.Yazi else Renk.Soluk, fontSize = 14.sp,
                        fontWeight = if (secili) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        Text("Bu süre boyunca açılmayan sekmeler kapanır; Geçmiş ekranındaki \"Kapatılan sekmeler\" listesinden geri açılır.",
            color = Renk.Soluk, fontSize = 12.sp)
        AnahtarSatiri("Android otomatik doldurma",
            "Normal sekmelerde, sonraki sayfa yüklemesinden itibaren telefonda seçilen şifre yöneticisini kullanır.",
            a.androidOtomatikDoldur) { secili ->
            a.androidOtomatikDoldurSec(secili)
            e.sekmeler.sekmeler.forEach { s -> s.webView?.let { e.motor.otomatikDoldurmaUygula(it, s) } }
        }
        SiteIzinleri(e)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
internal fun AnahtarSatiri(baslik: String, aciklama: String, acik: Boolean, degisti: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel).clickable { degisti(!acik) }
        .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(baslik, color = Renk.Yazi, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(aciklama, color = Renk.Soluk, fontSize = 12.sp)
        }
        androidx.compose.material3.Switch(checked = acik, onCheckedChange = degisti, modifier = Modifier.padding(start = 10.dp))
    }
}

/** Sitelere verilen kamera, mikrofon ve konum izinleri; dokununca geri alınır. */
@Composable
private fun SiteIzinleri(e: MainActivity) {
    val izinler = e.app.izinler.liste.filter { it.tur != com.erkanoz.gezer.izin.SiteIzni.UCUNCU_TARAF_CEREZ }
    if (izinler.isEmpty()) return
    Text("Site izinleri", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
    izinler.forEach { iz ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel).padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(alanAdi(iz.koken).ifBlank { iz.koken }, color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                val telefonIzni = when (iz.tur) {
                    com.erkanoz.gezer.izin.SiteIzni.KAMERA -> android.Manifest.permission.CAMERA
                    com.erkanoz.gezer.izin.SiteIzni.MIKROFON -> android.Manifest.permission.RECORD_AUDIO
                    com.erkanoz.gezer.izin.SiteIzni.KONUM -> android.Manifest.permission.ACCESS_COARSE_LOCATION
                    else -> null
                }
                val telefonVerdi = telefonIzni == null || androidx.core.content.ContextCompat.checkSelfPermission(e, telefonIzni) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                val durum = when {
                    !iz.izin -> "engellendi"
                    telefonVerdi -> "izin verildi"
                    else -> "izin verildi, ama telefon Gezer'e bu izni vermedi"
                }
                Text("${iz.turAdi}: $durum", color = Renk.Soluk, fontSize = 12.sp)
            }
            TextButton(onClick = { e.app.izinler.unut(iz) }) { Text("Sıfırla", color = Renk.Yazi) }
        }
    }
}

// ── GEÇMİŞ ───────────────────────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColumnScope.GecmisPaneli(e: MainActivity, ui: ArayuzDurumu) {
    val g = e.app.gecmis
    val y = e.sekmeler
    var ara by remember { mutableStateOf("") }
    var temizle by remember { mutableStateOf(false) }
    PanelBasligi("Geçmiş", ui) {
        TextButton(onClick = { temizle = true }) { Text("Temizle", color = Renk.Yazi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
    }
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item { AramaKutusu(ara, { ara = it }, "Geçmişte ara", Modifier.fillMaxWidth()) }
        if (ara.isBlank() && y.kapananlar.isNotEmpty()) {
            item(key = "kapanan-b") {
                Text("Kapatılan sekmeler", color = Renk.Soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 10.dp, start = 4.dp))
            }
            items(y.kapananlar.take(8), key = { "k:" + it.adres }) { k ->
                GecmisSatiri(k.baslik, k.adres, if (k.arsiv) "Arşiv" else DateFormat.format("HH:mm", k.zaman).toString(),
                    ikon = Icons.Filled.Restore, onClick = { y.geriAc(k); ui.panel = Panel.YOK }, onLongClick = null,
                    sil = { y.kapananlar.remove(k); y.kaydet() })
            }
        }
        val liste = if (ara.isBlank()) g.liste.toList() else g.liste.filter { it.adres.contains(ara, true) || it.baslik.contains(ara, true) }
        if (liste.isEmpty()) item {
            Text(if (g.liste.isEmpty()) "Geçmiş boş. Gizli sekmede gezdiğin sayfalar buraya yazılmaz." else "Eşleşen sayfa yok.",
                color = Renk.Soluk, fontSize = 15.sp, modifier = Modifier.padding(8.dp))
        }
        liste.take(400).groupBy { gunAdi(it.zaman) }.forEach { (gun, kayitlar) ->
            item(key = "g:$gun") {
                Text(gun, color = Renk.Soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
            }
            items(kayitlar, key = { "h:${it.zaman}:${it.adres}" }) { k ->
                GecmisSatiri(k.baslik, k.adres, DateFormat.format("HH:mm", k.zaman).toString(), ikon = null,
                    onClick = { (y.odakta ?: y.yeni()).let { s -> y.ac(s, k.adres) }; ui.panel = Panel.YOK },
                    onLongClick = { y.yeni(k.adres); ui.panel = Panel.YOK },
                    sil = { g.sil(k) })
            }
        }
    }
    if (temizle) GecmisTemizlemePenceresi(e) { temizle = false }
}

@Composable
private fun GecmisTemizlemePenceresi(e: MainActivity, kapat: () -> Unit) {
    val g = e.app.gecmis
    val y = e.sekmeler
    GezerUyariPenceresi(
        onDismissRequest = kapat,
        title = { Text("Geçmişi temizle") },
        text = {
            Column {
                val simdi = System.currentTimeMillis()
                val bugun = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }.timeInMillis
                listOf("Son 1 saat" to simdi - 3_600_000L, "Bugün" to bugun, "Tümü" to 0L).forEach { (ad, beri) ->
                    TextButton(onClick = { g.temizle(beri); kapat() }, modifier = Modifier.fillMaxWidth()) { Text(ad) }
                }
                TextButton(onClick = {
                    g.temizle(0L)
                    y.kapananlar.clear(); y.kaydet()
                    android.webkit.CookieManager.getInstance().removeAllCookies(null)
                    android.webkit.WebStorage.getInstance().deleteAllData()
                    y.sekmeler.forEach { it.webView?.clearCache(true) }
                    e.bildir("Geçmiş, çerezler ve önbellek silindi. Sitelerden çıkış yapılmış olabilir.")
                    kapat()
                }, modifier = Modifier.fillMaxWidth()) { Text("Tümü + çerezler ve önbellek", color = Renk.TuruncuAcik) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = kapat) { Text("Vazgeç") } },
    )
}

private fun gunAdi(zaman: Long): String {
    val gun = 86_400_000L
    val bugun = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    return when {
        zaman >= bugun -> "Bugün"
        zaman >= bugun - gun -> "Dün"
        else -> DateFormat.format("d MMMM yyyy, EEEE", zaman).toString()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GecmisSatiri(baslik: String, adres: String, saat: String, ikon: androidx.compose.ui.graphics.vector.ImageVector?,
                         onClick: () -> Unit, onLongClick: (() -> Unit)?, sil: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = "Yeni sekmede aç")
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val siteIkonu = if (ikon == null) (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.erkanoz.gezer.GezerApp).ikonlar.ikon(adres) else null
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(if (siteIkonu != null) Color.White else Renk.Panel2), contentAlignment = Alignment.Center) {
            if (ikon != null) Icon(ikon, null, tint = Renk.Yazi, modifier = Modifier.size(18.dp))
            else if (siteIkonu != null) androidx.compose.foundation.Image(siteIkonu, null, Modifier.size(22.dp))
            else Text(alanAdi(adres).firstOrNull()?.uppercase() ?: "?", color = Renk.Yazi, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text(baslik.ifBlank { gorunenAdres(adres) }, color = Renk.Yazi, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$saat · ${alanAdi(adres)}", color = Renk.Soluk, fontSize = 12.sp, maxLines = 1)
        }
        IkonDugme(Icons.Filled.Close, "Sil", sil, boyut = 36.dp, renk = Renk.Soluk)
    }
}

// ── KOLEKSİYONLAR ve NOTLAR ──────────────────────────────────────────────────

@Composable
private fun ColumnScope.KoleksiyonlarPaneli(e: MainActivity, ui: ArayuzDurumu, yalnizAlintilar: Boolean = false) {
    val k = e.app.koleksiyonlar
    val eklenecek = ui.koleksiyonaEkle.takeUnless { yalnizAlintilar }
    var yeniAd by remember { mutableStateOf("") }
    var acik by remember { mutableStateOf<Long?>(null) }
    var silinecek by remember { mutableStateOf<com.erkanoz.gezer.koleksiyon.Koleksiyon?>(null) }
    PanelBasligi(if (yalnizAlintilar) "Alıntılar" else "Koleksiyonlar", ui)
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (eklenecek != null) item {
            Text("Eklenecek: ${eklenecek.gorunenBaslik}", color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel2).padding(14.dp))
        }
        if (!yalnizAlintilar) item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AramaKutusu(yeniAd, { yeniAd = it }, "Yeni koleksiyon adı (ör. dava dosyası)", Modifier.weight(1f))
                Button(onClick = {
                    val yeni = k.olustur(yeniAd)
                    yeniAd = ""
                    if (eklenecek != null) {
                        k.ekle(yeni, eklenecek.webView?.url ?: eklenecek.adres, eklenecek.gorunenBaslik)
                        ui.koleksiyonaEkle = null
                        e.bildir("\"${yeni.ad}\" koleksiyonuna eklendi.")
                    }
                    acik = yeni.id
                }, enabled = yeniAd.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = Renk.Yazi, contentColor = Renk.Murekkep)) { Text("Oluştur") }
            }
        }
        if (!yalnizAlintilar && k.liste.isEmpty() && eklenecek == null) item {
            Text("Bir iş için sayfaları bir araya topla: menüde \"Koleksiyon\" ile eklenir, notlarınla birlikte tek metin olarak paylaşılır.",
                color = Renk.Soluk, fontSize = 14.sp, modifier = Modifier.padding(8.dp))
        }
        if (!yalnizAlintilar) items(k.liste, key = { "c:${it.id}" }) { kol ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.Panel)) {
                Row(
                    Modifier.fillMaxWidth().clickable {
                        if (eklenecek != null) {
                            val tamam = k.ekle(kol, eklenecek.webView?.url ?: eklenecek.adres, eklenecek.gorunenBaslik)
                            ui.koleksiyonaEkle = null
                            e.bildir(if (tamam) "\"${kol.ad}\" koleksiyonuna eklendi." else "Bu sayfa zaten orada.")
                            acik = kol.id
                        } else acik = if (acik == kol.id) null else kol.id
                    }.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.CollectionsBookmark, null, tint = Renk.Yazi, modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f)) {
                        Text(kol.ad, color = Renk.Yazi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("${kol.ogeler.size} sayfa", color = Renk.Soluk, fontSize = 12.sp)
                    }
                    if (eklenecek != null) Text("Ekle", color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 10.dp))
                    else {
                        IkonDugme(Icons.Filled.Share, "Paylaş", { e.metinPaylas(k.metin(kol), kol.ad) }, boyut = 40.dp, renk = Renk.Soluk)
                        IkonDugme(Icons.Filled.Delete, "Sil", { silinecek = kol }, boyut = 40.dp, renk = Renk.Soluk)
                    }
                }
                if (acik == kol.id) kol.ogeler.forEach { o ->
                    val not = k.not(o.adres)
                    Row(
                        Modifier.fillMaxWidth().clickable { (e.sekmeler.odakta ?: e.sekmeler.yeni()).let { e.sekmeler.ac(it, o.adres) }; ui.panel = Panel.YOK }
                            .padding(start = 48.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(o.baslik.ifBlank { o.adres }, color = Renk.Yazi, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(alanAdi(o.adres), not?.metin?.takeIf { it.isNotBlank() }?.let { "Not: " + it.lineSequence().first() },
                                not?.vurgular?.takeIf { it.isNotEmpty() }?.let { "${it.size} vurgu" }).joinToString(" · "),
                                color = Renk.Soluk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IkonDugme(Icons.Filled.Close, "Koleksiyondan çıkar", { k.cikar(kol, o) }, boyut = 36.dp, renk = Renk.Soluk)
                    }
                }
            }
        }
        if (yalnizAlintilar && k.alintilar.isEmpty()) item {
            Text("Henüz alıntı yok. Bir web sayfasında metni seçip Alıntıla’ya dokun.", color = Renk.Soluk,
                fontSize = 14.sp, modifier = Modifier.padding(8.dp))
        }
        if (k.alintilar.isNotEmpty() && eklenecek == null) {
            if (!yalnizAlintilar) item(key = "alintilar") {
                Text("Alıntılar · kaynaklarıyla", color = Renk.Soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 12.dp, start = 4.dp))
            }
            items(k.alintilar, key = { "a:" + it.id }) { a ->
                val tarih = remember(a.zaman) { java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale("tr")).format(a.zaman) }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel)
                        .clickable { alintiyaGit(e, a); ui.panel = Panel.YOK }
                        .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row {
                        Box(Modifier.padding(top = 2.dp, end = 10.dp).width(3.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(Renk.Soluk))
                        Text(listOf(a.metin, a.not).filter { it.isNotBlank() }.joinToString("\n\n"), color = Renk.Yazi, fontSize = 14.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 10.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val ikon = e.app.ikonlar.ikon(a.sayfa)
                        if (ikon != null) androidx.compose.foundation.Image(ikon, null, Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)))
                        Text(listOf(a.baslik.ifBlank { alanAdi(a.sayfa) }, alanAdi(a.sayfa), tarih).distinct().joinToString(" · "),
                            color = Renk.Soluk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = if (ikon != null) 6.dp else 0.dp))
                        IkonDugme(Icons.Filled.ContentCopy, "Kaynağıyla kopyala", {
                            e.motor.kopyala(a.kaynakli()); e.bildir("Kaynağıyla kopyalandı")
                        }, boyut = 36.dp, renk = Renk.Soluk)
                        IkonDugme(Icons.Filled.Share, "Paylaş", { e.metinPaylas(a.kaynakli(), a.baslik) }, boyut = 36.dp, renk = Renk.Soluk)
                        IkonDugme(Icons.Filled.Delete, "Alıntıyı sil", { k.alintiSil(a) }, boyut = 36.dp, renk = Renk.Soluk)
                    }
                }
            }
        }
        val notlar = k.notlar.values.sortedByDescending { it.zaman }
        if (!yalnizAlintilar && notlar.isNotEmpty() && eklenecek == null) {
            item(key = "notlar") {
                Text("Sayfa notları ve vurgular", color = Renk.Soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 12.dp, start = 4.dp))
            }
            items(notlar, key = { "n:" + it.adres }) { n ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel)
                        .clickable { (e.sekmeler.odakta ?: e.sekmeler.yeni()).let { e.sekmeler.ac(it, n.adres) }; ui.panel = Panel.YOK }
                        .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(n.baslik.ifBlank { alanAdi(n.adres) }, color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IkonDugme(Icons.Filled.Delete, "Notu sil", { k.notSil(n.adres) }, boyut = 36.dp, renk = Renk.Soluk)
                    }
                    if (n.metin.isNotBlank()) Text(n.metin, color = Renk.Yazi, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    n.vurgular.take(3).forEach { v ->
                        Text("“$v”", color = Renk.Soluk, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 10.dp))
                    }
                }
            }
        }
    }
    silinecek?.let { kol ->
        GezerUyariPenceresi(
            onDismissRequest = { silinecek = null },
            title = { Text("Koleksiyon silinsin mi?") },
            text = { Text("\"${kol.ad}\" ve içindeki ${kol.ogeler.size} sayfa bağlantısı silinir. Sayfa notları kalır.") },
            confirmButton = { TextButton(onClick = { k.sil(kol); silinecek = null }) { Text("Sil", color = Renk.TuruncuAcik) } },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text("Vazgeç") } },
        )
    }
}

// ── İNDİRMELER ───────────────────────────────────────────────────────────────

fun boyutYaz(b: Long): String = when {
    b < 0 -> "?"
    b < 1024 -> "$b B"
    b < 1024 * 1024 -> "%.0f KB".format(b / 1024.0)
    b < 1024L * 1024 * 1024 -> "%.1f MB".format(b / 1048576.0)
    else -> "%.2f GB".format(b / 1073741824.0)
}.replace('.', ',')

@Composable
private fun ColumnScope.IndirmelerPaneli(e: MainActivity, ui: ArayuzDurumu) {
    val y = e.app.indirmeler
    PanelBasligi("İndirmeler", ui)
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            val kullanilan = remember(y.liste.size, y.surenSayisi) { y.kullanilan() }
            val bos = remember { y.bostaAlan() }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row {
                    Text("Gezer klasörü", color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("${boyutYaz(kullanilan)} · ${boyutYaz(bos)} boş", color = Renk.Soluk, fontSize = 13.sp)
                }
                LinearProgressIndicator(progress = { (kullanilan.toFloat() / (kullanilan + bos).coerceAtLeast(1)).coerceIn(0.01f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp), color = Renk.Soluk, trackColor = Renk.Panel2, drawStopIndicator = {})
            }
        }
        item {
            AnahtarSatiri("Yüzen indirme simgesi", "İndirme sürerken sayfanın üstünde ilerlemeyi gösterir; sürükleyip kenara taşıyabilirsin.",
                e.app.ayarlar.indirmeSimgesi) { e.app.ayarlar.indirmeSimgesiSec(it) }
        }
        if (y.liste.isEmpty()) item {
            Text("Henüz indirme yok. Sayfalardan indirdiğin dosyalar burada toplanır.", color = Renk.Soluk,
                fontSize = 15.sp, modifier = Modifier.padding(8.dp))
        }
        items(y.liste, key = { it.id }) { IndirmeSatiri(e, it) }
    }
}

@Composable
private fun IndirmeSatiri(e: MainActivity, i: Indirme) {
    val y = e.app.indirmeler
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.Panel).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(Renk.Panel2), contentAlignment = Alignment.Center) {
                Text(i.uzanti.ifBlank { "?" }, color = Renk.Yazi, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text(i.dosyaAdi, color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                val bilgi = when (i.durum) {
                    Durum.SURUYOR -> "${boyutYaz(i.inen)} / ${boyutYaz(i.toplam)} · ${boyutYaz(i.hiz)}/sn"
                    Durum.DURAKLADI -> "Duraklatıldı · ${boyutYaz(i.inen)} / ${boyutYaz(i.toplam)}"
                    Durum.HATA -> "Hata: ${i.hata ?: "bilinmiyor"}"
                    Durum.BITTI -> "${boyutYaz(i.toplam)} · ${alanAdi(i.kaynak).ifBlank { alanAdi(i.adres) }} · " +
                        DateFormat.format("d MMM HH:mm", i.zaman)
                }
                Text(bilgi, color = if (i.durum == Durum.HATA) Renk.TuruncuAcik else Renk.Soluk, fontSize = 12.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (i.durum == Durum.SURUYOR || i.durum == Durum.DURAKLADI) {
            if (i.toplam > 0) LinearProgressIndicator(progress = { i.inen.toFloat() / i.toplam }, Modifier.fillMaxWidth().height(6.dp),
                color = if (i.durum == Durum.SURUYOR) Renk.Yazi else Renk.Pasif, trackColor = Renk.Panel2, drawStopIndicator = {})
            else if (i.durum == Durum.SURUYOR) LinearProgressIndicator(Modifier.fillMaxWidth().height(6.dp), color = Renk.Yazi, trackColor = Renk.Panel2)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            @Composable fun d(metin: String, eylem: () -> Unit) = TextButton(onClick = eylem) { Text(metin, color = Renk.Yazi) }
            when (i.durum) {
                Durum.SURUYOR -> { d("Duraklat") { y.duraklat(i) }; d("İptal") { y.iptal(i) } }
                Durum.DURAKLADI, Durum.HATA -> { d("Sürdür") { y.surdur(i) }; d("İptal") { y.iptal(i) } }
                Durum.BITTI -> {
                    if (i.uzanti.equals("mht", true)) d("Aç") { e.motor.arsivAc(y.dosya(i)); e.ui.panel = Panel.YOK }
                    else if (i.pdfMi) {
                        d("Aç") { e.pdfAc(i.dosyaAdi); e.ui.panel = Panel.YOK }
                        d("Dışarıda") { e.disariAc(y.acmaNiyeti(i)) }
                    }
                    else d("Aç") { e.disariAc(y.acmaNiyeti(i)) }
                    // Belgeler (UDF, PDF, Word...) Folio'da açılır: önizleme, düzenleme, PDF'e çevirme.
                    val folio = remember { e.folioPaketi() }
                    if (folio != null && i.uzanti.lowercase() in FOLIO_TURLERI) d("Folio'da aç") { e.disariAc(y.acmaNiyeti(i, folio)) }
                    d("Paylaş") { e.disariAc(y.paylasmaNiyeti(i)) }
                    d("Telefona kopyala") {
                        e.bildir(if (y.ortakKlasoreKopyala(i)) "İndirilenler/Gezer klasörüne kopyalandı." else "Kopyalanamadı.")
                    }
                    Spacer(Modifier.weight(1f))
                    IkonDugme(Icons.Filled.Delete, "Sil", { y.sil(i) }, renk = Renk.Soluk, boyut = 40.dp)
                }
            }
        }
    }
}

// ── ŞİFRE KASASI ─────────────────────────────────────────────────────────────

@Composable
private fun ColumnScope.KasaPaneli(e: MainActivity, ui: ArayuzDurumu) {
    val kasa = e.app.kasa
    var ara by remember { mutableStateOf("") }
    var acilan by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var silinecek by remember { mutableStateOf<Kayit?>(null) }
    // Panel kapanınca görünen şifre bellekten düşer.
    LaunchedEffect(Unit) { acilan = null }
    PanelBasligi("Şifre kasası", ui)
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            val kilitli = !kasa.kullanilabilir()
            Text(
                if (kilitli) "Kasayı kullanmak için telefonda ekran kilidi (PIN, desen ya da parmak izi) açık olmalı."
                else "Şifreler yalnız bu telefonda, parmak izi ya da ekran kilidiyle açılan bir anahtarla şifreli durur. " +
                    "Kasa açıldıktan 5 dakika sonra kendiliğinden kilitlenir.",
                color = if (kilitli) Renk.TuruncuAcik else Renk.Soluk, fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel).padding(14.dp),
            )
        }
        item { AramaKutusu(ara, { ara = it }, "Site veya kullanıcı adı", Modifier.fillMaxWidth()) }
        val liste = kasa.kayitlar.filter { ara.isBlank() || it.koken.contains(ara, true) || it.kullanici.contains(ara, true) }
            .sortedBy { alanAdi(it.koken) }
        if (liste.isEmpty()) item {
            Text(if (kasa.kayitlar.isEmpty()) "Kasa boş. Bir sitede giriş yaptığında Gezer kaydetmeyi önerir." else "Eşleşen giriş yok.",
                color = Renk.Soluk, fontSize = 15.sp, modifier = Modifier.padding(8.dp))
        }
        items(liste, key = { it.id }) { k ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel).padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Renk.Panel2), contentAlignment = Alignment.Center) {
                    Text(alanAdi(k.koken).firstOrNull()?.uppercase() ?: "?", color = Renk.Yazi, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f)) {
                    Text(alanAdi(k.koken), color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(k.kullanici.ifBlank { "(kullanıcı adı yok)" }, color = Renk.Soluk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sifre = acilan?.takeIf { it.first == k.id }?.second
                    Text(sifre ?: "••••••••", color = if (sifre != null) Renk.Yazi else Renk.Soluk, fontSize = 13.sp,
                        fontFamily = if (sifre != null) FontFamily.Monospace else FontFamily.Default)
                }
                val gorunur = acilan?.first == k.id
                IkonDugme(if (gorunur) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (gorunur) "Şifreyi gizle" else "Şifreyi göster", {
                    if (gorunur) acilan = null
                    else kasa.kilitliIs(e, "${alanAdi(k.koken)} şifresini göster", e::bildir) { acilan = k.id to kasa.coz(k) }
                }, boyut = 40.dp, renk = Renk.Soluk)
                IkonDugme(Icons.Filled.ContentCopy, "Şifreyi kopyala", {
                    kasa.kilitliIs(e, "${alanAdi(k.koken)} şifresini kopyala", e::bildir) {
                        e.motor.kopyala(kasa.coz(k), hassas = true); e.bildir("Şifre kopyalandı.")
                    }
                }, boyut = 40.dp, renk = Renk.Soluk)
                IkonDugme(Icons.Filled.Delete, "Sil", { silinecek = k }, boyut = 40.dp, renk = Renk.Soluk)
            }
        }
    }
    silinecek?.let { k ->
        GezerUyariPenceresi(
            onDismissRequest = { silinecek = null },
            title = { Text("Giriş silinsin mi?") },
            text = { Text("${alanAdi(k.koken)} · ${k.kullanici.ifBlank { "kullanıcı adı yok" }}\nBu işlem geri alınamaz.") },
            confirmButton = { TextButton(onClick = { kasa.sil(k); silinecek = null }) { Text("Sil", color = Renk.TuruncuAcik) } },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text("Vazgeç") } },
        )
    }
}

// ── YER İMLERİ ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColumnScope.YerImleriPaneli(e: MainActivity, ui: ArayuzDurumu) {
    val yi = e.app.yerImleri
    val s = e.sekmeler.odakta
    PanelBasligi("Yer imleri", ui) {
        TextButton(onClick = { e.yerImiAktar() }) { Text("İçe aktar", color = Renk.Yazi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
    }
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val adres = s?.adres.orEmpty()
        if (adres.startsWith("http") && !yi.kayitli(adres)) item {
            Button(onClick = { yi.ekle(s?.gorunenBaslik.orEmpty(), adres) }, modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Renk.Yazi, contentColor = Renk.Murekkep)) { Text("Bu sayfayı ekle: ${gorunenAdres(adres).take(40)}") }
        }
        if (yi.liste.isEmpty()) item {
            Text(
                "Chrome yer imlerini getirmek için: bilgisayarda Chrome › Yer işaretleri yöneticisi › ⋮ › " +
                    "Yer işaretlerini dışa aktar. Çıkan .html dosyasını telefona gönder, sonra burada \"İçe aktar\". " +
                    "Edge, Firefox ve Samsung Internet'in dışa aktardığı dosya da olur.",
                color = Renk.Soluk, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel).padding(14.dp),
            )
        }
        yi.liste.groupBy { it.klasor }.forEach { (klasor, imler) ->
            if (klasor.isNotBlank()) item(key = "k:$klasor") {
                Text(klasor, color = Renk.Soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 10.dp, start = 4.dp))
            }
            items(imler, key = { "y:" + it.adres }) { im ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel)
                        .combinedClickable(
                            onClick = { (s ?: e.sekmeler.yeni()).let { e.sekmeler.ac(it, im.adres) }; ui.panel = Panel.YOK },
                            onLongClick = { e.sekmeler.yeni(im.adres); ui.panel = Panel.YOK },
                            onLongClickLabel = "Yeni sekmede aç",
                        )
                        .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val ikon = e.app.ikonlar.ikon(im.adres)
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(if (ikon != null) Color.White else Renk.Panel2), contentAlignment = Alignment.Center) {
                        if (ikon != null) androidx.compose.foundation.Image(ikon, null, Modifier.size(24.dp))
                        else Text(alanAdi(im.adres).firstOrNull()?.uppercase() ?: "?", color = Renk.Yazi, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(im.baslik, color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(alanAdi(im.adres), color = Renk.Soluk, fontSize = 12.sp, maxLines = 1)
                    }
                    IkonDugme(Icons.Filled.Delete, "Yer imini sil", { yi.cikar(im.adres) }, boyut = 40.dp, renk = Renk.Soluk)
                }
            }
        }
    }
}

// ── YENİ SEKME SAYFASI (Opera tarzı) ─────────────────────────────────────────

/**
 * Yeni sekme: duvar kâğıdı, üstte arama kutusu, altında yuvarlak sık
 * kullanılanlar ve "+". Sağ altta Görünüm düğmesi. Duvar kâğıdı kökte
 * çiziliyorsa (tek bölme) burada çizilmez; yan bölmede kendi alanına çizilir.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun BaslangicSayfasi(e: MainActivity, sekme: Sekme, modifier: Modifier) {
    val a = e.app.ayarlar
    if (sekme.gizli) { GizliBaslangic(modifier); return }
    var kisayolEkle by remember(sekme.id) { mutableStateOf(false) }
    var duzenlenen by remember(sekme.id) { mutableStateOf<YerImi?>(null) }
    if (kisayolEkle) KisayolPenceresi(e) { kisayolEkle = false }
    duzenlenen?.let { im -> KisayolPenceresi(e, duzenlenecek = im) { duzenlenen = null } }
    val kokte = LocalDuvarKokte.current
    Box(modifier.background(if (kokte) androidx.compose.ui.graphics.Color.Transparent else Renk.Murekkep)) {
        if (!kokte && a.duvarVar) DuvarKagidi(a, Modifier.fillMaxSize())
        val palet = if (a.duvarVar) camPaleti(a) else LocalPalet.current
        CompositionLocalProvider(LocalPalet provides palet) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val genis = maxWidth >= 600.dp
                val sutun = if (genis) 6 else 4
                if (LocalSadeAnaSayfa.current) {
                    SadeAnaSayfa(e, sekme, genis, maxHeight, { kisayolEkle = true }, { duzenlenen = it })
                    return@BoxWithConstraints
                }
                if (a.yeniAnaSayfa) {
                    YeniAnaSayfa(e, sekme, genis, sutun, { kisayolEkle = true }, { duzenlenen = it })
                    return@BoxWithConstraints
                }
                val ustBosluk = maxHeight * 0.14f
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Arama alttaki şeritten yapılır (Safari gibi); burada yalnız kısayollar.
                    Spacer(Modifier.height(ustBosluk))
                    val genislik = Modifier.widthIn(max = 640.dp).fillMaxWidth()
                    AramaKutusu(e, genislik)
                    Spacer(Modifier.height(28.dp))
                    e.guncelleyici.yeni?.let { GuncellemeKarti(e, it, genislik.padding(bottom = 12.dp)) }
                    VarsayilanKarti(e, genislik.padding(bottom = 12.dp))
                    SikSiteOnerisi(e, genislik.padding(bottom = 12.dp))
                    // Kayıtlı sekme çiftleri: tek dokunuşla iki bölmeli düzen geri gelir.
                    CalismaAlanlari(e, kaydedilebilir = false, kapat = {}, modifier = genislik.padding(bottom = 16.dp))
                    Spacer(Modifier.height(8.dp))
                    AnaSayfaKisayollari(e, sekme, sutun, sutun * 3 - 1, genislik,
                        { kisayolEkle = true }, { duzenlenen = it })
                    Spacer(Modifier.height(32.dp))
                    KaldiginYer(e, sekme, genislik)
                    DigerCihazlarda(e, genislik.padding(top = 24.dp))
                    Spacer(Modifier.height(96.dp))
                }
                IkonDugme(Icons.Filled.Palette, "Ayarlar: tema, arka plan, bağlantılar", { e.ui.panel = Panel.GORUNUM },
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp), renk = Renk.Soluk, boyut = 44.dp)
            }
        }
    }
}

private enum class AnaSayfaBolumu { SON_SEKMELER, CALISMA_ALANLARI }

@Composable
private fun SadeAnaSayfa(
    e: MainActivity, sekme: Sekme, genis: Boolean, yukseklik: androidx.compose.ui.unit.Dp,
    ekle: () -> Unit, duzenle: (YerImi) -> Unit,
) {
    val sonSekmeler = KaldiginYerSekmeleri(e, sekme).take(if (genis) 2 else 1)
    val alanVar = e.sekmeler.ciftler.isNotEmpty()
    var acikBolum by remember(sekme.id) { mutableStateOf<AnaSayfaBolumu?>(null) }
    var tumKisayollar by remember(sekme.id) { mutableStateOf(false) }
    val sutun = if (genis) 5 else 4
    val sinir = if (tumKisayollar) sutun * 3 - 1 else sutun - 1
    val kisayolSayisi = minOf(e.app.yerImleri.liste.size, sinir) + 1
    val doluSutun = minOf(sutun, kisayolSayisi)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 540.dp).fillMaxWidth()
                .padding(top = (yukseklik * 0.07f).coerceIn(20.dp, 68.dp), bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Icon(painterResource(R.drawable.ic_pusula), null, Modifier.size(25.dp), tint = Renk.Yazi)
                Text("Gezer", Modifier.weight(1f), color = Renk.Yazi, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                IkonDugme(Icons.Filled.Palette, "Görünüm ayarları", { e.ui.panel = Panel.GORUNUM },
                    boyut = 44.dp, renk = Renk.Yazi)
            }
            GezerTema(e.koyuTema) {
                AdresCubugu(e, sekme, Modifier.fillMaxWidth(), yukseklik = 60.dp, anaSayfada = true,
                    zemin = Renk.Panel.copy(alpha = 0.94f))
            }
            AnaSayfaKisayollari(e, sekme, doluSutun, sinir,
                Modifier.widthIn(max = (doluSutun * 98).dp).fillMaxWidth(), ekle, duzenle, sade = true)
            if (e.app.yerImleri.liste.size >= sutun) {
                TextButton(onClick = { tumKisayollar = !tumKisayollar }) {
                    Text(if (tumKisayollar) "Daha az kısayol" else "Tüm kısayollar", color = Renk.Yazi)
                }
            }
            if (sonSekmeler.isNotEmpty() || alanVar) {
                Row(
                    Modifier.widthIn(max = if (sonSekmeler.isNotEmpty() && alanVar) 500.dp else 268.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (sonSekmeler.isNotEmpty()) {
                        val bolum = AnaSayfaBolumu.SON_SEKMELER
                        AnaSayfaAcmaDugmesi("Kaldığın yerden", Icons.Filled.History, acikBolum == bolum, Modifier.weight(1f)) {
                            acikBolum = if (acikBolum == bolum) null else bolum
                        }
                    }
                    if (alanVar) {
                        val bolum = AnaSayfaBolumu.CALISMA_ALANLARI
                        AnaSayfaAcmaDugmesi("Çalışma alanları", Icons.Filled.VerticalSplit, acikBolum == bolum, Modifier.weight(1f)) {
                            acikBolum = if (acikBolum == bolum) null else bolum
                        }
                    }
                }
                when (acikBolum) {
                    AnaSayfaBolumu.SON_SEKMELER -> if (sonSekmeler.isNotEmpty()) {
                        DevamKartlari(e, sekme, sonSekmeler, genis, true, Modifier.fillMaxWidth(), baslikGoster = false)
                    }
                    AnaSayfaBolumu.CALISMA_ALANLARI -> CalismaAlanlari(e, false, {}, Modifier.fillMaxWidth(),
                        anaSayfada = true, kompakt = true, baslikGoster = false)
                    null -> Unit
                }
            }
            SikSiteOnerisi(e, Modifier.fillMaxWidth(), kompakt = true)
            e.guncelleyici.yeni?.let { GuncellemeKarti(e, it, Modifier.fillMaxWidth()) }
            VarsayilanKarti(e, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AnaSayfaAcmaDugmesi(
    ad: String, ikon: androidx.compose.ui.graphics.vector.ImageVector, acik: Boolean,
    modifier: Modifier, dokun: () -> Unit,
) {
    val sekil = RoundedCornerShape(17.dp)
    Row(modifier.heightIn(min = 58.dp).clip(sekil).background(if (acik) Renk.Panel2 else Renk.Panel)
        .border(1.dp, if (acik) Renk.Yazi.copy(alpha = 0.48f) else Renk.Cizgi, sekil)
        .clickable(role = Role.Button, onClick = dokun).padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(ikon, null, Modifier.size(19.dp), tint = Renk.Yazi)
        Text(ad, Modifier.weight(1f), color = Renk.Yazi, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2)
        Icon(Icons.Filled.ExpandMore, if (acik) "Açık" else null,
            Modifier.size(16.dp).rotate(if (acik) 180f else 0f), tint = Renk.Soluk)
    }
}

@Composable
private fun YeniAnaSayfa(
    e: MainActivity, sekme: Sekme, genis: Boolean, sutun: Int,
    ekle: () -> Unit, duzenle: (YerImi) -> Unit,
) {
    val sonSekmeler = KaldiginYerSekmeleri(e, sekme).take(if (genis) 2 else 1)
    val ciftVar = e.sekmeler.ciftler.isNotEmpty()
    var tumKisayollar by remember(sekme.id) { mutableStateOf(false) }
    val sinir = if (tumKisayollar) sutun * 3 - 1 else sutun - 1
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(top = 10.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(R.drawable.ic_pusula), null, Modifier.size(28.dp), tint = Renk.Yazi)
                Text("Gezer", Modifier.weight(1f), color = Renk.Yazi,
                    fontSize = 24.sp, fontWeight = FontWeight.Bold)
                IkonDugme(Icons.Filled.Palette, "Görünüm ayarları", { e.ui.panel = Panel.GORUNUM },
                    renk = Renk.Yazi, boyut = 44.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AnaSayfaBolumBasligi("Kısayollar") {
                    if (e.app.yerImleri.liste.size >= sutun) {
                        TextButton(onClick = { tumKisayollar = !tumKisayollar }) {
                            Text(if (tumKisayollar) "Daha az" else "Daha fazla", color = Renk.Soluk)
                        }
                    }
                }
                AnaSayfaKisayollari(e, sekme, sutun, sinir, Modifier.fillMaxWidth(), ekle, duzenle)
            }
            if (genis && sonSekmeler.isNotEmpty() && ciftVar) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    DevamKartlari(e, sekme, sonSekmeler, genis, false, Modifier.weight(1.2f))
                    CalismaAlanlari(e, false, {}, Modifier.weight(1f), anaSayfada = true)
                }
            } else {
                if (sonSekmeler.isNotEmpty()) DevamKartlari(e, sekme, sonSekmeler, genis, false, Modifier.fillMaxWidth())
                CalismaAlanlari(e, false, {}, Modifier.fillMaxWidth(), anaSayfada = true)
            }
            DigerCihazlarda(e, Modifier.fillMaxWidth())
            e.guncelleyici.yeni?.let { GuncellemeKarti(e, it, Modifier.fillMaxWidth()) }
            VarsayilanKarti(e, Modifier.fillMaxWidth())
            SikSiteOnerisi(e, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AnaSayfaBolumBasligi(ad: String, eylem: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(ad, Modifier.weight(1f), color = Renk.Yazi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        eylem()
    }
}

@Composable
private fun DevamKartlari(
    e: MainActivity, buSekme: Sekme, liste: List<Sekme>, genis: Boolean, kompakt: Boolean, modifier: Modifier,
    baslikGoster: Boolean = true,
) {
    val y = e.sekmeler
    val sekmeIdleri = liste.map { it.id }
    val konumlar = remember { mutableMapOf<Long, LayoutCoordinates>() }
    var kaynakId by remember { mutableStateOf<Long?>(null) }
    var hedefId by remember { mutableStateOf<Long?>(null) }
    val titresim = LocalHapticFeedback.current

    val goster: @Composable (Sekme, Modifier) -> Unit = { s, boyut ->
        var menu by remember(s.id) { mutableStateOf(false) }
        val yaninaAcVar = y.sekmeler.any { it.id != s.id && !it.gizli && !it.baslangicSayfasi }
        val surukle = if (genis && liste.size > 1) {
            DisposableEffect(s.id) { onDispose { konumlar.remove(s.id) } }
            Modifier.onGloballyPositioned { konumlar[s.id] = it }
                .pointerInput(s.id, sekmeIdleri) {
                    fun suruklemeyiBitir() { kaynakId = null; hedefId = null }
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            titresim.performHapticFeedback(HapticFeedbackType.LongPress)
                            kaynakId = s.id
                        },
                        onDrag = { degisim, _ ->
                            degisim.consume()
                            val kaynak = konumlar[s.id]?.takeIf { it.isAttached }
                            val nokta = kaynak?.localToRoot(degisim.position)
                            hedefId = konumlar.entries.firstOrNull { (id, konum) ->
                                id != s.id && nokta != null && konum.isAttached && konum.boundsInRoot().contains(nokta)
                            }?.key
                        },
                        onDragEnd = {
                            val hedef = hedefId?.let(y::bul)
                            suruklemeyiBitir()
                            if (hedef != null) y.ikiSekmeyiYerlestir(hedef, s, sagOdakli = true)
                        },
                        onDragCancel = { suruklemeyiBitir() },
                    )
                }
        } else Modifier
        val hedef = hedefId == s.id
        val sekil = RoundedCornerShape(14.dp)
        val kart = boyut.then(surukle).clip(sekil).background(if (hedef) Renk.Panel2 else Renk.Panel)
            .border(if (hedef) 2.dp else 1.dp, if (hedef || kaynakId == s.id) Renk.Yazi else Renk.Cizgi, sekil)
            .clickable(role = Role.Button) { KaldiginYeriAc(e, buSekme, s) }
            .padding(start = if (kompakt) 8.dp else 10.dp, end = if (kompakt && yaninaAcVar) 2.dp else 10.dp,
                top = if (kompakt) 6.dp else 10.dp, bottom = if (kompakt) 6.dp else 10.dp)
        val eylem: @Composable () -> Unit = {
            if (yaninaAcVar) Box {
                IkonDugme(Icons.Filled.MoreVert, "${s.gorunenBaslik}: sekme işlemleri", { menu = true },
                    boyut = 44.dp, renk = Renk.Soluk)
                CamMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Yanına aç…") }, leadingIcon = { Icon(Icons.Filled.VerticalSplit, null) },
                        onClick = { menu = false; e.ui.yaninaSekmeSec = s.id; e.ui.panel = Panel.SEKMELER })
                }
            }
        }
        if (kompakt || !genis) {
            Row(kart, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val onizleme = if (kompakt) Modifier.width(70.dp).height(42.dp) else Modifier.fillMaxWidth(0.33f).height(76.dp)
                SekmeOnizlemesi(e, s, onizleme.clip(RoundedCornerShape(8.dp)))
                Column(Modifier.weight(1f)) { DevamKartYazisi(s, kompakt) }
                if (yaninaAcVar) eylem()
                else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp), tint = Renk.Soluk)
            }
        } else {
            Column(kart, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val boy = (maxWidth / 1.65f).coerceIn(92.dp, 190.dp)
                    SekmeOnizlemesi(e, s, Modifier.fillMaxWidth().height(boy).clip(RoundedCornerShape(9.dp)))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { DevamKartYazisi(s, false) }
                    eylem()
                }
            }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (baslikGoster) AnaSayfaBolumBasligi("Kaldığın yerden") {
            TextButton(onClick = sekmeleriAc(e)) { Text("Tüm sekmeler", color = Renk.Soluk) }
        }
        if (kompakt) {
            liste.forEach { s -> androidx.compose.runtime.key(s.id) { goster(s, Modifier.fillMaxWidth()) } }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                liste.forEach { s ->
                    val boyut = if (genis && liste.size == 1) Modifier.widthIn(max = 360.dp).fillMaxWidth()
                        else Modifier.weight(1f)
                    androidx.compose.runtime.key(s.id) { goster(s, boyut) }
                }
            }
        }
    }
}

@Composable
private fun DevamKartYazisi(s: Sekme, kompakt: Boolean) {
    Text(s.gorunenBaslik, color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (!kompakt && !s.gorunenBaslik.equals(s.alan, ignoreCase = true)) {
        Text(s.alan, color = Renk.Soluk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnaSayfaKisayollari(
    e: MainActivity, sekme: Sekme, sutun: Int, sinir: Int, modifier: Modifier,
    ekle: () -> Unit, duzenle: (YerImi) -> Unit, sade: Boolean = false,
) {
    val imler = e.app.yerImleri.liste.take(sinir)
    FlowRow(
        modifier,
        maxItemsInEachRow = sutun,
        verticalArrangement = Arrangement.spacedBy(if (sade) 14.dp else 18.dp),
    ) {
        imler.forEach { im ->
            androidx.compose.runtime.LaunchedEffect(im.adres) { e.app.ikonlar.siteIcin(im.adres) }
            var menu by remember { mutableStateOf(false) }
            Box(Modifier.weight(1f)) {
                HizliErisim(alanAdi(im.adres).firstOrNull()?.uppercase() ?: "?", im.baslik.ifBlank { alanAdi(im.adres) },
                    Modifier.fillMaxWidth(),
                    onClick = { e.sekmeler.ac(sekme, im.adres) },
                    onLongClick = { menu = true },
                    ikon = e.app.ikonlar.ikon(im.adres), sade = sade)
                CamMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Yeni sekmede aç") }, leadingIcon = { Icon(Icons.Filled.Add, null) },
                        onClick = { menu = false; e.sekmeler.yeni(im.adres, goster = false); e.bildir("Arka planda açıldı") })
                    DropdownMenuItem(text = { Text("Düzenle") }, leadingIcon = { Icon(Icons.Filled.Edit, null) },
                        onClick = { menu = false; duzenle(im) })
                    DropdownMenuItem(text = { Text("Sil") }, leadingIcon = { Icon(Icons.Filled.Delete, null) },
                        onClick = { menu = false; e.app.yerImleri.cikar(im.adres); e.bildir("${im.baslik.ifBlank { alanAdi(im.adres) }} kaldırıldı") })
                }
            }
        }
        HizliErisim("+", "Ekle", Modifier.weight(1f), onClick = ekle, onLongClick = null, sade = sade)
        repeat((sutun - (imler.size + 1) % sutun) % sutun) { Spacer(Modifier.weight(1f)) }
    }
}

/**
 * Yeni sekmedeki "+": kısayol ekler (yer imi olarak). Adres yazılır ya da açık
 * sekmelerden / son gezilenlerden biri seçilir; ad boşsa sitenin adı kullanılır.
 * `duzenlenecek` verilirse aynı pencere düzenleme için açılır.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KisayolPenceresi(e: MainActivity, duzenlenecek: com.erkanoz.gezer.yerimi.YerImi? = null, kapat: () -> Unit) {
    val yi = e.app.yerImleri
    var adres by remember { mutableStateOf(duzenlenecek?.adres?.removePrefix("https://")?.removeSuffix("/").orEmpty()) }
    var ad by remember { mutableStateOf(duzenlenecek?.baslik.orEmpty()) }
    val odak = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(150); runCatching { odak.requestFocus() } }
    fun ekliDegil(a: String) = yi.liste.none { alanAdi(it.adres) == alanAdi(a) && it.adres.trimEnd('/') == a.trimEnd('/') }
    // Açık sekmeler: tam sayfa adresiyle (ör. bir dava sayfası), başlığıyla.
    val acikSekmeler = remember {
        e.sekmeler.sekmeler.filter { !it.gizli && it.adres.startsWith("http") }
            .distinctBy { it.adres }.filter { ekliDegil(it.adres) }.take(6)
    }
    val oneriler = remember {
        e.app.gecmis.liste.asSequence()
            .distinctBy { alanAdi(it.adres) }
            .filter { k -> alanAdi(k.adres).isNotBlank() && yi.liste.none { alanAdi(it.adres) == alanAdi(k.adres) } }
            .filter { k -> acikSekmeler.none { alanAdi(it.adres) == alanAdi(k.adres) } }
            .take(6).toList()
    }
    val hedef = girdiyiAdreseCevir(adres).takeIf { adres.isNotBlank() && !adres.trim().contains(' ') }
    fun kaydet(a: String, b: String) {
        val baslik = b.trim().ifBlank { alanAdi(a).removePrefix("www.") }
        if (duzenlenecek != null) yi.duzenle(duzenlenecek.adres, baslik, a) else yi.ekle(baslik, a)
        e.app.ikonlar.siteIcin(a)
        kapat()
    }
    @Composable
    fun cip(metin: String, eylem: () -> Unit) = Text(metin, color = Renk.Yazi, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 220.dp).clip(RoundedCornerShape(50)).background(Renk.Panel2).clickable(onClick = eylem)
            .padding(horizontal = 12.dp, vertical = 7.dp))
    GezerUyariPenceresi(
        onDismissRequest = kapat,
        title = { Text(if (duzenlenecek != null) "Kısayolu düzenle" else "Kısayol ekle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.OutlinedTextField(value = adres, onValueChange = { adres = it.take(500) }, singleLine = true,
                    label = { Text("Adres") }, placeholder = { Text("ör. mevzuat.gov.tr") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().focusRequester(odak))
                androidx.compose.material3.OutlinedTextField(value = ad, onValueChange = { ad = it.take(40) }, singleLine = true,
                    label = { Text("Ad (isteğe bağlı)") }, modifier = Modifier.fillMaxWidth())
                if (duzenlenecek == null && acikSekmeler.isNotEmpty()) {
                    Text("Açık sekmeler", color = Renk.Soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        acikSekmeler.forEach { s ->
                            // Başlık yüklenmemişse (geri yüklenen sekme) adresin yolu da görünsün: iki Google araması karışmasın.
                            val etiket = s.baslik.ifBlank { gorunenAdres(s.adres) }
                            cip(etiket) { kaydet(s.adres, ad.ifBlank { s.baslik.ifBlank { alanAdi(s.adres) } }) }
                        }
                    }
                }
                if (duzenlenecek == null && oneriler.isNotEmpty()) {
                    Text("Son gezilenler", color = Renk.Soluk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        oneriler.forEach { k ->
                            val site = alanAdi(k.adres).removePrefix("www.")
                            cip(site) { kaydet("https://" + android.net.Uri.parse(k.adres).host + "/", ad.ifBlank { site }) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { hedef?.let { kaydet(it, ad) } }, enabled = hedef != null) { Text(if (duzenlenecek != null) "Kaydet" else "Ekle") } },
        dismissButton = { TextButton(onClick = kapat) { Text("Vazgeç") } },
    )
}

/**
 * Sık girilen ama kısayolu olmayan site için tek satırlık öneri. "Hayır" denen
 * site bir daha önerilmez; aynı anda yalnız bir öneri gösterilir.
 */
@Composable
private fun SikSiteOnerisi(e: MainActivity, modifier: Modifier, kompakt: Boolean = false) {
    val yi = e.app.yerImleri
    val a = e.app.ayarlar
    var reddedilen by remember { mutableStateOf(0) }
    val aday by remember(e, reddedilen) {
        derivedStateOf {
            e.app.gecmis.sikGirilenler().firstOrNull { k ->
                val alan = alanAdi(k.adres)
                !a.oneriReddedildi(alan) && yi.liste.none { alanAdi(it.adres) == alan }
            }
        }
    }
    val oneri = aday ?: return
    val alan = alanAdi(oneri.adres)
    androidx.compose.runtime.LaunchedEffect(alan) { e.app.ikonlar.siteIcin(oneri.adres) }
    Row(modifier.clip(RoundedCornerShape(16.dp)).background(Renk.Panel)
        .padding(start = if (kompakt) 8.dp else 14.dp, end = 4.dp, top = if (kompakt) 2.dp else 8.dp,
            bottom = if (kompakt) 2.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val ikon = e.app.ikonlar.ikon(oneri.adres)
        Box(Modifier.size(if (kompakt) 28.dp else 36.dp).clip(RoundedCornerShape(8.dp))
            .background(if (ikon != null) Color.White else Renk.Panel2), contentAlignment = Alignment.Center) {
            if (ikon != null) androidx.compose.foundation.Image(ikon, null, Modifier.size(24.dp))
            else Text(alan.firstOrNull()?.uppercase() ?: "?", color = Renk.Yazi, fontWeight = FontWeight.Bold)
        }
        if (kompakt) {
            Text("Kısayol önerisi · $alan", Modifier.weight(1f), color = Renk.Yazi, fontSize = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Column(Modifier.weight(1f)) {
                Text(alan, color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Sık giriyorsun. Kısayol olsun mu?", color = Renk.Soluk, fontSize = 12.sp, maxLines = 1)
            }
            TextButton(onClick = { a.oneriReddet(alan); reddedilen++ }) { Text("Hayır", color = Renk.Soluk) }
        }
        TextButton(onClick = { yi.ekle(alan, oneri.adres) }) { Text("Ekle", color = Renk.Yazi, fontWeight = FontWeight.SemiBold) }
        if (kompakt) IkonDugme(Icons.Filled.Close, "Bu siteyi bir daha önerme",
            { a.oneriReddet(alan); reddedilen++ }, boyut = 44.dp, renk = Renk.Soluk)
    }
}

/** Ayarlar › Varsayılan tarayıcı. */
@Composable
private fun VarsayilanSatiri(e: MainActivity) {
    val varsayilan = remember(e.varsayilanDegisti) { e.varsayilanMi() }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Varsayılan tarayıcı", color = Renk.Yazi, fontSize = 15.sp)
            Text(if (varsayilan) "Bağlantılar Gezer'de açılıyor." else "Başka uygulamalardaki bağlantılar başka tarayıcıda açılıyor.",
                color = Renk.Soluk, fontSize = 12.sp)
        }
        if (!varsayilan) TextButton(onClick = { e.varsayilanYap() }) { Text("Gezer yap", color = Renk.Yazi, fontWeight = FontWeight.SemiBold) }
    }
}

/**
 * Ayarlar › VPN: Gezer kendi VPN'ini taşımaz; telefonda açık bir VPN (önerilen:
 * Cloudflare 1.1.1.1 WARP, ücretsiz) varsa Gezer'in trafiği de ondan geçer.
 */
@Composable
private fun VpnSatiri(e: MainActivity) {
    val kurulu = remember(e.vpnAcik) { e.warpKurulu() }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Filled.VpnLock, null, tint = if (e.vpnAcik) Color(0xFF2E9D5B) else Renk.Soluk, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(if (e.vpnAcik) "VPN açık" else "VPN kapalı", color = Renk.Yazi, fontSize = 15.sp)
            Text(when {
                e.vpnAcik -> "Gezer'in trafiği telefondaki VPN'den geçiyor."
                kurulu -> "1.1.1.1 kurulu. Açıp WARP'ı başlatınca Gezer de ondan geçer."
                else -> "Ücretsiz Cloudflare 1.1.1.1 (WARP) ile bağlantını şifreleyebilirsin."
            }, color = Renk.Soluk, fontSize = 12.sp)
        }
        TextButton(onClick = { e.warpAc() }) {
            Text(if (kurulu) "1.1.1.1'i aç" else "Mağazadan yükle", color = Renk.Yazi, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Ayarlar › Güncelleme: sürüm, elle denetle, otomatik denetim anahtarı. */
@Composable
private fun GuncellemeBolumu(e: MainActivity) {
    val g = e.guncelleyici
    val a = e.app.ayarlar
    var sonuc by remember { mutableStateOf<String?>(null) }
    Text("Güncelleme", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Gezer ${com.erkanoz.gezer.BuildConfig.VERSION_NAME}" + if (com.erkanoz.gezer.BuildConfig.DEBUG) " (geliştirme)" else "",
                color = Renk.Yazi, fontSize = 15.sp)
            Text(g.durum ?: sonuc ?: "Sürümler github.com/${com.erkanoz.gezer.guncelleme.Guncelleyici.DEPO} adresinden gelir.",
                color = Renk.Soluk, fontSize = 12.sp)
        }
        val y = g.yeni
        if (y != null && !com.erkanoz.gezer.BuildConfig.DEBUG)
            TextButton(onClick = { g.kur(e) }, enabled = !g.calisiyor) { Text("${y.surum} kur", color = Renk.Yazi, fontWeight = FontWeight.SemiBold) }
        else TextButton(onClick = { g.denetle(elle = true) { sonuc = it } }, enabled = !g.calisiyor) { Text("Denetle", color = Renk.Yazi) }
    }
    AnahtarSatiri("Güncellemeleri kendiliğinden denetle",
        "Günde en çok bir kez GitHub'a yeni sürüm sorulur; yeni sürüm varsa yeni sekmede haber verilir. Kurmak için onayın gerekir.",
        a.guncellemeDenetle) { a.guncellemeDenetleSec(it) }
}

/** Yeni sekmenin üstündeki arama kutusu: dokununca alttaki adres çubuğu açılır (klavye ile). */
@Composable
private fun AramaKutusu(e: MainActivity, modifier: Modifier) {
    Row(modifier.height(56.dp).shadow(10.dp, RoundedCornerShape(28.dp), clip = false).clip(RoundedCornerShape(28.dp))
        .background(Renk.Panel2).clickable { e.ui.adreseOdaklan++ }.padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.Filled.Search, null, tint = Renk.Soluk, modifier = Modifier.size(22.dp))
        Text("Ara veya adres yaz", color = Renk.Soluk, fontSize = 16.sp, modifier = Modifier.weight(1f))
        IkonDugme(Icons.Filled.Mic, "Sesle ara", { e.sesliAra() }, boyut = 44.dp, renk = Renk.Soluk)
    }
}

/** Gezer varsayılan tarayıcı değilse bir kez sorar ("Şimdi değil" denince bir daha sormaz). */
@Composable
private fun VarsayilanKarti(e: MainActivity, modifier: Modifier) {
    val a = e.app.ayarlar
    val varsayilan = remember(e.varsayilanDegisti) { e.varsayilanMi() }
    if (varsayilan || a.varsayilanSoruldu || com.erkanoz.gezer.BuildConfig.DEBUG) return
    Row(modifier.clip(RoundedCornerShape(18.dp)).background(Renk.Panel).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Filled.Public, null, tint = Renk.Yazi, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text("Bağlantılar Gezer'de açılsın", color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Gezer'i varsayılan tarayıcı yap", color = Renk.Soluk, fontSize = 12.sp, maxLines = 1)
        }
        TextButton(onClick = { a.varsayilanSorulduSec() }) { Text("Şimdi değil", color = Renk.Soluk) }
        TextButton(onClick = { e.varsayilanYap() }) { Text("Yap", color = Renk.Yazi, fontWeight = FontWeight.SemiBold) }
    }
}

/**
 * "Kaldığın yerden": son kullanılan açık sekmeler, önizlemeleriyle yatay şerit.
 * Dokununca o sekmeye geçilir; boş yeni sekme kapanır (sekme yığılmasın).
 */
@Composable
private fun KaldiginYer(e: MainActivity, buSekme: Sekme, modifier: Modifier) {
    val liste = KaldiginYerSekmeleri(e, buSekme).take(10)
    if (liste.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Kaldığın yerden", color = Renk.Yazi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = sekmeleriAc(e)) { Text("Tüm sekmeler (${e.sekmeler.sekmeler.size})", color = Renk.Soluk, fontSize = 13.sp) }
        }
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(liste, key = { it.id }) { s ->
                Column(Modifier.width(168.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Panel)
                    .clickable { KaldiginYeriAc(e, buSekme, s) }) {
                    SekmeOnizlemesi(e, s, Modifier.fillMaxWidth().height(104.dp))
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        e.app.ikonlar.ikon(s.adres)?.let { androidx.compose.foundation.Image(it, null, Modifier.size(16.dp).clip(RoundedCornerShape(4.dp))) }
                        Text(s.gorunenBaslik, color = Renk.Yazi, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private fun KaldiginYerSekmeleri(e: MainActivity, buSekme: Sekme): List<Sekme> =
    e.sekmeler.sekmeler.filter { it.id != buSekme.id && !it.gizli && it.adres.startsWith("http") }
        .sortedByDescending { it.sonKullanim }

private fun KaldiginYeriAc(e: MainActivity, buSekme: Sekme, sekme: Sekme) {
    val y = e.sekmeler
    y.goster(sekme)
    if (buSekme.adres.isBlank() && !y.bolunmus) y.kapat(buSekme)
}

@Composable
private fun SekmeOnizlemesi(e: MainActivity, s: Sekme, modifier: Modifier) {
    Box(modifier.background(Renk.Panel2), contentAlignment = Alignment.Center) {
        val onizleme = s.onizleme
        val ikon = e.app.ikonlar.ikon(s.adres)
        when {
            onizleme != null -> androidx.compose.foundation.Image(onizleme, null, Modifier.fillMaxSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop, alignment = Alignment.TopCenter)
            ikon != null -> androidx.compose.foundation.Image(ikon, null, Modifier.size(40.dp))
            else -> Text(alanAdi(s.adres).firstOrNull()?.uppercase() ?: "?", color = Renk.Yazi, fontSize = 22.sp)
        }
    }
}

/** Yeni sürüm hazır: yeni sekmede tek satır. */
@Composable
private fun GuncellemeKarti(e: MainActivity, s: com.erkanoz.gezer.guncelleme.Surum, modifier: Modifier) {
    val g = e.guncelleyici
    Row(modifier.clip(RoundedCornerShape(18.dp)).background(Renk.Panel).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Filled.SystemUpdate, null, tint = Renk.Yazi, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text("Gezer ${s.surum} hazır", color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(g.durum ?: "Şu an ${com.erkanoz.gezer.BuildConfig.VERSION_NAME}", color = Renk.Soluk, fontSize = 12.sp, maxLines = 1)
        }
        TextButton(onClick = { g.kur(e) }, enabled = !g.calisiyor) { Text("Güncelle", color = Renk.Yazi, fontWeight = FontWeight.SemiBold) }
    }
}

/** Gizli sekmenin boş sayfası: ne olduğunu kısaca anlatır. */
@Composable
private fun GizliBaslangic(modifier: Modifier) {
    Box(modifier.background(androidx.compose.ui.graphics.Color(0xFF17151C)), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalPalet provides CamKoyuPalet) {
            Column(Modifier.widthIn(max = 460.dp).padding(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.VisibilityOff, null, tint = Renk.Yazi, modifier = Modifier.size(40.dp))
                Text("Gizli sekme", color = Renk.Yazi, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Gezdiğin sayfalar geçmişe yazılmaz; çerezler, site verileri ve girişler son gizli sekmeyi kapatınca silinir. " +
                    "Şifreler kaydedilmez, ekran görüntüsü alınamaz.", color = Renk.Soluk, fontSize = 15.sp)
                Text("İndirdiğin dosyalar ve eklediğin yer imleri kalır. Siteler, internet sağlayıcın ya da işyerin yine de görebilir.",
                    color = Renk.Soluk, fontSize = 13.sp)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HizliErisim(harf: String, ad: String, modifier: Modifier, onClick: () -> Unit, onLongClick: (() -> Unit)?,
                        ikon: androidx.compose.ui.graphics.ImageBitmap? = null, sade: Boolean = false) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Simge varsa beyaz zeminde (koyu logolar da seçilsin), yoksa baş harf.
        val sekil = RoundedCornerShape(if (sade) 23.dp else 20.dp)
        val zemin = when {
            ikon == null -> Renk.Panel2
            sade -> Color(0xFFF2EDEA)
            else -> Color.White
        }
        Box(Modifier.size(if (sade) 68.dp else 60.dp).shadow(if (ikon != null) 6.dp else 0.dp, sekil, clip = false)
            .clip(sekil).background(zemin), contentAlignment = Alignment.Center) {
            if (ikon != null) androidx.compose.foundation.Image(ikon, null, Modifier.size(if (sade) 40.dp else 36.dp).clip(RoundedCornerShape(9.dp)),
                filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
            else Text(harf, color = Renk.Yazi, fontSize = if (harf == "+") 26.sp else 20.sp, fontWeight = FontWeight.Medium)
        }
        Text(ad, color = Renk.Yazi, fontSize = if (sade) 14.sp else 12.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

/** Folio'nun açtığı belge uzantıları. */
private val FOLIO_TURLERI = setOf("udf", "pdf", "docx", "doc", "odt", "rtf", "xlsx", "txt", "md", "html")

/**
 * Alıntının kaynağına dön. Sayfa zaten açıksa o sekmeye geçip metni bulur ve oraya kayar
 * (yeniden yüklemez); değilse metne giden bağlantıyla açar — iki bölmede karşı bölmede.
 */
fun alintiyaGit(e: MainActivity, a: com.erkanoz.gezer.koleksiyon.Alinti) {
    val y = e.sekmeler
    if (PdfAdres.mi(a.adres)) { e.pdfAc(PdfAdres.ad(a.adres), PdfAdres.sayfa(a.adres)); return }
    val acik = y.sekmeler.firstOrNull { !it.gizli && (it.webView?.url ?: it.adres).substringBefore('#') == a.sayfa.substringBefore('#') }
    if (acik?.webView != null) {
        if (acik.id == y.etkinId || acik.id == y.yanId) y.bolmeyeOdaklan(acik) else y.goster(acik)
        val parca = a.metin.replace(Regex("\\s+"), " ").trim().take(80)
        acik.webView?.evaluateJavascript("(function(t){try{var s=window.getSelection();s.removeAllRanges();" +
            "if(window.find(t,false,false,true)){var r=s.getRangeAt(0).getBoundingClientRect();window.scrollBy(0,r.top-innerHeight/3);}}catch(x){}})(" +
            org.json.JSONObject.quote(parca) + ")", null)
        return
    }
    val o = y.odakta
    if (y.bolunmus && o != null && !o.gizli) y.karsiBolmedeAc(o, a.adres) else y.yeni(a.adres)
}

/** Yedek parolası: oluştururken iki kez (en az 8 karakter), geri yüklerken bir kez ve uyarıyla. */
@Composable
private fun YedekParolasi(olustur: Boolean, kapat: () -> Unit, tamam: (CharArray) -> Unit) {
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    val gecerli = if (olustur) p1.length >= 8 && p1 == p2 else p1.isNotEmpty()
    GezerUyariPenceresi(
        onDismissRequest = kapat,
        title = { Text(if (olustur) "Yedek parolası" else "Yedekten geri yükle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (olustur) "Bu parola olmadan yedek açılamaz; Gezer parolayı saklamaz. En az 8 karakter."
                    else "Şu anki ayarlar, sekmeler, yer imleri, koleksiyonlar ve geçmiş yedektekiyle DEĞİŞTİRİLİR; ardından Gezer yeniden başlar.",
                    fontSize = 14.sp)
                androidx.compose.material3.OutlinedTextField(p1, { p1 = it }, singleLine = true, label = { Text("Parola") },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password))
                if (olustur) androidx.compose.material3.OutlinedTextField(p2, { p2 = it }, singleLine = true, label = { Text("Parola (tekrar)") },
                    isError = p2.isNotEmpty() && p1 != p2,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password))
            }
        },
        confirmButton = { TextButton(onClick = { val p = p1.toCharArray(); p1 = ""; p2 = ""; kapat(); tamam(p) }, enabled = gecerli) {
            Text(if (olustur) "Dosyayı kaydet" else "Dosyayı seç")
        } },
        dismissButton = { TextButton(onClick = kapat) { Text("Vazgeç") } },
    )
}
