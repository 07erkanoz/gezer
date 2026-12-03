package com.erkanoz.gezer.ui

import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.sekme.Sekme

/**
 * Küçük sekme seçici: sekme düğmesinin yanında açılan dar bir liste.
 * Açık ekranda bir sekmeyi BASILI TUTUP SÜRÜKLEMEK ekranın iki yarısını
 * bırakma alanı yapar; bırakılan yarıda sekme yan yana açılır.
 */
@Composable
fun SekmeSecici(e: MainActivity, yanYana: Boolean, altta: Boolean, kokGenislik: Int, merkezOrani: Float = 0.5f) {
    val ui = e.ui
    val y = e.sekmeler
    val surukleniyor = ui.suruklenen != null
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (!surukleniyor) Box(
            Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                ui.panel = Panel.YOK
            },
        )
        val sekil = RoundedCornerShape(18.dp)
        // Seçici, alttaki şeridin bulunduğu bölmenin ortasında açılır (yan yanayken sol ya da sağ).
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // Izgara: kapakta tam genişlik, açık ekranda bölmenin üstünde geniş bir kart.
        val genislik = minOf(maxWidth - 16.dp, 760.dp)
        val sol = (maxWidth * merkezOrani - genislik / 2).coerceIn(8.dp, maxWidth - genislik - 8.dp)
        Column(
            Modifier.align(if (altta) Alignment.BottomStart else Alignment.TopStart)
                .padding(start = sol, top = if (altta) 0.dp else 50.dp, bottom = if (altta) 74.dp else 0.dp)
                .width(genislik).heightIn(max = maxHeight * 0.78f)
                // Sürüklerken liste görünmez olur ama hareket sürsün diye ağaçta kalır.
                .graphicsLayer { alpha = if (surukleniyor) 0f else 1f }
                .shadow(14.dp, sekil).clip(sekil).background(Renk.Panel).border(1.dp, Renk.Cizgi, sekil),
        ) {
            Row(Modifier.fillMaxWidth().height(46.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Sekmeler", color = Renk.Yazi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("  ${y.sekmeler.size}", color = Renk.Soluk, fontSize = 14.sp, modifier = Modifier.weight(1f))
                if (y.kapananlar.isNotEmpty())
                    IkonDugme(Icons.Filled.Restore, "Kapanan sekmeyi aç", { y.geriAc(); ui.panel = Panel.YOK }, boyut = 40.dp, renk = Renk.Soluk)
                IkonDugme(Icons.Filled.VisibilityOff, "Yeni gizli sekme", { y.yeni(gizli = true); ui.panel = Panel.YOK }, boyut = 40.dp, renk = Renk.Soluk)
                IkonDugme(Icons.Filled.Add, "Yeni sekme", { y.yeni(); ui.panel = Panel.YOK }, boyut = 40.dp)
            }
            if (yanYana) Text("Yan yana açmak için basılı tut ve sürükle", color = Renk.Soluk, fontSize = 12.sp,
                modifier = Modifier.padding(start = 16.dp, bottom = 6.dp))
            var yeniGrupIcin by remember { mutableStateOf<Sekme?>(null) }
            val izgara = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            // Odaktaki sekme görünür olsun.
            androidx.compose.runtime.LaunchedEffect(Unit) {
                val i = y.sekmeler.filter { it.grup == null }.indexOfFirst { it.id == y.odakta?.id }
                if (i > 0) izgara.scrollToItem(i)
            }
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(150.dp),
                state = izgara,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 10.dp, end = 10.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Önce grupsuzlar, sonra her grup bir başlık altında (daraltılabilir).
                items(y.sekmeler.filter { it.grup == null }, key = { it.id }) { s ->
                    SeciciKarti(e, s, yanYana, kokGenislik) { yeniGrupIcin = s }
                }
                y.gruplar.forEach { g ->
                    val uyeler = y.sekmeler.filter { it.grup == g }
                    val kapali = g in y.kapaliGruplar
                    item(key = "grup:$g", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { GrupBasligi(e, g, uyeler.size, kapali) }
                    if (!kapali) items(uyeler, key = { it.id }) { s ->
                        SeciciKarti(e, s, yanYana, kokGenislik) { yeniGrupIcin = s }
                    }
                }
            }
            yeniGrupIcin?.let { s -> YeniGrupPenceresi({ yeniGrupIcin = null }) { ad -> y.grubaAl(s, ad); yeniGrupIcin = null } }
        }
        }
    }
}

@Composable
private fun GrupBasligi(e: MainActivity, g: String, sayi: Int, kapali: Boolean) {
    val y = e.sekmeler
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(40.dp).clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { if (kapali) y.kapaliGruplar.remove(g) else y.kapaliGruplar.add(g) }
            .padding(start = 10.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(if (kapali) Icons.Filled.ChevronRight else Icons.Filled.ExpandMore, null, tint = Renk.Soluk, modifier = Modifier.size(20.dp))
        Text(g, color = Renk.Yazi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f))
        Text("$sayi", color = Renk.Soluk, fontSize = 12.sp)
        IkonDugme(Icons.Filled.Close, "Gruptaki sekmeleri kapat", { y.grubuKapat(g) }, boyut = 34.dp, renk = Renk.Soluk)
    }
}

