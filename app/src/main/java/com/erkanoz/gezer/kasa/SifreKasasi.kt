package com.erkanoz.gezer.kasa

import android.app.KeyguardManager
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.UserNotAuthenticatedException
import android.util.Base64
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.mutableStateListOf
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.webkit.JavaScriptReplyProxy
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Kasadaki bir giriş. Şifre yalnız şifreli hâliyle durur. */
data class Kayit(
    val id: Long, val koken: String, val kullanici: String, val iv: String, val sifreli: String, val eklendi: Long,
    /** v2: kayda özel AES anahtarı, kasanın açık anahtarıyla sarılı. Boşsa v1 (eski tek anahtar). */
    val sarili: String = "",
)

/** Sayfada kayıtlı giriş var: kullanıcı "Doldur"a basarsa bu çerçeveye gönderilir. */
class DoldurTeklifi(val koken: String, val kayitlar: List<Kayit>, val cevap: JavaScriptReplyProxy)

/** Sessizce kaydedilen girişin kısa bildirimi: "Geri al" eski hâline döndürür. */
class KayitBildirimi(val koken: String, val kullanici: String, val kayitId: Long, val onceki: Kayit?)

/**
 * Gezer'in şifre kasası.
 *
 * v2 (sormadan kayıt): her şifre kendi rastgele AES-256-GCM anahtarıyla
 * şifrelenir; o anahtar Keystore'daki RSA anahtar çiftinin AÇIK anahtarıyla
 * sarılır. Açık anahtar doğrulama istemez, bu yüzden kayıt sessizdir. GİZLİ
 * anahtar cihazdan çıkamaz ve KULLANICI DOĞRULAMASINA bağlıdır: parmak
 * izi/yüz ya da ekran kilidinden sonra 5 dakika kullanılabilir. Yani şifre
 * sormadan yazılır ama doğrulamasız OKUNAMAZ.
 * v1 kayıtlar (doğrulamaya bağlı tek AES anahtarı) aynen okunmaya devam eder.
 * Site kökeni ve kullanıcı adı ŞİFRESİZ tutulur ki sayfa açılınca "kayıtlı
 * giriş var" denebilsin (Chrome da aynısını yapar).
 */
class SifreKasasi(private val ctx: Context) {
    private val dosya = File(ctx.filesDir, "kasa.json")
    private val tercihler = ctx.getSharedPreferences("kasa", Context.MODE_PRIVATE)
    val kayitlar = mutableStateListOf<Kayit>()

    /** Kullanıcının değişiklikleri (eşitleme bunları `vault` bloğuna taşır). Eşitlemenin kendi uyguladıkları bildirilmez. */
    var kaydedildi: (koken: String, kullanici: String, sifre: String) -> Unit = { _, _, _ -> }
    var silindi: (koken: String, kullanici: String) -> Unit = { _, _ -> }
    var geriAlindi: (koken: String, kullanici: String) -> Unit = { _, _ -> }
    var aslaEklendi: (koken: String) -> Unit = {}

    private companion object {
        const val ANAHTAR = "gezer_kasa_v1"
        const val CIFT = "gezer_kasa_v2"
        val OAEP = javax.crypto.spec.OAEPParameterSpec("SHA-256", "MGF1",
            java.security.spec.MGF1ParameterSpec.SHA1, javax.crypto.spec.PSource.PSpecified.DEFAULT)
        const val RSA = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
        const val GECERLILIK_SN = 300
    }

    init { yukle() }

    /** Ekran kilidi olmayan cihazda kullanıcıya bağlı anahtar üretilemez. */
    fun kullanilabilir(): Boolean = ctx.getSystemService(KeyguardManager::class.java).isDeviceSecure

    fun kokeneGore(koken: String) = kayitlar.filter { it.koken == koken }

    fun asla(koken: String) = tercihler.getStringSet("asla", emptySet())!!.contains(koken)
    fun aslaListesi(): Set<String> = tercihler.getStringSet("asla", emptySet())!!.toSet()
    fun aslaEkle(koken: String, haberVer: Boolean = true) {
        val s = tercihler.getStringSet("asla", emptySet())!!.toMutableSet()
        if (!s.add(koken)) return
        tercihler.edit().putStringSet("asla", s).apply()
        if (haberVer) aslaEklendi(koken)
    }

