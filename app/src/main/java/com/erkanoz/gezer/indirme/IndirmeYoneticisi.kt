package com.erkanoz.gezer.indirme

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

enum class Durum { SURUYOR, DURAKLADI, BITTI, HATA }

class Indirme(
    val id: Long,
    val adres: String,
    val dosyaAdi: String,
    val tur: String,
    val kaynak: String,
    val ua: String,
    val zaman: Long,
) {
    var toplam by mutableLongStateOf(-1L)
    var inen by mutableLongStateOf(0L)
    var hiz by mutableLongStateOf(0L)
    var durum by mutableStateOf(Durum.SURUYOR)
    var hata by mutableStateOf<String?>(null)
    @Volatile var gorev: Job? = null
    /** Gizli sekmeden başlatılan indirmenin çerezleri (diske yazılmaz). */
    @Volatile var cerez: String? = null
    /** Gizli sekmeden başladı: normal oturumun çerezleri ASLA gönderilmez. */
    @Volatile var gizli = false
    /** Sunucunun dosya sürümü (ETag ya da Last-Modified): kaldığı yerden sürerken aynı dosya mı? */
    @Volatile var surum: String? = null

    val uzanti: String get() = dosyaAdi.substringAfterLast('.', "").uppercase().take(4)
    /** PDF mi (uzantıya ya da sunucunun bildirdiği türe göre). */
    val pdfMi: Boolean get() = uzanti.equals("pdf", true) || tur.equals("application/pdf", true)
}

/**
 * Gezer'in kendi indirme alanı: dosyalar uygulamanın `Indirmeler` klasörüne
 * iner (başka uygulama göremez, izin istemez), Gezer'in İndirmeler ekranında
 * listelenir. İstenirse telefonun ortak İndirilenler klasörüne kopyalanır.
 *
 * Duraklatılan indirme `Range` isteğiyle kaldığı yerden sürer (sunucu
 * desteklemiyorsa baştan). Oturum çerezleri ve tarayıcı kimliği gönderilir ki
 * girişle korunan dosyalar (ör. UYAP evrakı) da insin.
 */
class IndirmeYoneticisi(private val ctx: Context) {
    val liste = mutableStateListOf<Indirme>()
    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val klasor: File get() = File(ctx.getExternalFilesDir(null), "Indirmeler").apply { mkdirs() }
    private val kayit = File(ctx.filesDir, "indirmeler.json")

    init { yukle() }

    /** Bir indirme bitti (ağdan ya da sayfanın kendi oluşturduğu dosya): Gezer PDF'i kendisi açar. */
    var bitince: ((Indirme) -> Unit)? = null

    /** Son biten indirme ve zamanı (yüzen simge kısa süre "bitti" gösterir). */
    var sonBiten by mutableStateOf<Indirme?>(null)
        private set
    var sonBitis by mutableLongStateOf(0L)
        private set
    /** Kullanıcının henüz görmediği bir indirme hatası var (İndirmeler açılınca sıfırlanır). */
    var gorulmemisHata by mutableStateOf(false)
    private fun bitti(i: Indirme) { sonBiten = i; sonBitis = System.currentTimeMillis() }

    val surenSayisi: Int get() = liste.count { it.durum == Durum.SURUYOR }

    fun dosya(i: Indirme) = File(klasor, i.dosyaAdi)
    /** İnerken kullanılan geçici dosya: doğrulanınca asıl adına taşınır. */
    private fun parca(i: Indirme) = File(klasor, ".${i.dosyaAdi}.part")

    /** WebView'in DownloadListener'ından. */
    fun baslat(adres: String, ua: String, icerikTanimi: String?, tur: String?, kaynak: String, cerez: String? = null,
               gizli: Boolean = false): Indirme? {
        if (adres.startsWith("blob:")) return null
        var tahmin = URLUtil.guessFileName(adres, icerikTanimi, tur)
        // "1706.03762" gibi adlarda noktadan sonrası uzantı sanılır: tür belliyse doğru uzantıyı ekle.
        val beklenen = tur?.let { android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(it.substringBefore(';').trim()) }
        val mevcut = tahmin.substringAfterLast('.', "")
        if (beklenen != null && android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(mevcut.lowercase()) == null) tahmin += ".$beklenen"
        val ad = benzersiz(temizAd(tahmin))
        val i = Indirme(System.nanoTime(), adres, ad, tur ?: "application/octet-stream", kaynak, ua, System.currentTimeMillis())
        i.cerez = cerez
        i.gizli = gizli
        liste.add(0, i)
        if (adres.startsWith("data:")) veriAdresi(i) else surdur(i)
        return i
    }

