package com.erkanoz.gezer.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.material3.IconButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.esitleme.Davet
import com.erkanoz.gezer.esitleme.EslesmeKodu
import com.erkanoz.gezer.esitleme.Paylasim
import com.erkanoz.gezer.esitleme.UzakSekmeler
import com.erkanoz.gezer.sekme.alanAdi
import java.util.concurrent.Executors

// ── Ayarlar'daki giriş satırı ────────────────────────────────────────────────

@Composable
internal fun EsitlemeSatiri(e: MainActivity, ui: ArayuzDurumu) {
    val es = e.app.esitleme
    es.surum
    val m = es.motor
    val aciklama = when {
        !m.bagli -> "Yer imleri, notlar, açık sekmeler ve paylaşımlar bilgisayardaki Gezer ile. Uçtan uca şifreli."
        !m.aktif -> "Kapalı"
        else -> "${m.cihazlar.size} cihaz · " + sonEsitlemeYazisi(m.sonEsitleme)
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel).clickable { ui.panel = Panel.ESITLEME }
        .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Sync, null, tint = Renk.Yazi, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text("Eşitleme", color = Renk.Yazi, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(aciklama, color = Renk.Soluk, fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Renk.Soluk)
    }
}

private fun sonEsitlemeYazisi(zaman: Long): String {
    if (zaman <= 0) return "henüz eşitlenmedi"
    val dk = (System.currentTimeMillis() - zaman) / 60_000
    return when {
        dk < 1 -> "az önce eşitlendi"
        dk < 60 -> "$dk dk önce eşitlendi"
        dk < 24 * 60 -> "${dk / 60} sa önce eşitlendi"
        else -> java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale("tr")).format(zaman) + " eşitlendi"
    }
}

// ── Eşitleme paneli ──────────────────────────────────────────────────────────

