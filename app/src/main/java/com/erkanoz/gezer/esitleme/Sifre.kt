package com.erkanoz.gezer.esitleme

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Gezer eşitleme protokolünün (sürüm 1) şifreleme ve kod işleri. Saf JVM: birim testi var.
 * Protokol: Gezer Linux deposunda `docs/AKIS-PROTOKOLU.md`; başvuru istemcisi `src/flow.rs`.
 */
object Sifre {
    private val rastgele = SecureRandom()

    fun rastgeleBayt(n: Int) = ByteArray(n).also { rastgele.nextBytes(it) }

    fun onaltilik(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    fun rastgeleKimlik() = onaltilik(rastgeleBayt(8))

    fun b64url(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)

    /** base64url (dolgulu ya da dolgusuz) ya da standart base64; 32 bayt değilse null. */
    fun anahtarCoz(metin: String): ByteArray? {
        val t = metin.trim()
        val b = runCatching { Base64.getUrlDecoder().decode(t.trimEnd('=')) }.getOrNull()
            ?: runCatching { Base64.getDecoder().decode(t) }.getOrNull()
        return b?.takeIf { it.size == 32 }
    }

    fun aad(halka: String, kapsam: String) = "gezer/1|$halka|$kapsam"

    /** Android (Conscrypt, API 28+) "ChaCha20/Poly1305/NoPadding" adını, JDK 11+ "ChaCha20-Poly1305" adını tanır. */
    private val donusum: String by lazy {
        listOf("ChaCha20/Poly1305/NoPadding", "ChaCha20-Poly1305").first { runCatching { Cipher.getInstance(it) }.isSuccess }
    }

    private fun sifreleyici() = Cipher.getInstance(donusum)

    /** Şifreli blok: standart base64(nonce[12] ‖ şifreli metin ‖ etiket[16]). */
    fun muhurle(anahtar: ByteArray, aad: String, duz: ByteArray): String {
        val nonce = rastgeleBayt(12)
        val c = sifreleyici()
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(anahtar, "ChaCha20"), IvParameterSpec(nonce))
        c.updateAAD(aad.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(nonce + c.doFinal(duz))
    }

    fun ac(anahtar: ByteArray, aad: String, veri: String): ByteArray? = runCatching {
        val ham = Base64.getDecoder().decode(veri)
        if (ham.size < 12 + 16) return null
        val c = sifreleyici()
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(anahtar, "ChaCha20"), IvParameterSpec(ham.copyOfRange(0, 12)))
        c.updateAAD(aad.toByteArray(Charsets.UTF_8))
        c.doFinal(ham, 12, ham.size - 12)
    }.getOrNull()

    /** Yalnız https; geliştirme için localhost üzerinde http. Kullanıcı adı, sorgu yok. Sonda `/` yok. */
    fun sunucuTemizle(ham: String): String? {
        val u = runCatching { URI(ham.trim()) }.getOrNull() ?: return null
        val host = u.host ?: return null
        val yerel = host == "localhost" || host == "127.0.0.1" || host == "[::1]" || host == "::1"
        if (!(u.scheme == "https" || (u.scheme == "http" && yerel))) return null
        if (u.rawUserInfo != null || u.rawQuery != null || u.rawFragment != null) return null
        val port = if (u.port >= 0) ":${u.port}" else ""
        val yol = (u.rawPath ?: "").trimEnd('/')
        return "${u.scheme}://${u.rawAuthority?.substringAfter('@') ?: (host + port)}$yol"
    }

    fun webAdresi(adres: String): Boolean {
        val u = runCatching { URI(adres) }.getOrNull() ?: return false
        return (u.scheme == "http" || u.scheme == "https") && !u.host.isNullOrEmpty()
    }

    private fun kodla(s: String) = URLEncoder.encode(s, "UTF-8")

    fun kodOlustur(sunucu: String, halka: String, anahtar: ByteArray, giris: String) =
        "gezer-esitle://katil?s=${kodla(sunucu)}&g=$halka&k=${b64url(anahtar)}&j=${kodla(giris)}"
}

/** QR'dan ya da bağlantıdan okunan eşleştirme kodu. */
data class EslesmeKodu(val sunucu: String, val halka: String, val anahtar: ByteArray, val giris: String) {
    companion object {
        /** Kod geçerli değilse hata iletisiyle `Result.failure`. */
        fun coz(metin: String): Result<EslesmeKodu> {
            val t = metin.trim()
            if (!t.startsWith("gezer-esitle:", ignoreCase = true)) return Result.failure(IllegalArgumentException("Bu bir Gezer eşleştirme kodu değil."))
            val sorgu = t.substringAfter('?', "").substringBefore('#')
            val q = sorgu.split('&').filter { '=' in it }.associate {
                val (k, v) = it.split('=', limit = 2)
                URLDecoder.decode(k, "UTF-8") to URLDecoder.decode(v, "UTF-8")
            }
            val sunucu = q["s"]?.let(Sifre::sunucuTemizle)
            val halka = q["g"]?.takeIf { g -> g.length == 32 && g.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' } }
            val anahtar = q["k"]?.let(Sifre::anahtarCoz)
            val giris = q["j"].orEmpty()
            if (sunucu == null || halka == null || anahtar == null || giris.length !in 16..64)
                return Result.failure(IllegalArgumentException("Kod eksik ya da bozuk."))
            return Result.success(EslesmeKodu(sunucu, halka, anahtar, giris))
        }
    }
}
