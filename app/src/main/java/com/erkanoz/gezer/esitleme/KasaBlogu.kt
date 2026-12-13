package com.erkanoz.gezer.esitleme

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.security.MessageDigest

/**
 * `vault` bloğundaki giriş (Linux `vault::SyncEntry`). Anahtar: (`koken`, `kullanici`).
 * Silme mezar taşıdır: `silindi = true`, `sifre = ""`. Zaman Unix saniyesi.
 */
data class SyncSifre(
    val koken: String, val kullanici: String, val sifre: String,
    val otomatik: Boolean, val guncel: Long, val silindi: Boolean,
) {
    val anahtar: String get() = "$koken\n$kullanici"

    override fun toString() = "SyncSifre($koken, $kullanici, ***, $guncel, $silindi)" // şifre günlüğe düşmesin
}

/** Şifre kasası bloğu: `{"version":1,"entries":[…],"neverSave":[…]}`. Halkanın anahtarıyla, AAD `gezer/1|<halka>|vault`. */
data class KasaBundle(val kayitlar: List<SyncSifre>, val asla: List<String>) {

    fun bos() = kayitlar.isEmpty() && asla.isEmpty()

    fun json(): JSONObject = JSONObject()
        .put("version", 1)
        .put("entries", JSONArray().apply {
            kayitlar.sortedWith(compareBy({ it.koken }, { it.kullanici })).forEach {
                put(JSONObject().put("origin", it.koken).put("username", it.kullanici)
                    .put("password", if (it.silindi) "" else it.sifre).put("autoLogin", it.otomatik)
                    .put("updatedAt", it.guncel).put("deleted", it.silindi))
            }
        })
        .put("neverSave", JSONArray(asla.sorted()))

    /** Sıradan bağımsız içerik özeti (son yüklenenle karşılaştırmak için). Şifreler yalnız özetin içinde. */
    fun ozet(): String {
        val md = MessageDigest.getInstance("SHA-256")
        kayitlar.map { "${it.koken}\u0000${it.kullanici}\u0000${it.sifre}\u0000${it.otomatik}\u0000${it.guncel}\u0000${it.silindi}" }
            .sorted().forEach { md.update(it.toByteArray()); md.update(1) }
        md.update(2)
        asla.sorted().forEach { md.update(it.toByteArray()); md.update(1) }
        return Sifre.onaltilik(md.digest())
    }

    companion object {
        val BOS = KasaBundle(emptyList(), emptyList())

        /** `scheme://host[:port]`, yalnız http(s); yol, sorgu ve kullanıcı bilgisi atılır. Linux `origin_of` ile aynı. */
        fun koken(adres: String): String? = runCatching {
            val u = URI(adres.trim())
            val sema = u.scheme?.lowercase() ?: return null
            if (sema != "http" && sema != "https") return null
            val host = u.host?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
            val varsayilan = if (sema == "https") 443 else 80
            if (u.port > 0 && u.port != varsayilan) "$sema://$host:${u.port}" else "$sema://$host"
        }.getOrNull()

        /** Geçersiz girişler atlanır (Linux'un kabul ettiğiyle aynı sınırlar). */
        private fun gecerli(k: SyncSifre): SyncSifre? {
            val koken = koken(k.koken) ?: return null
            val kullanici = k.kullanici.trim()
            if (kullanici.isEmpty() || kullanici.length > 300 || k.sifre.length > 1000) return null
            if (!k.silindi && k.sifre.isEmpty()) return null
            return k.copy(koken = koken, kullanici = kullanici, sifre = if (k.silindi) "" else k.sifre)
        }

        fun coz(o: JSONObject): KasaBundle {
            val e = o.optJSONArray("entries") ?: JSONArray()
            val kayitlar = (0 until e.length()).mapNotNull { i ->
                val x = e.optJSONObject(i) ?: return@mapNotNull null
                gecerli(SyncSifre(x.optString("origin"), x.optString("username"), x.optString("password"),
                    x.optBoolean("autoLogin"), x.optLong("updatedAt").coerceAtLeast(0), x.optBoolean("deleted")))
            }
            val a = o.optJSONArray("neverSave") ?: JSONArray()
            val asla = (0 until a.length()).mapNotNull { koken(a.optString(it)) }.distinct()
            return KasaBundle(kayitlar, asla)
        }

        /**
         * LWW: uzaktaki kayıt yalnız `updatedAt` kesin büyükse kazanır (eşitse yerel kalır; Linux `merge_sync`).
         * Mezar taşları kalır. `neverSave` birleşimdir.
         */
        fun birlestir(yerel: KasaBundle, uzak: KasaBundle): KasaBundle {
            val m = LinkedHashMap<String, SyncSifre>()
            yerel.kayitlar.forEach { m[it.anahtar] = it }
            uzak.kayitlar.mapNotNull(::gecerli).forEach { r ->
                val l = m[r.anahtar]
                if (l == null || r.guncel > l.guncel) m[r.anahtar] = r
            }
            return KasaBundle(m.values.toList(), (yerel.asla + uzak.asla.mapNotNull(::koken)).distinct())
        }
    }
}

/** Eşitlemenin şifre kasasına erişimi. `disaAktar` null dönerse şifre eşitlemesi kapalıdır. */
interface KasaKaynagi {
    fun disaAktar(): KasaBundle?

    /** Uzak bloğu yerelle birleştirip kasaya uygular. Değişiklik olduysa true. */
    fun birlestir(uzak: KasaBundle): Boolean
}