@Composable
internal fun ColumnScope.EsitlemePaneli(e: MainActivity, ui: ArayuzDurumu) {
    val es = e.app.esitleme
    es.surum
    val m = es.motor
    var kod by remember { mutableStateOf("") }
    var tara by remember { mutableStateOf(false) }
    var davet by remember { mutableStateOf<Davet?>(null) }
    var islem by remember { mutableStateOf(false) }
    var ayril by remember { mutableStateOf(false) }

    // Dışarıdan açılan bağlantı yalnız kod alanını doldurur; katılmak için "Katıl"a basılmalı.
    LaunchedEffect(es.bekleyenKod) { es.bekleyenKod?.let { kod = it; es.bekleyenKod = null } }
    LaunchedEffect(Unit) { m.okunduSay() }

    PanelBasligi("Eşitleme", ui)
    if (tara) {
        QrTarayici(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp), kapat = { tara = false }) { okunan ->
            kod = okunan; tara = false
        }
        return
    }
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (m.hata.isNotBlank()) Text(m.hata, color = Renk.TuruncuAcik, fontSize = 13.sp)

        if (!m.bagli) {
            Text("Gezer'i bilgisayarındaki Gezer ile eşitle: yer imleri, notlar, açık sekmeler ve cihazlar arası paylaşımlar. " +
                "Veriler LifeOS sunucusu üzerinden uçtan uca şifreli gider; sunucu içeriği okuyamaz.",
                color = Renk.Soluk, fontSize = 13.sp)
            Text("Bilgisayarda Gezer › Akış › Eşitleme › \"Cihaz ekle\" ile çıkan QR kodu tara.", color = Renk.Yazi, fontSize = 14.sp)
            Button(onClick = { tara = true }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Renk.Yazi, contentColor = Renk.Murekkep)) {
                Icon(Icons.Filled.QrCodeScanner, null, Modifier.size(20.dp))
                Text("QR kodu tara", modifier = Modifier.padding(start = 8.dp))
            }
            Text("ya da eşleştirme kodunu yapıştır", color = Renk.Soluk, fontSize = 12.sp)
            KodKutusu(kod, { kod = it })
            val cozum = remember(kod) { if (kod.isBlank()) null else EslesmeKodu.coz(kod) }
            cozum?.exceptionOrNull()?.let { Text(it.message.orEmpty(), color = Renk.TuruncuAcik, fontSize = 12.sp) }
            cozum?.getOrNull()?.let { k ->
                Text("Sunucu: ${alanAdi(k.sunucu).ifBlank { k.sunucu }}. Katılınca bu telefondaki yer imleri ve notlar o halkadaki cihazlarla paylaşılır.",
                    color = Renk.Soluk, fontSize = 12.sp)
            }
            Button(onClick = {
                val k = cozum?.getOrNull() ?: return@Button
                islem = true
                es.katil(k) { r ->
                    islem = false
                    if (r.isSuccess) { kod = ""; e.bildir("Eşitlemeye katıldın.") }
                }
            }, enabled = cozum?.isSuccess == true && !islem, modifier = Modifier.fillMaxWidth()) {
                Text(if (islem) "Katılıyor…" else "Katıl")
            }
            Spacer(Modifier.height(8.dp))
            Text("Bilgisayarda Gezer yoksa", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = {
                islem = true
                es.davetOlustur { r -> islem = false; davet = r.getOrNull() }
            }, enabled = !islem) { Text("Bu telefonda yeni eşitleme kur", color = Renk.Yazi) }
        } else {
            AnahtarSatiri("Eşitleme açık", sonEsitlemeYazisi(m.sonEsitleme) +
                if (m.bekleyen > 0) " · ${m.bekleyen} paylaşım gönderilmeyi bekliyor" else "", m.aktif) { es.etkinlestir(it) }
            AnahtarSatiri("Şifreler", m.kasaUyari.ifEmpty { "Kayıtlı şifreler de halkadaki cihazlarla eşitlenir (uçtan uca şifreli). " +
                "Açarken parmak izi ya da ekran kilidi sorulur." }, es.sifreler) { ac ->
                if (ac) es.sifreleriAc(e) { e.bildir(it) } else es.sifreleriKapat()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { es.simdi() }, enabled = m.aktif && !m.calisiyor,
                    colors = ButtonDefaults.buttonColors(containerColor = Renk.Yazi, contentColor = Renk.Murekkep)) {
                    Text(if (m.calisiyor) "Eşitleniyor…" else "Şimdi eşitle")
                }
                TextButton(onClick = { islem = true; es.davetOlustur { r -> islem = false; davet = r.getOrNull() } }, enabled = !islem) {
                    Text("Cihaz ekle", color = Renk.Yazi)
                }
            }
            CihazAdi(e)

            Text("Cihazlar", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            val ben = m.baglanti?.cihaz
            m.cihazlar.forEach { c ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel)
                    .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (c.platform == "android") Icons.Filled.PhoneAndroid else Icons.Filled.Computer, null, tint = Renk.Yazi, modifier = Modifier.size(20.dp))
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(c.ad + if (c.id == ben) " (bu cihaz)" else "", color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(if (c.sonGorulme > 0) "Son görülme: " + java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale("tr")).format(c.sonGorulme) else c.platform,
                            color = Renk.Soluk, fontSize = 12.sp)
                    }
                    if (c.id == ben) TextButton(onClick = { ayril = true }) { Text("Ayrıl", color = Renk.TuruncuAcik) }
                    else IkonDugme(Icons.Filled.Delete, "${c.ad} cihazını çıkar", { es.cihazCikar(c.id) }, boyut = 36.dp, renk = Renk.Soluk)
                }
            }

            UzakSekmeListesi(e, ui, m.uzakSekmeler)

            Text("Gelen paylaşımlar", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            if (m.paylasimlar.isEmpty()) Text("Bir sayfayı diğer cihaza göndermek için menüde \"Cihaza gönder\"e dokun.", color = Renk.Soluk, fontSize = 12.sp)
            m.paylasimlar.take(50).forEach { p -> PaylasimSatiri(e, ui, p) }
            if (m.paylasimlar.isNotEmpty()) TextButton(onClick = { es.motor.paylasimlariTemizle() }) { Text("Listeyi temizle", color = Renk.Soluk) }
        }
        Spacer(Modifier.height(24.dp))
    }

    davet?.let { d -> DavetPenceresi(d) { davet = null } }
    if (ayril) GezerUyariPenceresi(
        onDismissRequest = { ayril = false },
        title = { Text("Eşitlemeden ayrılınsın mı?") },
        text = { Text("Bu telefon halkadan çıkar. Yer imleri ve notlar telefonda kalır; diğer cihazlarla eşitlenmez.") },
        confirmButton = { TextButton(onClick = { ayril = false; es.cihazCikar("") }) { Text("Ayrıl", color = Renk.TuruncuAcik) } },
        dismissButton = { TextButton(onClick = { ayril = false }) { Text("Vazgeç") } },
    )
}

