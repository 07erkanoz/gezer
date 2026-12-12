package com.erkanoz.gezer.ayar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.erkanoz.gezer.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class TemaSecimi { SISTEM, ACIK, KOYU }

/** Başka siteye giden bir bağlantıya dokununca nerede açılsın. */
enum class BaglantiAcma { AYNI_SEKME, YENI_SEKME, YAN_BOLME }

/** Duvar kâğıdı için hazır düz renkler. `koyu`: üstündeki yazı beyaz olsun. */
data class DuvarRengi(val ad: String, val renk: Color, val koyu: Boolean)

val DUVAR_RENKLERI = listOf(
    DuvarRengi("Grafit", Color(0xFF16171A), true),
    DuvarRengi("Gece", Color(0xFF0E1726), true),
    DuvarRengi("Okyanus", Color(0xFF0B2530), true),
    DuvarRengi("Orman", Color(0xFF102219), true),
    DuvarRengi("Gece moru", Color(0xFF1C1530), true),
    DuvarRengi("Bordo", Color(0xFF2A1218), true),
    DuvarRengi("Mürdüm", Color(0xFF2E2427), true),
    DuvarRengi("Sis", Color(0xFFE6E8EC), false),
    DuvarRengi("Kum", Color(0xFFEAE4DA), false),
    DuvarRengi("Kar", Color(0xFFF7F7F8), false),
)

/** Hazır duvar kâğıdındaki yumuşak renk lekesi: konum ve yarıçap ekran oranı olarak. */
data class Leke(val x: Float, val y: Float, val r: Float, val renk: Color)

/**
 * Uygulamayla gelen ücretsiz duvar kâğıtları: dosya değil, çizim tarifi.
 * Bir zemin rengi ve üstünde iç içe geçen yumuşak lekeler (her ekranda keskin, APK'ya yük yok).
 */
data class HazirDuvar(val ad: String, val zemin: Color, val lekeler: List<Leke>, val koyu: Boolean)

val HAZIR_DUVARLAR = listOf(
    HazirDuvar("Şafak", Color(0xFF1B1035), listOf(
        Leke(0.15f, 0.2f, 0.75f, Color(0xFFFF5F8F)), Leke(0.9f, 0.12f, 0.6f, Color(0xFFFFA24C)),
        Leke(0.6f, 0.78f, 0.85f, Color(0xFF6C4DFF)), Leke(0.05f, 0.95f, 0.5f, Color(0xFF2A1B6B))), true),
    HazirDuvar("Okyanus", Color(0xFF041C33), listOf(
        Leke(0.1f, 0.85f, 0.85f, Color(0xFF0FA3A0)), Leke(0.9f, 0.3f, 0.7f, Color(0xFF2F6BFF)),
        Leke(0.45f, 0.02f, 0.5f, Color(0xFF6FD8FF)), Leke(0.7f, 0.65f, 0.4f, Color(0xFF0B3E7A))), true),
    HazirDuvar("Aurora", Color(0xFF05120E), listOf(
        Leke(0.25f, 0.28f, 0.65f, Color(0xFF22D48A)), Leke(0.8f, 0.5f, 0.6f, Color(0xFF14B8C4)),
        Leke(0.45f, 0.98f, 0.75f, Color(0xFF7D45FF)), Leke(0.95f, 0.05f, 0.35f, Color(0xFF0E5C4A))), true),
    HazirDuvar("Kapadokya", Color(0xFF240C10), listOf(
        Leke(0.5f, 0.9f, 0.95f, Color(0xFFFF6A3D)), Leke(0.2f, 0.62f, 0.5f, Color(0xFFFFC25E)),
        Leke(0.92f, 0.22f, 0.65f, Color(0xFFB8285F)), Leke(0.1f, 0.08f, 0.45f, Color(0xFF4A1530))), true),
    HazirDuvar("Lavanta", Color(0xFFEEE9FF), listOf(
        Leke(0.18f, 0.18f, 0.7f, Color(0xFFB7A3FF)), Leke(0.88f, 0.58f, 0.7f, Color(0xFFFFC2E0)),
        Leke(0.4f, 0.98f, 0.6f, Color(0xFFA3DEFF))), false),
    HazirDuvar("Kum", Color(0xFFF7F0E6), listOf(
        Leke(0.82f, 0.18f, 0.7f, Color(0xFFFFCF99)), Leke(0.15f, 0.72f, 0.75f, Color(0xFFF5B09C)),
        Leke(0.6f, 1.0f, 0.5f, Color(0xFFEADBC4))), false),
)

