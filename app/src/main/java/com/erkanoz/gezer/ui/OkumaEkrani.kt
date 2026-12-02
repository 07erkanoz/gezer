package com.erkanoz.gezer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkanoz.gezer.sekme.Sekme
import org.json.JSONObject
import org.json.JSONTokener

/** Okuma modunda gösterilen sayfa metni. */
class OkumaIcerigi(val baslik: String, val site: String, val bloklar: List<Pair<Char, String>>, val toplam: Int) {
    companion object {
        /** `evaluateJavascript` sonucu: JSON kodlanmış bir dize içinde JSON. */
        fun coz(sonuc: String?): OkumaIcerigi? = runCatching {
            val ic = JSONTokener(sonuc ?: return null).nextValue() as? String ?: return null
            val o = JSONObject(ic)
            val d = o.getJSONArray("bloklar")
            val bloklar = (0 until d.length()).map { i ->
                val b = d.getJSONObject(i)
                (b.optString("t").firstOrNull() ?: 'p') to b.optString("x")
            }
            OkumaIcerigi(o.optString("baslik"), o.optString("site"), bloklar, o.optInt("toplam"))
        }.getOrNull()
    }
}

/** Okuma ayarları bütün sekmelerde ortak; uygulama açıkken akılda kalır. */
object OkumaAyari {
    var boyut by mutableFloatStateOf(19f)
    var tema by mutableIntStateOf(0)
}

private class OkumaTemasi(val ad: String, val zemin: Color, val yazi: Color, val soluk: Color, val vurgu: Color)

private val TEMALAR = listOf(
    OkumaTemasi("Açık", Color(0xFFFFFFFF), Color(0xFF1B1F26), Color(0xFF5B6573), Color(0xFF2F5BE8)),
    OkumaTemasi("Sepya", Color(0xFFF4ECD8), Color(0xFF3B2F21), Color(0xFF6E5B45), Color(0xFF9A5A1E)),
    OkumaTemasi("Koyu", Color(0xFF14181F), Color(0xFFE6E8EC), Color(0xFFAEB6C2), Color(0xFF9DB4FF)),
)

@Composable
fun OkumaEkrani(sekme: Sekme, icerik: OkumaIcerigi, modifier: Modifier = Modifier) {
    val t = TEMALAR[OkumaAyari.tema.coerceIn(0, TEMALAR.lastIndex)]
    val boyut = OkumaAyari.boyut
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val liste = androidx.compose.foundation.lazy.rememberLazyListState()
    val okunuyor = Seslendirici.caliyor && Seslendirici.sekmeId == sekme.id
    val okunan = if (okunuyor) Seslendirici.sira else -1
    // Okunan paragraf görünür kalsın (başlık 0. öğe).
    androidx.compose.runtime.LaunchedEffect(okunan) { if (okunan >= 0) liste.animateScrollToItem(okunan + 1) }
    // Okuma modu kapanınca ses de durur.
    androidx.compose.runtime.DisposableEffect(sekme.id) { onDispose { if (Seslendirici.sekmeId == sekme.id) Seslendirici.durdur() } }
    Column(modifier.background(t.zemin)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IkonDugme(Icons.Filled.Close, "Okuma modunu kapat", { sekme.okuma = null }, renk = t.yazi, boyut = 40.dp)
            Text(icerik.site, color = t.soluk, fontSize = 13.sp, modifier = Modifier.weight(1f))
            IkonDugme(if (okunuyor) Icons.Filled.Stop else Icons.Filled.RecordVoiceOver, if (okunuyor) "Sesli okumayı durdur" else "Sesli oku", {
                if (okunuyor) Seslendirici.durdur()
                else Seslendirici.baslat(ctx, sekme.id, icerik.bloklar.map { b -> b.second },
                    (liste.firstVisibleItemIndex - 1).coerceAtLeast(0))
            }, renk = t.yazi, boyut = 40.dp)
            AyarDugmesi("A−", "Yazıyı küçült", t) { OkumaAyari.boyut = (boyut - 1.5f).coerceAtLeast(13f) }
            AyarDugmesi("A+", "Yazıyı büyüt", t) { OkumaAyari.boyut = (boyut + 1.5f).coerceAtMost(32f) }
            Spacer(Modifier.width(6.dp))
            TEMALAR.forEachIndexed { i, tema ->
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(tema.zemin)
                        .border(if (i == OkumaAyari.tema) 2.5.dp else 1.dp, if (i == OkumaAyari.tema) t.vurgu else t.soluk, CircleShape)
                        .clickable(role = Role.Button) { OkumaAyari.tema = i }
                        .semantics { contentDescription = "${tema.ad} tema" },
                )
                Spacer(Modifier.width(4.dp))
            }
        }
        SelectionContainer(Modifier.weight(1f)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = liste,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item {
                    Text(icerik.baslik, color = t.yazi, fontSize = (boyut * 1.45f).sp, lineHeight = (boyut * 1.8f).sp,
                        fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif,
                        modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(bottom = 6.dp))
                    val dakika = (icerik.toplam / 1000).coerceAtLeast(1)
                    Text("Yaklaşık $dakika dk okuma", color = t.soluk, fontSize = 13.sp,
                        modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(bottom = 18.dp))
                }
                itemsIndexed(icerik.bloklar) { i, (tur, x) ->
                    val m = Modifier.widthIn(max = 680.dp).fillMaxWidth().then(
                        if (i == okunan) Modifier.clip(RoundedCornerShape(8.dp)).background(t.vurgu.copy(alpha = 0.14f)) else Modifier)
                    when (tur) {
                        'b' -> Text(x, color = t.yazi, fontSize = (boyut * 1.15f).sp, lineHeight = (boyut * 1.5f).sp,
                            fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, modifier = m.padding(top = 14.dp, bottom = 8.dp))
                        'a' -> Text(x, color = t.soluk, fontSize = boyut.sp, lineHeight = (boyut * 1.6f).sp, fontStyle = FontStyle.Italic,
                            fontFamily = FontFamily.Serif, modifier = m.padding(vertical = 8.dp).padding(start = 16.dp))
                        'l' -> Text("•  $x", color = t.yazi, fontSize = boyut.sp, lineHeight = (boyut * 1.6f).sp,
                            fontFamily = FontFamily.Serif, modifier = m.padding(bottom = 6.dp, start = 6.dp))
                        'k' -> Text(x, color = t.yazi, fontSize = (boyut * 0.8f).sp, fontFamily = FontFamily.Monospace,
                            modifier = m.padding(vertical = 8.dp).clip(RoundedCornerShape(8.dp)).background(t.soluk.copy(alpha = 0.12f)).padding(12.dp))
                        else -> Text(x, color = t.yazi, fontSize = boyut.sp, lineHeight = (boyut * 1.65f).sp,
                            fontFamily = FontFamily.Serif, modifier = m.padding(bottom = 14.dp))
                    }
                }
                item { Spacer(Modifier.height(48.dp)) }
            }
        }
    }
}

@Composable
private fun AyarDugmesi(metin: String, aciklama: String, t: OkumaTemasi, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 44.dp, height = 36.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, t.soluk.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = aciklama },
        contentAlignment = Alignment.Center,
    ) { Text(metin, color = t.yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}