@Composable
private fun KodKutusu(deger: String, degisti: (String) -> Unit) {
    BasicTextField(
        value = deger, onValueChange = degisti,
        textStyle = TextStyle(color = Renk.Yazi, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
        cursorBrush = SolidColor(Renk.Vurgu), maxLines = 4,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Renk.Panel).padding(12.dp),
        decorationBox = { ic ->
            Box { if (deger.isEmpty()) Text("gezer-esitle://katil?…", color = Renk.Pasif, fontSize = 13.sp, fontFamily = FontFamily.Monospace); ic() }
        },
    )
}

@Composable
private fun CihazAdi(e: MainActivity) {
    val es = e.app.esitleme
    var ad by remember { mutableStateOf(es.motor.cihazAdi) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Bu cihazın adı", color = Renk.Soluk, fontSize = 12.sp)
            BasicTextField(ad, { ad = it.take(60) }, singleLine = true, textStyle = TextStyle(color = Renk.Yazi, fontSize = 15.sp),
                cursorBrush = SolidColor(Renk.Vurgu),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Renk.Panel).padding(12.dp))
        }
        TextButton(onClick = { es.adDegistir(ad); e.bildir("Cihaz adı kaydedildi") },
            enabled = ad.isNotBlank() && ad.trim() != es.motor.cihazAdi) { Text("Kaydet", color = Renk.Yazi) }
    }
}

