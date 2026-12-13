package com.erkanoz.gezer.kasa

import android.content.Context
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.fragment.app.FragmentActivity
import com.erkanoz.gezer.esitleme.KasaBundle
import com.erkanoz.gezer.esitleme.KasaKaynagi
import com.erkanoz.gezer.esitleme.SyncSifre
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Şifre kasasını `vault` bloğuna bağlar.
 *
 * Kasa şifreleri yalnız kullanıcı doğrulamasıyla açılır; arka planda eşitlenebilmeleri için eşitlemeye
 * KATILAN girişlerin bir kopyası (ayna) ayrı tutulur: Keystore'daki, cihazdan çıkamayan ve doğrulama
 * istemeyen bir AES-GCM anahtarıyla şifreli. Yani eşitleme açıkken şifreler, halkanın anahtarı kadar
 * korunur (blok da o anahtarla mühürlü). Eşitleme kapatılınca ayna silinir.
 *
 * Açma kullanıcı doğrulaması ister (mevcut şifreleri aynaya almak için çözmek gerekir).
 * Gelen girişler kasaya açık anahtarla yazılır: doğrulama gerekmez.
 */
class KasaEsitleyici(private val ctx: Context, private val kasa: SifreKasasi, private val durt: () -> Unit) : KasaKaynagi {
    private val tercih = ctx.getSharedPreferences("kasa", Context.MODE_PRIVATE)
    private val dosya = File(ctx.filesDir, "kasa-esitleme.bin")
    private val kilit = Any()
    private var ayna: LinkedHashMap<String, SyncSifre>? = null
    private var asla: MutableSet<String> = linkedSetOf()
    /** "Geri al" için son kaydın önceki ayna hâli (bellekte; şifre içerir). */
    private val onceki = HashMap<String, SyncSifre?>()

    val acik: Boolean get() = tercih.getBoolean("esitle", false)

    init {
        kasa.kaydedildi = { k, u, s -> degistir(k, u) { g, o -> SyncSifre(g.koken, g.kullanici, s, o?.otomatik ?: false, simdi(), false) } }
        kasa.silindi = { k, u -> degistir(k, u) { g, o -> mezar(g, o) } }
        kasa.geriAlindi = { k, u ->
            val anahtar = KasaBundle.koken(k)?.let { "$it\n${u.trim()}" }
            val eski = synchronized(kilit) { onceki.remove(anahtar) }
            degistir(k, u, saklama = false) { g, o -> eski?.copy(guncel = simdi()) ?: mezar(g, o) }
        }
        kasa.aslaEklendi = { k ->
            if (acik) KasaBundle.koken(k)?.let { c -> synchronized(kilit) { yukle(); asla.add(c) }; kaydet(); durt() }
        }
    }

    private fun simdi() = System.currentTimeMillis() / 1000
    private fun mezar(k: SyncSifre, o: SyncSifre?) = SyncSifre(k.koken, k.kullanici, "", o?.otomatik ?: false, simdi(), true)

    /** Kullanıcı değişikliğini aynaya işler; `yeni` girdisi anahtar alanları dolu bir kalıptır. */
    private fun degistir(koken: String, kullanici: String, saklama: Boolean = true, yeni: (SyncSifre, SyncSifre?) -> SyncSifre?) {
        if (!acik) return
        val c = KasaBundle.koken(koken) ?: return
        val kalip = SyncSifre(c, kullanici.trim(), "", false, 0, false)
        synchronized(kilit) {
            val a = yukle()
            val o = a[kalip.anahtar]
            if (saklama) onceki[kalip.anahtar] = o
            val y = yeni(kalip, o) ?: return
            a[kalip.anahtar] = y
        }
        kaydet()
        durt()
    }

    // ── Açma / kapatma ──