/** Grup seçimi: sekmenin harf yuvarlağına dokununca. */
@Composable
private fun GrupMenusu(e: MainActivity, s: Sekme, acik: Boolean, kapat: () -> Unit, yeniGrup: () -> Unit) {
    val y = e.sekmeler
    androidx.compose.material3.DropdownMenu(expanded = acik, onDismissRequest = kapat) {
        Text("Gruba al", color = Renk.Soluk, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        y.gruplar.filter { it != s.grup }.forEach { g ->
            androidx.compose.material3.DropdownMenuItem(text = { Text(g) }, onClick = { y.grubaAl(s, g); kapat() })
        }
        androidx.compose.material3.DropdownMenuItem(text = { Text("Yeni grup…") }, leadingIcon = { Icon(Icons.Filled.Add, null) },
            onClick = { kapat(); yeniGrup() })
        if (s.grup != null) androidx.compose.material3.DropdownMenuItem(text = { Text("Gruptan çıkar") }, onClick = { y.grubaAl(s, null); kapat() })
    }
}

@Composable
private fun YeniGrupPenceresi(vazgec: () -> Unit, tamam: (String) -> Unit) {
    var ad by remember { mutableStateOf("") }
    val odak = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(150); runCatching { odak.requestFocus() } }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = vazgec,
        title = { Text("Yeni grup") },
        text = {
            androidx.compose.material3.OutlinedTextField(value = ad, onValueChange = { ad = it.take(40) }, singleLine = true,
                placeholder = { Text("ör. Dava 2026/41") },
                modifier = Modifier.focusRequester(odak))
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { if (ad.isNotBlank()) tamam(ad) }, enabled = ad.isNotBlank()) { Text("Oluştur") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = vazgec) { Text("Vazgeç") } },
    )
}



/** Izgaradaki sekme kartı: sayfanın önizlemesi, simge, başlık, kapat. */
@Composable
private fun SeciciKarti(e: MainActivity, s: Sekme, yanYana: Boolean, kokGenislik: Int, yeniGrup: () -> Unit) {
    var grupMenusu by remember { mutableStateOf(false) }
    val ui = e.ui
    val y = e.sekmeler
    var konum by remember { mutableStateOf(Offset.Zero) }
    val odakta = s.id == y.odakta?.id
    val bolmede = y.bolunmus && (s.id == y.etkinId || s.id == y.yanId)
    val kilitli = s.gizli && e.gizliKilitli
    val surukle = if (!yanYana) Modifier else Modifier.pointerInput(s.id) {
        detectDragGesturesAfterLongPress(
            onDragStart = { o -> ui.suruklenen = s; ui.surukKonum = konum + o },
            onDrag = { c, d -> c.consume(); ui.surukKonum += d },
            onDragEnd = {
                y.yanYanaYerlestir(s, solda = ui.surukKonum.x < kokGenislik / 2f)
                ui.suruklenen = null
                ui.panel = Panel.YOK
            },
            onDragCancel = { ui.suruklenen = null },
        )
    }
    val sekil = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().clip(sekil)
            .background(if (s.gizli) androidx.compose.ui.graphics.Color(0xFF2A2730) else Renk.Panel2)
            .border(if (odakta) 2.dp else 0.dp, if (odakta) Renk.Yazi else androidx.compose.ui.graphics.Color.Transparent, sekil)
            .onGloballyPositioned { konum = it.positionInRoot() }
            .then(surukle)
            .clickable(role = Role.Button) { y.goster(s); ui.panel = Panel.YOK },
    ) {
        Row(Modifier.fillMaxWidth().height(40.dp).padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val ikon = if (kilitli || s.gizli) null else e.app.ikonlar.ikon(s.adres)
            Box(Modifier.size(26.dp).clip(CircleShape).background(if (ikon != null) androidx.compose.ui.graphics.Color.White else Renk.Panel)
                .then(if (s.gizli) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = "Gruba al") { grupMenusu = true }),
                contentAlignment = Alignment.Center) {
                GrupMenusu(e, s, grupMenusu, { grupMenusu = false }, yeniGrup)
                when {
                    s.gizli -> Icon(Icons.Filled.VisibilityOff, "Gizli", tint = Renk.Yazi, modifier = Modifier.size(14.dp))
                    ikon != null -> androidx.compose.foundation.Image(ikon, null, Modifier.size(16.dp))
                    else -> Text(harf(s), color = Renk.Yazi, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(if (kilitli) "Gizli sekme" else s.gorunenBaslik, color = Renk.Yazi, fontSize = 12.sp,
                fontWeight = if (odakta) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (bolmede) Icon(Icons.Filled.VerticalSplit, "Bölmede açık", tint = Renk.Soluk, modifier = Modifier.size(14.dp))
            else if (s.uyuyor) Icon(Icons.Filled.Bedtime, "Uyuyor: bellek boşaltıldı, dokununca kaldığı yerden açılır", tint = Renk.Soluk, modifier = Modifier.size(14.dp))
            IkonDugme(Icons.Filled.Close, "Sekmeyi kapat", { y.kapat(s) }, boyut = 36.dp, renk = Renk.Soluk)
        }
        Box(Modifier.fillMaxWidth().aspectRatio(0.82f).padding(start = 4.dp, end = 4.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(12.dp)).background(Renk.Panel), contentAlignment = Alignment.Center) {
            val o = s.onizleme
            when {
                kilitli -> Icon(Icons.Filled.VisibilityOff, null, tint = Renk.Soluk, modifier = Modifier.size(32.dp))
                o != null -> androidx.compose.foundation.Image(o, s.gorunenBaslik, Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop, alignment = Alignment.TopCenter)
                s.adres.isBlank() -> Icon(Icons.Filled.Add, null, tint = Renk.Soluk, modifier = Modifier.size(32.dp))
                else -> Text(s.alan.ifBlank { "?" }, color = Renk.Soluk, fontSize = 13.sp, maxLines = 2,
                    modifier = Modifier.padding(10.dp))
            }
        }
    }
}