@Composable
private fun PaylasimSatiri(e: MainActivity, ui: ArayuzDurumu, p: Paylasim) {
    val zaman = remember(p.zaman) { java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale("tr")).format(p.zaman) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel)
        .clickable(enabled = p.adres.isNotEmpty() || p.metin.isNotBlank()) {
            if (p.adres.isNotEmpty()) { (e.sekmeler.odakta ?: e.sekmeler.yeni()).let { e.sekmeler.ac(it, p.adres) }; ui.panel = Panel.YOK }
            else { e.motor.kopyala(p.metin); e.bildir("Metin kopyalandı") }
        }
        .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(p.baslik.ifBlank { p.adres.ifBlank { p.metin } }, color = Renk.Yazi, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val kim = if (p.gonderen.isNotEmpty()) "${p.gonderen} gönderdi" else "Gönderildi" + if (p.alicilar.isNotEmpty()) ": " + p.alicilar.joinToString() else ""
            Text(listOfNotNull(kim, p.adres.takeIf { it.isNotEmpty() }?.let { alanAdi(it) }, zaman).joinToString(" · "),
                color = Renk.Soluk, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (p.adres.isNotEmpty() && p.metin.isNotBlank()) Text(p.metin, color = Renk.Soluk, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        IkonDugme(Icons.Filled.Close, "Listeden kaldır", { e.app.esitleme.motor.paylasimSil(p.id) }, boyut = 36.dp, renk = Renk.Soluk)
    }
}

@Composable
private fun UzakSekmeListesi(e: MainActivity, ui: ArayuzDurumu?, liste: List<UzakSekmeler>) {
    val dolu = liste.filter { it.sekmeler.isNotEmpty() }
    if (dolu.isEmpty()) return
    Text("Diğer cihazlarda kaldığın yer", color = Renk.Soluk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
    dolu.forEach { u ->
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Panel).padding(vertical = 6.dp)) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (u.platform == "android") Icons.Filled.PhoneAndroid else Icons.Filled.Computer, null, tint = Renk.Soluk, modifier = Modifier.size(16.dp))
                Text(u.ad, color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 8.dp))
                Text(sonEsitlemeYazisi(u.zaman).replace("eşitlendi", ""), color = Renk.Soluk, fontSize = 12.sp)
            }
            u.sekmeler.take(12).forEach { s ->
                Row(Modifier.fillMaxWidth().clickable {
                    e.sekmeler.yeni(s.adres); if (ui != null) ui.panel = Panel.YOK
                }.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    e.app.ikonlar.ikon(s.adres)?.let { androidx.compose.foundation.Image(it, null, Modifier.size(16.dp).clip(RoundedCornerShape(4.dp))) }
                        ?: Spacer(Modifier.size(16.dp))
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(s.baslik.ifBlank { s.adres }, color = Renk.Yazi, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(alanAdi(s.adres), color = Renk.Soluk, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
            if (u.sekmeler.size > 12) Text("+${u.sekmeler.size - 12} sekme daha", color = Renk.Soluk, fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
        }
    }
}

/** Yeni sekme sayfası: diğer cihazlarda açık sekmeler ("kaldığın yerden devam et"). */
@Composable
fun DigerCihazlarda(e: MainActivity, modifier: Modifier) {
    val es = e.app.esitleme
    es.surum
    if (!es.motor.aktif) return
    val liste = es.motor.uzakSekmeler.filter { it.sekmeler.isNotEmpty() }
    if (liste.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) { UzakSekmeListesi(e, null, liste) }
}

// ── Cihaza gönder ────────────────────────────────────────────────────────────

@Composable
fun CihazaGonderPenceresi(e: MainActivity, adres: String, baslik: String, kapat: () -> Unit) {
    val es = e.app.esitleme
    es.surum
    val ben = es.motor.baglanti?.cihaz
    val digerleri = es.motor.cihazlar.filter { it.id != ben }
    fun gonder(hedef: String, ad: String) {
        if (es.gonder(hedef, "tab", baslik, adres, "")) e.bildir("$ad cihazına gönderildi")
        kapat()
    }
    GezerUyariPenceresi(
        onDismissRequest = kapat,
        title = { Text("Cihazda aç") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(baslik.ifBlank { adres }, color = Renk.Soluk, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (digerleri.isEmpty()) Text("Halkada başka cihaz yok. Ayarlar › Eşitleme › Cihaz ekle.", color = Renk.Soluk, fontSize = 13.sp)
                if (digerleri.size > 1) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { gonder("", "Bütün") }
                    .padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Devices, null, Modifier.size(20.dp))
                    Text("Bütün cihazlarıma", Modifier.padding(start = 10.dp), fontSize = 15.sp)
                }
                digerleri.forEach { c ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { gonder(c.id, c.ad) }
                        .padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (c.platform == "android") Icons.Filled.PhoneAndroid else Icons.Filled.Computer, null, Modifier.size(20.dp))
                        Text(c.ad, Modifier.padding(start = 10.dp), fontSize = 15.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = kapat) { Text("Vazgeç") } },
    )
}

/** Öteki cihazdan gelen sekme: "<cihaz> cihazından · <başlık> · Aç". */
@Composable
fun GelenSekmeKarti(e: MainActivity, p: Paylasim, sayi: Int, modifier: Modifier, kapat: () -> Unit) {
    Row(
        modifier.padding(horizontal = 12.dp, vertical = 84.dp).widthIn(max = 520.dp).fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
            .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Devices, null, Modifier.size(20.dp), tint = Renk.Soluk)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text("${p.gonderen} cihazından" + if (sayi > 1) " · +${sayi - 1}" else "", color = Renk.Soluk, fontSize = 12.sp, maxLines = 1)
            Text(p.baslik.ifBlank { p.adres }, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TextButton(onClick = { kapat(); e.sekmeler.yeni(p.adres) }) { Text("Aç") }
        IconButton(onClick = kapat) { Icon(Icons.Filled.Close, "Kapat", Modifier.size(18.dp)) }
    }
}

// ── Davet QR'ı ───────────────────────────────────────────────────────────────

@Composable
private fun DavetPenceresi(d: Davet, kapat: () -> Unit) {
    val resim = remember(d.kod) {
        runCatching {
            val m = com.google.zxing.qrcode.QRCodeWriter().encode(d.kod, com.google.zxing.BarcodeFormat.QR_CODE, 600, 600,
                mapOf(com.google.zxing.EncodeHintType.MARGIN to 1, com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M))
            val b = android.graphics.Bitmap.createBitmap(m.width, m.height, android.graphics.Bitmap.Config.ARGB_8888)
            for (x in 0 until m.width) for (y in 0 until m.height) b.setPixel(x, y, if (m[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            b.asImageBitmap()
        }.getOrNull()
    }
    // Kod anahtarı taşır: yalnız ekranda gösterilir, kopyalanmaz ya da paylaşılmaz.
    GezerUyariPenceresi(
        onDismissRequest = kapat,
        title = { Text("Cihaz ekle") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                resim?.let { androidx.compose.foundation.Image(it, "Eşleştirme QR kodu", Modifier.size(240.dp).clip(RoundedCornerShape(12.dp)),
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.None) }
                Text("Diğer cihazda Gezer › Eşitleme › QR kodu tara. Kod 10 dakika geçerli ve tek kullanımlık. " +
                    "Kodu gören halkaya katılabilir: yalnız kendi cihazına göster.", color = Renk.Soluk, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = kapat) { Text("Kapat") } },
    )
}

// ── QR tarayıcı (CameraX + ZXing; ağ yok, Google Play hizmetleri gerekmez) ───

@Composable
private fun QrTarayici(modifier: Modifier, kapat: () -> Unit, okundu: (String) -> Unit) {
    val ctx = LocalContext.current
    val yasam = LocalLifecycleOwner.current
    var izin by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var reddedildi by remember { mutableStateOf(false) }
    val iste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { izin = it; reddedildi = !it }
    LaunchedEffect(Unit) { if (!izin) iste.launch(Manifest.permission.CAMERA) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (izin) {
            val bitti = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
            val yurutucu = remember { Executors.newSingleThreadExecutor() }
            Box(Modifier.widthIn(max = 480.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(Renk.Panel)) {
                AndroidView(factory = { c ->
                    PreviewView(c).also { onizleme ->
                        val saglayici = ProcessCameraProvider.getInstance(c)
                        saglayici.addListener({
                            val p = saglayici.get()
                            val goruntu = Preview.Builder().build().also { it.surfaceProvider = onizleme.surfaceProvider }
                            val analiz = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                            val okuyucu = com.google.zxing.qrcode.QRCodeReader()
                            analiz.setAnalyzer(yurutucu) { kare ->
                                try {
                                    if (bitti.get()) return@setAnalyzer
                                    val metin = qrCoz(okuyucu, kare)
                                    if (metin != null && metin.startsWith("gezer-esitle:", ignoreCase = true) && bitti.compareAndSet(false, true)) {
                                        ContextCompat.getMainExecutor(c).execute { okundu(metin) }
                                    }
                                } finally { kare.close() }
                            }
                            runCatching {
                                p.unbindAll()
                                p.bindToLifecycle(yasam, CameraSelector.DEFAULT_BACK_CAMERA, goruntu, analiz)
                            }
                        }, ContextCompat.getMainExecutor(c))
                    }
                }, modifier = Modifier.fillMaxSize())
            }
            DisposableEffect(Unit) {
                onDispose {
                    runCatching { ProcessCameraProvider.getInstance(ctx).get().unbindAll() }
                    yurutucu.shutdown()
                }
            }
            Text("Bilgisayardaki Gezer'in gösterdiği QR kodu çerçeveye al.", color = Renk.Soluk, fontSize = 13.sp)
        } else if (reddedildi) {
            Text("QR kodu okumak için kamera izni gerekiyor. İzin vermek istemezsen kodu yapıştırabilirsin.", color = Renk.Soluk, fontSize = 13.sp)
            TextButton(onClick = { iste.launch(Manifest.permission.CAMERA) }) { Text("Yeniden iste", color = Renk.Yazi) }
        }
        TextButton(onClick = kapat) { Text("Vazgeç", color = Renk.Yazi) }
    }
}

/** Kamera karesinin parlaklık (Y) düzleminden QR çözer. */
private fun qrCoz(okuyucu: com.google.zxing.qrcode.QRCodeReader, kare: androidx.camera.core.ImageProxy): String? {
    val duzlem = kare.planes.firstOrNull() ?: return null
    val tampon = duzlem.buffer.also { it.rewind() }
    val satir = duzlem.rowStride
    val g = kare.width; val y = kare.height
    val veri = ByteArray(g * y)
    for (r in 0 until y) {
        tampon.position(r * satir)
        tampon.get(veri, r * g, minOf(g, tampon.remaining()))
    }
    val kaynak = com.google.zxing.PlanarYUVLuminanceSource(veri, g, y, 0, 0, g, y, false)
    val ipucu = mapOf(com.google.zxing.DecodeHintType.TRY_HARDER to true)
    return listOf(kaynak, kaynak.invert()).firstNotNullOfOrNull { k ->
        runCatching { okuyucu.decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(k)), ipucu).text }
            .also { okuyucu.reset() }.getOrNull()
    }
}