/**
 * Görünüm ayarları: tema ve yeni sekme duvar kâğıdı. Kendi resmi
 * uygulamanın klasörüne kopyalanır (fotoğraf seçici izin istemez), ekran
 * boyutuna küçültülerek yüklenir.
 */
class Ayarlar(private val ctx: Context) {
    private val t = ctx.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)
    private val resimDosyasi = File(ctx.filesDir, "duvar_kagidi")

    var tema by mutableStateOf(runCatching { TemaSecimi.valueOf(t.getString("tema", "KOYU")!!) }.getOrDefault(TemaSecimi.KOYU))
        private set

    /** 0..9: hazır renk, RESIM: kendi resmi, YOK: duvar kâğıdı yok (tema zemini). */
    var duvar by mutableIntStateOf(t.getInt("duvar2", 0))
        private set
    var resim by mutableStateOf<ImageBitmap?>(null)
        private set
    var resimKoyu by mutableStateOf(true)
        private set

    companion object {
        const val RESIM = -2
        const val YOK = -1
        /** 100 + i: `HAZIR_DUVARLAR[i]`. */
        const val HAZIR = 100
    }

    init {
        if (duvar == RESIM) {
            val b = coz(resimDosyasi)
            if (b != null) { resim = b.asImageBitmap(); resimKoyu = koyuMu(b) } else duvar = 0
        }
    }

    var baglanti by mutableStateOf(runCatching { BaglantiAcma.valueOf(t.getString("baglanti", "AYNI_SEKME")!!) }.getOrDefault(BaglantiAcma.AYNI_SEKME))
        private set

    /** Gizli sekmeler uygulamaya dönünce parmak izi / ekran kilidiyle açılsın. */
    var gizliKilit by mutableStateOf(t.getBoolean("gizliKilit", true))
        private set
    fun gizliKilitSec(b: Boolean) { gizliKilit = b; t.edit().putBoolean("gizliKilit", b).apply() }

    /** Reklam ve izleyici engelleyici. */
    var engelle by mutableStateOf(t.getBoolean("engelle", true))
        private set
    fun engelleSec(b: Boolean) { engelle = b; t.edit().putBoolean("engelle", b).apply() }

    /** Sitesi koyu tema sunmasa da sayfalar koyulaştırılsın (yalnız uygulama koyu temadayken). */
    var sayfaKoyu by mutableStateOf(t.getBoolean("sayfaKoyu", false))
        private set
    fun sayfaKoyuSec(b: Boolean) { sayfaKoyu = b; t.edit().putBoolean("sayfaKoyu", b).apply() }

    /** Tarayıcı tam ekranı: ana sayfa ve paneller de aynı sistem çubuğu tercihini kullanır. */
    var durumGizle by mutableStateOf(t.getBoolean("durumGizle", true))
        private set
    fun durumGizleSec(b: Boolean) { durumGizle = b; t.edit().putBoolean("durumGizle", b).apply() }

    /** Kullanılmayan sekmeler uyutulsun (bellek boşalır; dokununca kaldığı yerden açılır). */
    var sekmeUyut by mutableStateOf(t.getBoolean("sekmeUyut", true))
        private set
    fun sekmeUyutSec(b: Boolean) { sekmeUyut = b; t.edit().putBoolean("sekmeUyut", b).apply() }

    /** Açılışta başlangıç sayfası: uygulama kapatılıp açılınca ya da 30 dk'dan uzun ara verilince
     *  boş başlangıç sayfası gelir (sekmeler yerinde, "Kaldığın yerden"de). Kapalıysa hep kaldığı yerden. */
    var acilistaBaslangic by mutableStateOf(t.getBoolean("acilistaBaslangic", true))
        private set
    fun acilistaBaslangicSec(b: Boolean) { acilistaBaslangic = b; t.edit().putBoolean("acilistaBaslangic", b).apply() }

    var yeniAnaSayfa by mutableStateOf(t.getBoolean("yeniAnaSayfa", BuildConfig.BUILD_TYPE == "preview"))
        private set
    fun yeniAnaSayfaSec(b: Boolean) { yeniAnaSayfa = b; t.edit().putBoolean("yeniAnaSayfa", b).apply() }

    var kompaktAnaSayfa by mutableStateOf(t.getBoolean("kompaktAnaSayfa", BuildConfig.BUILD_TYPE == "preview"))
        private set
    fun kompaktAnaSayfaSec(b: Boolean) { kompaktAnaSayfa = b; t.edit().putBoolean("kompaktAnaSayfa", b).apply() }

    /** Dokunulan bağlantıyı açan bir uygulama varsa (Play Store, YouTube, Maps...) o uygulamada aç (Chrome gibi). */
    var uygulamadaAc by mutableStateOf(t.getBoolean("uygulamadaAc", true))
        private set
    fun uygulamadaAcSec(b: Boolean) { uygulamadaAc = b; t.edit().putBoolean("uygulamadaAc", b).apply() }

    /** Adres çubuğunda yazarken arama motorundan öneri (yazılan Google'a gider; gizli sekmede hiç gitmez). */
    var aramaOnerileri by mutableStateOf(t.getBoolean("aramaOnerileri", true))
        private set
    fun aramaOnerileriSec(b: Boolean) { aramaOnerileri = b; t.edit().putBoolean("aramaOnerileri", b).apply() }

    var androidOtomatikDoldur by mutableStateOf(t.getBoolean("androidOtomatikDoldur", false))
        private set
    fun androidOtomatikDoldurSec(b: Boolean) {
        androidOtomatikDoldur = b
        t.edit().putBoolean("androidOtomatikDoldur", b).apply()
    }

    /** Yüzen indirme simgesi: indirme sürerken sayfanın üstünde ilerlemeyi gösterir. */
    var indirmeSimgesi by mutableStateOf(t.getBoolean("indirmeSimgesi", true))
        private set
    fun indirmeSimgesiSec(b: Boolean) { indirmeSimgesi = b; t.edit().putBoolean("indirmeSimgesi", b).apply() }
    /** Simgenin yeri: hangi kenarda (sağ: true) ve yüksekliğin oranı. */
    var indirmeSimgesiSagda by mutableStateOf(t.getBoolean("indirmeSimgesiSagda", true))
        private set
    var indirmeSimgesiY by mutableStateOf(t.getFloat("indirmeSimgesiY", 0.62f))
        private set
    fun indirmeSimgesiYer(sagda: Boolean, oran: Float) {
        indirmeSimgesiSagda = sagda; indirmeSimgesiY = oran
        t.edit().putBoolean("indirmeSimgesiSagda", sagda).putFloat("indirmeSimgesiY", oran).apply()
    }

    /** Sesli video oynarken uygulamadan çıkınca video yüzen pencerede sürsün. */
    var videoYuzen by mutableStateOf(t.getBoolean("videoYuzen", true))
        private set
    fun videoYuzenSec(b: Boolean) { videoYuzen = b; t.edit().putBoolean("videoYuzen", b).apply() }

    /** Adres çubuğu: üstte (A, Chrome gibi; varsayılan) ya da altta ince şerit (C, Opera gibi). */
    var cubukUstte by mutableStateOf(t.getBoolean("cubukUst", true))
        private set
    fun cubukUstteSec(b: Boolean) { cubukUstte = b; t.edit().putBoolean("cubukUst", b).apply() }

    /** "Varsayılan tarayıcı yap" kartında "Şimdi değil" dendi. */
    var varsayilanSoruldu by mutableStateOf(t.getBoolean("varsayilanSoruldu", false))
        private set
    fun varsayilanSorulduSec() { varsayilanSoruldu = true; t.edit().putBoolean("varsayilanSoruldu", true).apply() }

    /** "Kısayol eklensin mi?" önerisinde "Hayır" denen siteler. */
    fun oneriReddedildi(alan: String) = alan in (t.getStringSet("oneriRed", emptySet()) ?: emptySet())
    fun oneriReddet(alan: String) { t.edit().putStringSet("oneriRed", (t.getStringSet("oneriRed", emptySet()) ?: emptySet()) + alan).apply() }

    /** Günde bir kez GitHub'da yeni sürüm var mı diye bak. */
    var guncellemeDenetle by mutableStateOf(t.getBoolean("guncellemeDenetle", true))
        private set
    fun guncellemeDenetleSec(b: Boolean) { guncellemeDenetle = b; t.edit().putBoolean("guncellemeDenetle", b).apply() }

    /** Kullanılmayan sekmeleri arşive kaldırma süresi (gün); 0: kapalı. */
    var arsivGun by mutableIntStateOf(t.getInt("arsivGun", 0))
        private set
    fun arsivGunSec(g: Int) { arsivGun = g; t.edit().putInt("arsivGun", g).apply() }

    // Site başına yazı boyutu (yüzde) ve engelleyici istisnaları.
    private val site = ctx.getSharedPreferences("siteler", Context.MODE_PRIVATE)
    fun yaziBoyutu(alan: String): Int = site.getInt("yazi:$alan", 100)
    fun yaziBoyutuSec(alan: String, yuzde: Int) {
        site.edit().apply { if (yuzde == 100) remove("yazi:$alan") else putInt("yazi:$alan", yuzde) }.apply()
    }
    fun engelIstisna(alan: String): Boolean = site.getBoolean("istisna:$alan", false)
    fun engelIstisnaSec(alan: String, b: Boolean) {
        site.edit().apply { if (b) putBoolean("istisna:$alan", true) else remove("istisna:$alan") }.apply()
    }

    fun baglantiSec(b: BaglantiAcma) { baglanti = b; t.edit().putString("baglanti", b.name).apply() }

    fun temaSec(s: TemaSecimi) { tema = s; t.edit().putString("tema", s.name).apply() }

    fun renkSec(i: Int) { duvar = i; t.edit().putInt("duvar2", i).apply() }

    /** Duvar kâğıdı var mı ve üstü koyu mu (yazı beyaz olacak mı). */
    val duvarVar: Boolean get() = duvar != YOK && (duvar != RESIM || resim != null)
    val duvarKoyu: Boolean get() = when {
        duvar == RESIM -> resimKoyu
        duvar >= HAZIR -> HAZIR_DUVARLAR.getOrNull(duvar - HAZIR)?.koyu ?: true
        else -> DUVAR_RENKLERI.getOrNull(duvar)?.koyu ?: true
    }
    val hazirDuvar: HazirDuvar? get() = if (duvar >= HAZIR) HAZIR_DUVARLAR.getOrNull(duvar - HAZIR) else null

    suspend fun resimYukle(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            ctx.contentResolver.openInputStream(uri)!!.use { giris -> resimDosyasi.outputStream().use { giris.copyTo(it) } }
            val b = coz(resimDosyasi) ?: return@runCatching false
            withContext(Dispatchers.Main) {
                resim = b.asImageBitmap()
                resimKoyu = koyuMu(b)
                renkSec(RESIM)
            }
            true
        }.getOrDefault(false)
    }

    /** Ekranı dolduracak kadar, belleği şişirmeyecek kadar küçültülmüş resim. */
    private fun coz(f: File): Bitmap? {
        if (!f.exists()) return null
        val sinir = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, sinir)
        val enUzun = maxOf(sinir.outWidth, sinir.outHeight)
        var olcek = 1
        while (enUzun / (olcek * 2) >= 2200) olcek *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = olcek })
    }

    /** Resmin üst yarısının ortalama parlaklığı: durum çubuğu simgeleri ve yazı rengi buna göre. */
    private fun koyuMu(b: Bitmap): Boolean {
        val k = Bitmap.createScaledBitmap(b, 24, 24, true)
        var toplam = 0.0
        for (y in 0 until 12) for (x in 0 until 24) {
            val p = k.getPixel(x, y)
            toplam += 0.2126 * ((p shr 16) and 0xFF) + 0.7152 * ((p shr 8) and 0xFF) + 0.0722 * (p and 0xFF)
        }
        return toplam / (12 * 24) < 150
    }
}
