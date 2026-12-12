package com.erkanoz.gezer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.webkit.WebViewFeature
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.izin.SiteIzni
import com.erkanoz.gezer.sekme.Sekme
import com.erkanoz.gezer.sekme.kokeni

@Composable
internal fun SiteDenetimi(e: MainActivity, sekme: Sekme, koken: String) {
    val kapat = { e.ui.siteDenetimi = null }
    var silmeOnayi by remember(sekme.id, koken) { mutableStateOf(false) }
    val alan = koken.substringAfter("://")
    val izinler = e.app.izinler
    val izinKayitlari = izinler.liste.filter { it.koken == koken && it.tur != SiteIzni.UCUNCU_TARAF_CEREZ }
    val silinebilir = sekme.webView != null && WebViewFeature.isFeatureSupported(WebViewFeature.DELETE_BROWSING_DATA)
    GezerUyariPenceresi(
        onDismissRequest = { if (silmeOnayi) silmeOnayi = false else kapat() },
        title = { Text(if (silmeOnayi) "Site verileri silinsin mi?" else alan) },
        text = {
            if (silmeOnayi) {
                Text("$alan ve ilişkili alt alanların çerezleri, önbelleği ve yerel verileri silinir. Siteden çıkış yapabilirsin.")
            } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (koken.startsWith("https://")) "Şifreli bağlantı (HTTPS)" else "Şifrelenmemiş bağlantı (HTTP)")
                Text("Bu sayfada engellenen istek: ${sekme.engellenen}")
                if (!sekme.gizli) {
                    if (izinKayitlari.isEmpty()) Text("Hatırlanan site izni yok.")
                    izinKayitlari.forEach { izin ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${izin.turAdi} · ${if (izin.izin) "İzin verildi" else "Engellendi"}", Modifier.weight(1f))
                            TextButton(onClick = { izinler.unut(izin) }) { Text("Sıfırla") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Üçüncü taraf çerezleri", Modifier.weight(1f))
                        Switch(checked = izinler.karar(koken, SiteIzni.UCUNCU_TARAF_CEREZ) ?: true, onCheckedChange = { izin ->
                            izinler.hatirla(koken, SiteIzni.UCUNCU_TARAF_CEREZ, izin)
                            e.sekmeler.sekmeler.filter { !it.gizli && kokeni(it.adres) == koken }.forEach { s ->
                                s.webView?.let { e.motor.cerezTercihiniUygula(it, s, s.adres) }
                            }
                        })
                    }
                }
                if (!silinebilir) Text("Site verilerini silmek için bu sayfanın açık olması ve WebView desteği gerekir.")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (silmeOnayi) {
                    e.motor.siteVerisiSil(sekme, koken) { silindi ->
                        if (silindi && kokeni(sekme.adres) == koken) sekme.webView?.reload()
                        e.bildir(if (silindi) "Site verileri silindi." else "Site verileri silinemedi.")
                    }
                }
                kapat()
            }) { Text(if (silmeOnayi) "Sil" else "Kapat") }
        },
        dismissButton = {
            if (silmeOnayi || silinebilir) {
                TextButton(onClick = { silmeOnayi = !silmeOnayi }) {
                    Text(if (silmeOnayi) "Vazgeç" else "Site verilerini sil")
                }
            }
        },
    )
}