    // ── DOĞRULAMA ────────────────────────────────────────────────────────────

    /**
     * Anahtar gerektiren işi yap; anahtar kilitliyse önce kullanıcıyı doğrula.
     * `is` ana iş parçacığında çalışır (iş küçük: tek bir şifre).
     */
    fun kilitliIs(etkinlik: FragmentActivity, neden: String, hata: (String) -> Unit, isi: () -> Unit) {
        if (!kullanilabilir()) { hata("Şifre kasası için telefonda ekran kilidi (PIN, desen ya da parmak izi) gerekli."); return }
        try { isi(); return } catch (_: UserNotAuthenticatedException) { /* doğrula, sonra yeniden dene */ }
        catch (e: Exception) { hata("Kasa işlemi yapılamadı: ${e.javaClass.simpleName}"); return }
        val istem = BiometricPrompt(etkinlik, ContextCompat.getMainExecutor(etkinlik),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    try { isi() } catch (e: Exception) { hata("Kasa işlemi yapılamadı: ${e.javaClass.simpleName}") }
                }
                override fun onAuthenticationError(code: Int, msg: CharSequence) {
                    if (code != BiometricPrompt.ERROR_USER_CANCELED && code != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        code != BiometricPrompt.ERROR_CANCELED) hata(msg.toString())
                }
            })
        istem.authenticate(BiometricPrompt.PromptInfo.Builder()
            .setTitle("Gezer şifre kasası")
            .setSubtitle(neden)
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            .build())
    }

    private fun anahtar(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ANAHTAR, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(ANAHTAR, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setUserAuthenticationParameters(GECERLILIK_SN,
                KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL)
            .build())
        return gen.generateKey()
    }

    // ── ŞİFRELEME (doğrulanmış oturumda çağrılır) ────────────────────────────

    /** Keystore RSA çifti: açık anahtar serbest, gizli anahtar doğrulamaya bağlı. */
    private fun cift(): java.security.KeyStore.PrivateKeyEntry {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(CIFT, null) as? java.security.KeyStore.PrivateKeyEntry)?.let { return it }
        val gen = java.security.KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore")
        gen.initialize(KeyGenParameterSpec.Builder(CIFT, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(3072)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
            .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA1)
            .setUserAuthenticationRequired(true)
            .setUserAuthenticationParameters(GECERLILIK_SN,
                KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL)
            .build())
        gen.generateKeyPair()
        return ks.getEntry(CIFT, null) as java.security.KeyStore.PrivateKeyEntry
    }

    /**
     * SORMADAN kaydet (doğrulama gerekmez). Aynı site ve kullanıcı varsa
     * günceller. Döner: yeni kaydın kimliği ve (varsa) önceki hâli.
     */
    /**
     * Ekran kilidi kaldırılınca (ya da sıfırlanınca) Android doğrulamaya bağlı
     * anahtarları KALICI olarak geçersiz kılar; eski şifreler artık açılamaz.
     * Öyleyse anahtar yenilenir, açılamayacak kayıtlar silinir. Döner: silinen sayısı.
     */
    fun gecersizseYenile(): Int {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val gecersiz = { ad: String ->
            runCatching {
                val k = ks.getKey(ad, null) ?: return@runCatching false
                if (k is SecretKey) Cipher.getInstance("AES/GCM/NoPadding").init(Cipher.ENCRYPT_MODE, k)
                else Cipher.getInstance(RSA).init(Cipher.DECRYPT_MODE, k as java.security.PrivateKey, OAEP)
                false
            }.getOrElse { it is android.security.keystore.KeyPermanentlyInvalidatedException }
        }
        var silinen = 0
        if (gecersiz(CIFT)) {
            ks.deleteEntry(CIFT)
            silinen += kayitlar.count { it.sarili.isNotEmpty() }
            kayitlar.removeAll { it.sarili.isNotEmpty() }
        }
        if (gecersiz(ANAHTAR)) {
            ks.deleteEntry(ANAHTAR)
            silinen += kayitlar.count { it.sarili.isEmpty() }
            kayitlar.removeAll { it.sarili.isEmpty() }
        }
        if (silinen > 0) yaz()
        return silinen
    }

    fun kaydetSessiz(koken: String, kullanici: String, sifre: String): Pair<Long, Kayit?> =
        kaydet(koken, kullanici, sifre, System.currentTimeMillis()).also { kaydedildi(koken, kullanici, sifre) }

    /** Öteki cihazdan gelen girişi yazar (doğrulama gerekmez; bildirilmez). */
    fun iceAktar(koken: String, kullanici: String, sifre: String, eklendi: Long) { kaydet(koken, kullanici, sifre, eklendi) }

    /** Öteki cihazda silinen girişi kaldırır (bildirilmez). */
    fun kaldir(koken: String, kullanici: String): Boolean {
        val oldu = kayitlar.removeAll { it.koken == koken && it.kullanici == kullanici }
        if (oldu) yaz()
        return oldu
    }

    private fun kaydet(koken: String, kullanici: String, sifre: String, eklendi: Long): Pair<Long, Kayit?> {
        val aes = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, aes) }
        val sifreli = c.doFinal(sifre.toByteArray(Charsets.UTF_8))
        // Açık anahtar yazılımda kullanılır (Keystore açık anahtar işlemine doğrulama istemez).
        val acik = java.security.KeyFactory.getInstance("RSA")
            .generatePublic(java.security.spec.X509EncodedKeySpec(cift().certificate.publicKey.encoded))
        val sar = Cipher.getInstance(RSA).apply { init(Cipher.ENCRYPT_MODE, acik, OAEP) }.doFinal(aes.encoded)
        val b64 = { b: ByteArray -> Base64.encodeToString(b, Base64.NO_WRAP) }
        val sira = kayitlar.indexOfFirst { it.koken == koken && it.kullanici == kullanici }
        val onceki = kayitlar.getOrNull(sira)
        val yeni = Kayit(onceki?.id ?: System.nanoTime(), koken, kullanici, b64(c.iv), b64(sifreli), eklendi, b64(sar))
        if (sira >= 0) kayitlar[sira] = yeni else kayitlar.add(yeni)
        yaz()
        return yeni.id to onceki
    }

    /** "Geri al": kaydı önceki hâline döndür ya da sil. */
    fun geriAl(b: KayitBildirimi) {
        val sira = kayitlar.indexOfFirst { it.id == b.kayitId }
        if (sira < 0) return
        val k = kayitlar[sira]
        if (b.onceki != null) kayitlar[sira] = b.onceki else kayitlar.removeAt(sira)
        yaz()
        geriAlindi(k.koken, k.kullanici)
    }

    /** Çöz. Kasa kilitliyse `UserNotAuthenticatedException` fırlatır. */
    fun coz(k: Kayit): String {
        val anahtar: SecretKey = if (k.sarili.isNotEmpty()) {
            val ac = Cipher.getInstance(RSA).apply { init(Cipher.DECRYPT_MODE, cift().privateKey, OAEP) }
            javax.crypto.spec.SecretKeySpec(ac.doFinal(Base64.decode(k.sarili, Base64.NO_WRAP)), "AES")
        } else anahtar()
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, anahtar, GCMParameterSpec(128, Base64.decode(k.iv, Base64.NO_WRAP)))
        return String(c.doFinal(Base64.decode(k.sifreli, Base64.NO_WRAP)), Charsets.UTF_8)
    }

    fun sil(k: Kayit) { kayitlar.removeAll { it.id == k.id }; yaz(); silindi(k.koken, k.kullanici) }

    // ── DOSYA ────────────────────────────────────────────────────────────────

    private fun yukle() {
        val dizi = runCatching { JSONArray(dosya.readText()) }.getOrNull() ?: return
        for (i in 0 until dizi.length()) {
            val o = dizi.getJSONObject(i)
            kayitlar.add(Kayit(o.getLong("id"), o.getString("koken"), o.getString("kullanici"),
                o.getString("iv"), o.getString("sifreli"), o.optLong("eklendi"), o.optString("sarili")))
        }
    }

    private fun yaz() {
        val dizi = JSONArray()
        kayitlar.forEach {
            dizi.put(JSONObject().put("id", it.id).put("koken", it.koken).put("kullanici", it.kullanici)
                .put("iv", it.iv).put("sifreli", it.sifreli).put("eklendi", it.eklendi).put("sarili", it.sarili))
        }
        val gecici = File(dosya.parentFile, "kasa.json.yeni")
        gecici.writeText(dizi.toString())
        gecici.renameTo(dosya)
    }
}
