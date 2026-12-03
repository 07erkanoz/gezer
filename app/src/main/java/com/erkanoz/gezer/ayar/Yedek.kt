package com.erkanoz.gezer.ayar

import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Şifreli yedek: Gezer'in verisi tek dosyada, kullanıcının parolasıyla şifreli
 * (PBKDF2-SHA256 210.000 tur → AES-256-GCM). Parola hiçbir yerde saklanmaz; unutulursa yedek açılmaz.
 *
 * Girenler: ayarlar, sekmeler ve çalışma alanları, site izinleri ve site ayarları, yer imleri,
 * koleksiyonlar / notlar / alıntılar, geçmiş, duvar kâğıdı.
 * Girmeyenler: şifre kasası (telefonun kilidine bağlı anahtarla şifreli; dışarı çıkarılmaz),
 * AvukatOS bildirim anahtarı, indirilen dosyalar, gizli sekmeler (zaten diske yazılmaz).
 */
object Yedek {
    private val IMZA = "GZY1".toByteArray()
    private const val TUR = 210_000
    private val TERCIHLER = listOf("ayarlar", "gezer", "izinler", "siteler")
    /** Bu tercihler cihaza/oturuma özgü: yedeğe girmez. */
    private val ATLANAN = setOf("guncellemeSon", "guncellemeBulunan")
    private val DOSYALAR = listOf("koleksiyonlar.json", "yerimleri.json", "gecmis.json", "duvar_kagidi")

    fun olustur(ctx: Context, parola: CharArray): ByteArray {
        val veri = JSONObject().put("surum", 1).put("zaman", System.currentTimeMillis())
        val tercihler = JSONObject()
        TERCIHLER.forEach { ad ->
            val o = JSONObject()
            ctx.getSharedPreferences(ad, Context.MODE_PRIVATE).all.forEach { (k, v) ->
                if (k in ATLANAN || v == null) return@forEach
                o.put(k, JSONObject().put("t", when (v) {
                    is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is Set<*> -> "s"; else -> "d"
                }).put("v", if (v is Set<*>) org.json.JSONArray(v.toList()) else v))
            }
            tercihler.put(ad, o)
        }
        veri.put("tercihler", tercihler)
        val dosyalar = JSONObject()
        DOSYALAR.forEach { ad ->
            val f = File(ctx.filesDir, ad)
            if (f.isFile && f.length() < 40L * 1024 * 1024) dosyalar.put(ad, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
        }
        veri.put("dosyalar", dosyalar)
        return sifrele(veri.toString().toByteArray(), parola)
    }

    /** Metni sıkıştır ve şifrele: "GZY1" + tuz(16) + iv(12) + AES-GCM (imza ek veri olarak doğrulanır). */
    internal fun sifrele(metin: ByteArray, parola: CharArray, tur: Int = TUR): ByteArray {
        val ham = ByteArrayOutputStream().also { b -> GZIPOutputStream(b).use { it.write(metin) } }.toByteArray()
        val tuz = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, anahtar(parola, tuz, tur), GCMParameterSpec(128, iv))
        c.updateAAD(IMZA)
        return IMZA + tuz + iv + c.doFinal(ham)
    }

    /** `sifrele`nin tersi; yanlış parola ya da değiştirilmiş dosya: IllegalArgumentException. */
    internal fun ac(bayt: ByteArray, parola: CharArray, tur: Int = TUR): ByteArray {
        require(bayt.size > 4 + 16 + 12 + 16 && bayt.copyOfRange(0, 4).contentEquals(IMZA)) { "Bu bir Gezer yedeği değil." }
        val tuz = bayt.copyOfRange(4, 20)
        val iv = bayt.copyOfRange(20, 32)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, anahtar(parola, tuz, tur), GCMParameterSpec(128, iv))
        c.updateAAD(IMZA)
        val ham = runCatching { c.doFinal(bayt, 32, bayt.size - 32) }.getOrElse { throw IllegalArgumentException("Parola yanlış ya da dosya bozuk.") }
        return GZIPInputStream(ByteArrayInputStream(ham)).use { it.readBytes() }
    }

    /** Yedeği çöz ve doğrula (yanlış parola / bozuk dosya: istisna). Henüz hiçbir şey yazmaz. */
    fun coz(bayt: ByteArray, parola: CharArray): JSONObject {
        val metin = ac(bayt, parola).toString(Charsets.UTF_8)
        return JSONObject(metin).also { require(it.optInt("surum") == 1) { "Bu yedek daha yeni bir Gezer sürümüyle yapılmış." } }
    }

    /** Çözülmüş yedeği yaz (mevcut verinin yerine). Ardından uygulama yeniden başlatılmalı. */
    fun yaz(ctx: Context, veri: JSONObject) {
        val tercihler = veri.optJSONObject("tercihler") ?: JSONObject()
        TERCIHLER.forEach { ad ->
            val o = tercihler.optJSONObject(ad) ?: return@forEach
            val d = ctx.getSharedPreferences(ad, Context.MODE_PRIVATE).edit()
            // Cihaza özgü olanlar korunur, gerisi yedektekiyle değiştirilir.
            ctx.getSharedPreferences(ad, Context.MODE_PRIVATE).all.keys.filter { it !in ATLANAN }.forEach { d.remove(it) }
            o.keys().forEach { k ->
                val x = o.getJSONObject(k)
                when (x.optString("t")) {
                    "b" -> d.putBoolean(k, x.getBoolean("v"))
                    "i" -> d.putInt(k, x.getInt("v"))
                    "l" -> d.putLong(k, x.getLong("v"))
                    "f" -> d.putFloat(k, x.getDouble("v").toFloat())
                    "s" -> d.putStringSet(k, x.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() })
                    else -> d.putString(k, x.getString("v"))
                }
            }
            d.commit()
        }
        val dosyalar = veri.optJSONObject("dosyalar") ?: JSONObject()
        DOSYALAR.forEach { ad ->
            val f = File(ctx.filesDir, ad)
            val b64 = dosyalar.optString(ad, "")
            if (b64.isEmpty()) f.delete() else f.writeBytes(Base64.decode(b64, Base64.NO_WRAP))
        }
    }

    fun dosyaAdi(): String = "gezer-yedek-" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(System.currentTimeMillis()) + ".gzy"

    fun oku(ctx: Context, uri: Uri): ByteArray = ctx.contentResolver.openInputStream(uri)!!.use { g ->
        val b = ByteArrayOutputStream(); val t = ByteArray(64 * 1024); var top = 0L
        while (true) { val n = g.read(t); if (n < 0) break; top += n; require(top < 200L * 1024 * 1024) { "Dosya çok büyük." }; b.write(t, 0, n) }
        b.toByteArray()
    }

    private fun anahtar(parola: CharArray, tuz: ByteArray, tur: Int): SecretKeySpec {
        val k = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(parola, tuz, tur, 256)).encoded
        return SecretKeySpec(k, "AES")
    }
}