    /** Gezer'in kendi ürettiği dosya (ekran görüntüsü vb.) bitmiş indirme olarak eklenir. */
    suspend fun yerelEkle(ad: String, tur: String, kaynak: String, gizli: Boolean = false, yaz: (File) -> Unit): Indirme? {
        val dosyaAdi = benzersiz(temizAd(ad))
        val f = File(klasor, dosyaAdi)
        val tamam = withContext(Dispatchers.IO) { runCatching { yaz(f) }.isSuccess }
        if (!tamam) return null
        val i = Indirme(System.nanoTime(), "gezer:yerel", dosyaAdi, tur, kaynak, "", System.currentTimeMillis())
        i.gizli = gizli
        i.toplam = f.length(); i.inen = i.toplam; i.durum = Durum.BITTI
        liste.add(0, i)
        kaydet()
        return i
    }

    fun duraklat(i: Indirme) {
        i.gorev?.cancel()
        i.gorev = null
        if (i.durum == Durum.SURUYOR) i.durum = Durum.DURAKLADI
        kaydet()
    }

    fun surdur(i: Indirme) {
        if (i.gorev?.isActive == true) return
        i.durum = Durum.SURUYOR
        i.hata = null
        IndirmeServisi.baslat(ctx)
        i.gorev = kapsam.launch {
            val sonuc = withContext(Dispatchers.IO) { runCatching { indir(i) } }
            i.gorev = null
            sonuc.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) return@onFailure
                i.durum = Durum.HATA
                i.hata = e.message ?: e.javaClass.simpleName
                gorulmemisHata = true
            }
            kaydet()
        }
    }

    fun iptal(i: Indirme) {
        i.gorev?.cancel()
        liste.remove(i)
        dosya(i).delete()
        parca(i).delete()
        kaydet()
    }

    fun sil(i: Indirme) = iptal(i)

    /**
     * İndir: veri `.part` dosyasına iner, yalnız bütünlüğü doğrulanınca asıl adına taşınır
     * (yarım ya da karışmış dosya hiçbir zaman "Bitti" görünmez).
     *  - Kaldığı yerden: `Range` + `If-Range` (dosya sunucuda değiştiyse sunucu baştan verir).
     *  - 206'da `Content-Range` başlangıcı eldeki boyutla aynı olmalı; değilse baştan.
     *  - 416 yalnız sunucunun bildirdiği boyut eldekine eşitse "tam" sayılır.
     *  - Son boyut bildirilen boyuta eşit değilse hata; parça durur, sürdürülebilir.
     */
    private suspend fun indir(i: Indirme) {
        val hedef = dosya(i)
        val gecici = parca(i)
        // Eski sürümlerden kalan yarım dosya asıl adındaysa parçaya taşı.
        if (!gecici.exists() && hedef.exists()) hedef.renameTo(gecici)
        var mevcut = if (gecici.exists()) gecici.length() else 0L
        if (mevcut == 0L) i.surum = null
        var baglanti = baglan(i, mevcut)
        var kod = baglanti.responseCode
        var toplam = -1L
        if (mevcut > 0 && kod == 416) {
            val sunucuBoyu = baglanti.getHeaderField("Content-Range")?.substringAfterLast('/')?.trim()?.toLongOrNull()
            baglanti.disconnect()
            if (sunucuBoyu != null && sunucuBoyu == mevcut) { tamamla(i, gecici, hedef, mevcut); return }
            // Boyut bilinmiyor ya da tutmuyor: eldekine güvenme, baştan.
            mevcut = 0; gecici.delete(); i.surum = null
            baglanti = baglan(i, 0); kod = baglanti.responseCode
        }
        if (mevcut > 0 && kod == 206) {
            val aralik = baglanti.getHeaderField("Content-Range").orEmpty() // "bytes 100-999/1000"
            val bas = Regex("""bytes\s+(\d+)-(\d+)/(\d+|\*)""").find(aralik)
            if (bas == null || bas.groupValues[1].toLong() != mevcut) {
                baglanti.disconnect()
                mevcut = 0; gecici.delete(); i.surum = null
                baglanti = baglan(i, 0); kod = baglanti.responseCode
            } else toplam = bas.groupValues[3].toLongOrNull() ?: -1L
        } else if (mevcut > 0 && kod != 206) {
            // Sunucu kaldığı yerden vermiyor (ya da dosya değişti): baştan.
            baglanti.disconnect()
            mevcut = 0; gecici.delete(); i.surum = null
            baglanti = baglan(i, 0); kod = baglanti.responseCode
        }
        if (kod !in 200..299) { baglanti.disconnect(); throw IllegalStateException("Sunucu yanıtı: $kod") }
        if (kod == 200) {
            mevcut = 0
            val u = baglanti.contentLengthLong
            toplam = if (u >= 0) u else -1L
        }
        // Dosya sürümü: sonraki sürdürmede `If-Range` ile gönderilir.
        (baglanti.getHeaderField("ETag")?.takeIf { !it.startsWith("W/") } ?: baglanti.getHeaderField("Last-Modified"))?.let { i.surum = it }
        withContext(Dispatchers.Main) {
            i.inen = mevcut
            i.toplam = toplam
        }
        var son = mevcut
        try {
            baglanti.inputStream.use { giris ->
                FileOutputStream(gecici, mevcut > 0).use { cikis ->
                    val tampon = ByteArray(64 * 1024)
                    var inen = mevcut
                    var sonBildirim = System.currentTimeMillis()
                    var sonInen = inen
                    while (kotlin.coroutines.coroutineContext.isActive) {
                        val n = giris.read(tampon)
                        if (n < 0) break
                        cikis.write(tampon, 0, n)
                        inen += n
                        val simdi = System.currentTimeMillis()
                        if (simdi - sonBildirim >= 250) {
                            val hiz = (inen - sonInen) * 1000 / (simdi - sonBildirim).coerceAtLeast(1)
                            val anlik = inen
                            withContext(Dispatchers.Main) { i.inen = anlik; i.hiz = hiz }
                            sonBildirim = simdi
                            sonInen = inen
                        }
                    }
                    cikis.fd.sync()
                    son = inen
                }
            }
        } finally { baglanti.disconnect() }
        withContext(Dispatchers.Main) { i.inen = son }
        if (!kotlin.coroutines.coroutineContext.isActive) return
        if (toplam >= 0 && son != toplam) {
            throw IllegalStateException("Dosya eksik indi (${son} / ${toplam} bayt). Sürdür'e bas.")
        }
        tamamla(i, gecici, hedef, son)
    }

    /** Doğrulanmış parçayı asıl adına taşı ve bitti say. */
    private suspend fun tamamla(i: Indirme, gecici: File, hedef: File, boyut: Long) {
        if (hedef.exists()) hedef.delete()
        check(gecici.renameTo(hedef)) { "Dosya kaydedilemedi." }
        withContext(Dispatchers.Main) { i.inen = boyut; i.toplam = boyut; i.durum = Durum.BITTI; bitti(i); bitince?.invoke(i) }
    }

    private fun baglan(i: Indirme, baslangic: Long): HttpURLConnection {
        val b = URL(i.adres).openConnection() as HttpURLConnection
        b.instanceFollowRedirects = true
        b.connectTimeout = 20_000
        b.readTimeout = 30_000
        b.setRequestProperty("User-Agent", i.ua)
        // Gizli indirme yalnız gizli oturumun çerezini taşır; yoksa hiç çerez gönderilmez.
        (if (i.gizli) i.cerez else i.cerez ?: CookieManager.getInstance().getCookie(i.adres))?.let { b.setRequestProperty("Cookie", it) }
        if (i.kaynak.startsWith("http")) b.setRequestProperty("Referer", i.kaynak)
        if (baslangic > 0) {
            b.setRequestProperty("Range", "bytes=$baslangic-")
            i.surum?.let { b.setRequestProperty("If-Range", it) }
            // Sıkıştırılmış aktarımda bayt aralıkları tutmaz.
            b.setRequestProperty("Accept-Encoding", "identity")
        }
        return b
    }

    /** `data:` adresi: içerik zaten adreste. */
    private fun veriAdresi(i: Indirme) {
        runCatching {
            val virgul = i.adres.indexOf(',')
            val ust = i.adres.substring(5, virgul)
            val govde = i.adres.substring(virgul + 1)
            val bayt = if (ust.endsWith(";base64")) Base64.decode(govde, Base64.DEFAULT)
            else java.net.URLDecoder.decode(govde, Charsets.UTF_8).toByteArray()
            dosya(i).writeBytes(bayt)
            i.toplam = bayt.size.toLong(); i.inen = i.toplam; i.durum = Durum.BITTI
        }.onFailure { i.durum = Durum.HATA; i.hata = "Veri adresi çözülemedi" }
        kaydet()
    }

    // ── DOSYAYLA İŞLER ───────────────────────────────────────────────────────

    fun acmaNiyeti(i: Indirme, paket: String? = null): Intent {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.dosyalar", dosya(i))
        // UYAP belgesi (.udf): Android'in tür listesinde yok; Folio ve UYAP araçları bu türü tanır.
        val tur = if (i.uzanti.equals("udf", true)) "application/x-uyap-udf"
            else i.tur.takeIf { it != "application/octet-stream" }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(i.uzanti.lowercase()) ?: "*/*"
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, tur).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { paket?.let { setPackage(it) } }
    }

    fun paylasmaNiyeti(i: Indirme): Intent {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.dosyalar", dosya(i))
        return Intent.createChooser(Intent(Intent.ACTION_SEND).setType(i.tur).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), i.dosyaAdi)
    }

    /** Telefonun ortak İndirilenler klasörüne kopya (izin gerekmez, Android 10+). */
    fun ortakKlasoreKopyala(i: Indirme): Boolean = runCatching {
        val r = ctx.contentResolver
        val deger = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, i.dosyaAdi)
            put(MediaStore.Downloads.MIME_TYPE, i.tur)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Gezer")
        }
        val uri = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, deger) ?: return false
        r.openOutputStream(uri)?.use { out -> dosya(i).inputStream().use { it.copyTo(out) } }
        true
    }.getOrDefault(false)

    fun bostaAlan(): Long = klasor.usableSpace
    fun kullanilan(): Long = klasor.listFiles()?.sumOf { it.length() } ?: 0L

    // ── KALICILIK ────────────────────────────────────────────────────────────

    private fun temizAd(ad: String) = ad.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "dosya" }

    private fun benzersiz(ad: String): String {
        val kullanilan = liste.map { it.dosyaAdi }.toSet()
        if (ad !in kullanilan && !File(klasor, ad).exists()) return ad
        val kok = ad.substringBeforeLast('.', ad)
        val uz = ad.substringAfterLast('.', "").let { if (it.isEmpty() || it == ad) "" else ".$it" }
        var n = 1
        while (true) {
            val aday = "$kok ($n)$uz"
            if (aday !in kullanilan && !File(klasor, aday).exists()) return aday
            n++
        }
    }

    fun kaydet() {
        val dizi = JSONArray()
        liste.forEach {
            dizi.put(JSONObject().put("id", it.id).put("adres", it.adres.take(4096)).put("ad", it.dosyaAdi)
                .put("tur", it.tur).put("kaynak", it.kaynak).put("ua", it.ua).put("zaman", it.zaman)
                .put("toplam", it.toplam).put("inen", it.inen).put("durum", it.durum.name)
                .put("gizli", it.gizli).put("surum", it.surum ?: ""))
        }
        runCatching { kayit.writeText(dizi.toString()) }
    }

    private fun yukle() {
        val dizi = runCatching { JSONArray(kayit.readText()) }.getOrNull() ?: return
        for (n in 0 until dizi.length()) {
            val o = dizi.getJSONObject(n)
            val i = Indirme(o.getLong("id"), o.getString("adres"), o.getString("ad"), o.optString("tur"),
                o.optString("kaynak"), o.optString("ua"), o.optLong("zaman"))
            i.toplam = o.optLong("toplam", -1)
            i.inen = o.optLong("inen")
            i.gizli = o.optBoolean("gizli")
            i.surum = o.optString("surum").ifBlank { null }
            // Uygulama kapanırken süren indirme yarım kaldı: kullanıcı sürdürebilir.
            i.durum = Durum.valueOf(o.optString("durum", "HATA")).let { if (it == Durum.SURUYOR) Durum.DURAKLADI else it }
            if (i.durum == Durum.BITTI && !dosya(i).exists()) continue
            liste.add(i)
        }
    }
}