    /** Doğrulamadan sonra mevcut şifreleri aynaya alır ve eşitlemeyi açar. */
    fun ac(etkinlik: FragmentActivity, hata: (String) -> Unit, bitti: () -> Unit) {
        kasa.kilitliIs(etkinlik, "Şifreleri öteki cihazlarınla eşitle", hata) {
            val yeni = LinkedHashMap<String, SyncSifre>()
            var acilamayan = 0
            kasa.kayitlar.forEach { k ->
                val c = KasaBundle.koken(k.koken) ?: return@forEach
                val s = runCatching { kasa.coz(k) }.getOrNull()
                if (s == null) { acilamayan++; return@forEach }
                val g = SyncSifre(c, k.kullanici.trim(), s, false, (k.eklendi / 1000).coerceAtLeast(1), false)
                yeni[g.anahtar] = g
            }
            synchronized(kilit) {
                ayna = yeni
                asla = kasa.aslaListesi().mapNotNull { KasaBundle.koken(it) }.toMutableSet()
            }
            tercih.edit().putBoolean("esitle", true).apply()
            kaydet()
            if (acilamayan > 0) hata("$acilamayan şifre açılamadı; onlar eşitlenmeyecek.")
            bitti()
            durt()
        }
    }

    /** Eşitlemeyi kapatır, aynayı siler. Kasadaki şifrelere dokunmaz. */
    fun kapat() {
        tercih.edit().putBoolean("esitle", false).apply()
        synchronized(kilit) { ayna = null; asla = linkedSetOf(); onceki.clear() }
        dosya.delete()
    }

    // ── KasaKaynagi (eşitleme iş parçacığında) ──

    override fun disaAktar(): KasaBundle? {
        if (!acik) return null
        return synchronized(kilit) { KasaBundle(yukle().values.toList(), asla.toList()) }
    }

    override fun birlestir(uzak: KasaBundle): Boolean {
        if (!acik) return false
        val (eski, birlesik) = synchronized(kilit) {
            val e = KasaBundle(yukle().values.toList(), asla.toList())
            e to KasaBundle.birlestir(e, uzak)
        }
        val eskiler = eski.kayitlar.associateBy { it.anahtar }
        val degisen = birlesik.kayitlar.filter { eskiler[it.anahtar] != it }
        val yeniAsla = birlesik.asla.filter { it !in eski.asla }
        if (degisen.isEmpty() && yeniAsla.isEmpty()) return false
        val uygulanan = anada {
            degisen.filter { g ->
                runCatching {
                    if (g.silindi) kasa.kaldir(g.koken, g.kullanici)
                    else if (kasa.kullanilabilir()) kasa.iceAktar(g.koken, g.kullanici, g.sifre, g.guncel * 1000)
                    else return@runCatching false
                    true
                }.getOrDefault(false)
            }.also { yeniAsla.forEach { kasa.aslaEkle(it, haberVer = false) } }
        }
        synchronized(kilit) {
            val a = yukle()
            uygulanan.forEach { a[it.anahtar] = it }
            asla.addAll(yeniAsla)
        }
        kaydet()
        return true
    }

    private fun <T> anada(is_: () -> T): T =
        if (Looper.myLooper() == Looper.getMainLooper()) is_() else runBlocking(Dispatchers.Main) { is_() }

    // ── Ayna dosyası (Keystore AES-GCM, doğrulamasız) ──

    /** `kilit` altında çağrılır. */
    private fun yukle(): LinkedHashMap<String, SyncSifre> {
        ayna?.let { return it }
        val m = LinkedHashMap<String, SyncSifre>()
        runCatching {
            val ham = dosya.readBytes()
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, anahtar(), GCMParameterSpec(128, ham, 0, 12))
            val b = KasaBundle.coz(JSONObject(String(c.doFinal(ham, 12, ham.size - 12), Charsets.UTF_8)))
            b.kayitlar.forEach { m[it.anahtar] = it }
            asla = b.asla.toMutableSet()
        }
        ayna = m
        return m
    }

    private fun kaydet() {
        val duz = synchronized(kilit) { KasaBundle(yukle().values.toList(), asla.toList()).json().toString().toByteArray() }
        runCatching {
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, anahtar()) }
            val veri = c.iv + c.doFinal(duz)
            val gecici = File(dosya.parentFile, dosya.name + ".yeni")
            gecici.writeBytes(veri)
            if (!gecici.renameTo(dosya)) { dosya.writeBytes(veri); gecici.delete() }
        }
        duz.fill(0.toByte())
    }

    private fun anahtar(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ANAHTAR, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(ANAHTAR, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build())
        return gen.generateKey()
    }

    private companion object {
        const val ANAHTAR = "gezer_kasa_esitleme"
    }
}
