package com.erkanoz.gezer.sekme

import android.net.Uri
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.erkanoz.gezer.kasa.DoldurTeklifi
import com.erkanoz.gezer.kasa.KayitBildirimi
import com.erkanoz.gezer.uyap.UyapDonus
import com.erkanoz.gezer.ui.OkumaIcerigi

/**
 * Bir sekme. WebView'i TEMBEL oluşturulur: geri yüklenen sekmeler yalnız
 * ilk gösterildiklerinde yüklenir, açılışta yirmi sayfa birden inmez.
 * Adresi boş sekme başlangıç sayfasını (yer imleri, arama) gösterir.
 */
class Sekme(val id: Long, ilkAdres: String, val gizli: Boolean = false) {
    var webView: WebView? = null
    /** WebView yeniden kurulunca (sayfa süreci çöktü) artar; görünüm yeniden bağlanır. */
    var kurulumNo by mutableIntStateOf(0)
    /** WebView henüz yokken yüklenecek adres. */
    var bekleyenAdres: String? = ilkAdres.ifBlank { null }

    var adres by mutableStateOf(ilkAdres)
    var baslik by mutableStateOf("")
    var ilerleme by mutableIntStateOf(100)
    var geriGidebilir by mutableStateOf(false)
    var ileriGidebilir by mutableStateOf(false)
    var onizleme by mutableStateOf<ImageBitmap?>(null)
    /** Sayfanın üst ve alt kenarındaki renk (ARGB; 0: bilinmiyor): yüzen cam bu renge boyanır. */
    var renkUst by mutableIntStateOf(0)
    var renkAlt by mutableIntStateOf(0)

    /** Uygulama kipi (ana ekran kısayolundan açıldı): adres çubuğu ve sekmeler gizli, site uygulama gibi. */
    var uygulama by mutableStateOf(false)

    /** Ana sayfa yüklenemedi: kullanıcıya gösterilecek kısa neden (null: hata yok). */
    var hata by mutableStateOf<String?>(null)

    /** Aşağı çekip yenileme: 0 (yok) … 1 (bırakınca yenilenir). */
    var cekis by androidx.compose.runtime.mutableFloatStateOf(0f)
    /** Uyuyor: WebView belleği boşaltıldı; geçmişi ve kaydırma yeri saklı, dokununca kaldığı yerden açılır. */
    var uyuyor by mutableStateOf(false)
    var uykuDurumu: android.os.Bundle? = null
    var uykuKaydirma = 0
    /** Bölme sabit: bu sayfada dokunulan bağlantılar karşı bölmede açılır, bu sayfa yerinde kalır. */
    var sabit by mutableStateOf(false)
    /** Sayfada sesli bir video oynuyor mu (yüzen pencere için) ve videonun en/boy oranı. */
    var videoSesli by mutableStateOf(false)
    var videoOran = android.util.Rational(16, 9)
    /** Son oynayan videonun bulunduğu çerçeveye komut kanalı (iframe içindeki oynatıcılar dahil). */
    var videoKanal: androidx.webkit.JavaScriptReplyProxy? = null
    /** Adres çubuğunun hâli (sekmeye özgü): 0 = görünür, 1 = kaydırılıp çekildi. */
    var cubukK by androidx.compose.runtime.mutableFloatStateOf(0f)
    /** Üst çubuk kipinde sayfanın en son yerleştirildiği kayma (px) ve çubuk payı (px). */
    var sayfaKaymasi = 0
    var kaymaUst = 0
    var kaymaSabit = false
    /** Bu dokunuşta sayfa en üstten taştı mı (yalnız o zaman çekiş yenilemeye sayılır). */
    var usttenTasti = false
    /** Başka uygulamadan açıldı: geçmişi bitince geri tuşu sekmeyi kapatıp o uygulamaya döner. */
    var disaridan = false
    /** Son dokunuşla başlayan gezinmenin zamanı: hemen ardından gelen yönlendirmeler de dokunuştan sayılır. */
    var dokunusZamani = 0L

    /** Bu sayfada kayıtlı giriş var: "Doldur" çubuğu. Sayfa değişince düşer. */
    var doldurTeklifi by mutableStateOf<DoldurTeklifi?>(null)
    /** Şifre sormadan kaydedildi: kısa "Geri al" bildirimi. */
    var kayitBildirimi by mutableStateOf<KayitBildirimi?>(null)
    /** UYAP giriş sekmesinde yakalanan dönüşün sonucu (sayfanın üstünde gösterilir). */
    var uyapDonus by mutableStateOf<UyapDonus?>(null)
    /** Okuma modu açıksa sayfanın sade metni. Sayfa değişince kapanır. */
    var okuma by mutableStateOf<OkumaIcerigi?>(null)

    /** Sayfada bul çubuğu açık mı; sonuç: (etkin eşleşme 1'den, toplam). */
    var bulAcik by mutableStateOf(false)
    var bulSonuc by mutableStateOf(0 to 0)

    /** Sekme grubu (ör. "Dava 2026/41"); yoksa grupsuz. */
    var grup by mutableStateOf<String?>(null)

    /** Sayfa notu düzenleyicisi açık. */
    var notAcik by mutableStateOf(false)

    /** Masaüstü sitesi istendi (tarayıcı kimliği masaüstü Chrome). */
    var masaustu by mutableStateOf(false)

    /** Bu sayfada engellenen reklam/izleyici isteği sayısı (sayfa değişince sıfırlanır). */
    var engellenen by mutableIntStateOf(0)

    /** Son gösterildiği an: kullanılmayan sekmeleri arşivlemek için. */
    var sonKullanim = System.currentTimeMillis()

    /**
     * Ana çerçevede her yeni belge yüklemesinde artar. UYAP köprüsü bunu
     * Chrome'un `documentId`si gibi kullanır: akışı başlatan belge yenilenirse
     * akış o sayfaya artık ait değildir.
     */
    var belgeNo = 0L

    val baslangicSayfasi: Boolean get() = adres.isBlank() && webView == null

    val gorunenBaslik: String
        get() = baslik.ifBlank { alanAdi(adres).ifBlank { "Yeni sekme" } }

    val alan: String get() = alanAdi(adres)
}

fun alanAdi(adres: String): String =
    runCatching { Uri.parse(adres).host?.removePrefix("www.") }.getOrNull().orEmpty()

fun kokeni(adres: String): String? = runCatching {
    val u = Uri.parse(adres)
    val sema = u.scheme?.lowercase() ?: return null
    val host = u.host?.lowercase() ?: return null
    if (sema != "http" && sema != "https") return null
    val port = u.port
    val varsayilan = (sema == "https" && port == 443) || (sema == "http" && port == 80) || port == -1
    if (varsayilan) "$sema://$host" else "$sema://$host:$port"
}.getOrNull()
