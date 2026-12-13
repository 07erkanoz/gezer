package com.erkanoz.gezer.esitleme

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * `lib` bloğundaki yer imi. Zamanlar Unix saniyesi. `pos`: klasör içindeki sıra (0 = sırasız, JSON'da yok).
 * `ek`: bu sürümün tanımadığı alanlar (JSON nesnesi metni); yeniden yazarken aynen geri konur.
 */
data class SyncYerImi(
    val id: String, val baslik: String, val adres: String, val klasor: String,
    val guncel: Long, val silindi: Boolean, val pos: Double = 0.0, val ek: String = "",
) {
    companion object {
        val BILINEN = setOf("id", "title", "url", "folder", "updatedAt", "deleted", "pos")
    }
}

/**
 * `lib` bloğundaki not ya da alıntı (Linux'ta `QuoteNote`). `vurgular` Android'e özgü ek alandır
 * (`highlights`): Linux onu okumaz; yoksa `quote` boş satırlarla bölünür.
 */
data class SyncNot(
    val id: String, val adres: String, val sayfaBasligi: String, val alinti: String, val not: String,
    val koleksiyon: String, val olusturma: Long, val guncel: Long, val silindi: Boolean,
    val vurgular: List<String>? = null,
)

data class SyncBundle(val yerImleri: List<SyncYerImi>, val notlar: List<SyncNot>, val disaAktarma: Long = simdiSn()) {

    fun json(): JSONObject = JSONObject()
        .put("version", 1)
        .put("exportedAt", disaAktarma)
        .put("bookmarks", JSONArray().apply {
            yerImleri.forEach {
                val o = it.ek.takeIf { e -> e.isNotEmpty() }?.let { e -> runCatching { JSONObject(e) }.getOrNull() } ?: JSONObject()
                o.put("id", it.id).put("title", it.baslik).put("url", it.adres).put("folder", it.klasor)
                    .put("updatedAt", it.guncel).put("deleted", it.silindi)
                if (it.pos != 0.0) o.put("pos", it.pos)
                put(o)
            }
        })
        .put("notes", JSONArray().apply {
            notlar.forEach { n ->
                val o = JSONObject().put("id", n.id).put("url", n.adres).put("pageTitle", n.sayfaBasligi).put("quote", n.alinti)
                    .put("note", n.not).put("collection", n.koleksiyon).put("createdAt", n.olusturma)
                    .put("updatedAt", n.guncel).put("deleted", n.silindi)
                n.vurgular?.let { o.put("highlights", JSONArray(it)) }
                put(o)
            }
        })
        .put("continueUrls", JSONArray())

    /** Sıra ve dışa aktarma zamanından bağımsız içerik özeti (son yüklenenle karşılaştırmak için). */
    fun ozet(): String {
        val b = yerImleri.map { "${it.adres}|${it.baslik}|${it.klasor}|${it.guncel}|${it.silindi}|${it.pos}|${it.ek}" }.sorted()
        val n = notlar.map { "${it.id}|${it.guncel}|${it.silindi}|${it.adres}|${it.alinti.length}|${it.not.length}" }.sorted()
        val md = MessageDigest.getInstance("SHA-256")
        (b + "##" + n).forEach { md.update(it.toByteArray()); md.update(0) }
        return Sifre.onaltilik(md.digest())
    }

    companion object {
        fun simdiSn() = System.currentTimeMillis() / 1000

        /** Zaman alanları sayı olmalı; eksik ya da bozuk kayıt atlanır. */
        fun coz(o: JSONObject): SyncBundle {
            val bm = o.optJSONArray("bookmarks") ?: JSONArray()
            val nt = o.optJSONArray("notes") ?: JSONArray()
            val yerImleri = (0 until bm.length()).mapNotNull { i ->
                val x = bm.optJSONObject(i) ?: return@mapNotNull null
                val adres = x.optString("url")
                if (!Sifre.webAdresi(adres)) return@mapNotNull null
                val pos = x.optDouble("pos", 0.0).takeIf { it.isFinite() } ?: 0.0
                val ek = JSONObject().also { e -> x.keys().forEach { k -> if (k !in SyncYerImi.BILINEN) e.put(k, x.get(k)) } }
                SyncYerImi(x.optString("id").take(64), x.optString("title").take(500), adres.take(4000),
                    x.optString("folder").take(300), x.optLong("updatedAt").coerceAtLeast(0), x.optBoolean("deleted"),
                    pos, if (ek.length() == 0) "" else ek.toString().takeIf { it.length <= 4000 } ?: "")
            }
            val notlar = (0 until nt.length()).mapNotNull { i ->
                val x = nt.optJSONObject(i) ?: return@mapNotNull null
                val adres = x.optString("url")
                val id = x.optString("id")
                if (!Sifre.webAdresi(adres) || id.isEmpty() || id.length > 128) return@mapNotNull null
                val v = x.optJSONArray("highlights")
                SyncNot(id, adres.take(4000), x.optString("pageTitle").take(500), x.optString("quote").take(20_000),
                    x.optString("note").take(20_000), x.optString("collection").take(300),
                    x.optLong("createdAt").coerceAtLeast(0), x.optLong("updatedAt").coerceAtLeast(0), x.optBoolean("deleted"),
                    v?.let { a -> (0 until a.length()).map { a.optString(it).take(1000) }.filter { it.isNotBlank() } })
            }
            return SyncBundle(yerImleri, notlar, o.optLong("exportedAt"))
        }

        /**
         * Protokolün birleştirme kuralı: `(updatedAt, deleted)` çifti büyük olan kazanır
         * (aynı saniyede silme kazanır); tam eşitlikte yerel kalır. Linux `merge_sync` ile aynı.
         */
        fun uzakKazanir(yerelGuncel: Long, yerelSilindi: Boolean, uzakGuncel: Long, uzakSilindi: Boolean): Boolean =
            uzakGuncel > yerelGuncel || (uzakGuncel == yerelGuncel && uzakSilindi && !yerelSilindi)

        /** Yer imleri `url`, notlar `id` ile eşleşir. Yerel sıra korunur, yeni kayıtlar sona eklenir. */
        fun birlestir(yerel: SyncBundle, uzak: SyncBundle): SyncBundle {
            val bm = LinkedHashMap<String, SyncYerImi>()
            yerel.yerImleri.forEach { bm[it.adres] = it }
            uzak.yerImleri.filter { Sifre.webAdresi(it.adres) }.forEach { r ->
                val l = bm[r.adres]
                if (l == null || uzakKazanir(l.guncel, l.silindi, r.guncel, r.silindi)) bm[r.adres] = r
            }
            val nt = LinkedHashMap<String, SyncNot>()
            yerel.notlar.forEach { nt[it.id] = it }
            uzak.notlar.filter { Sifre.webAdresi(it.adres) }.forEach { r ->
                val l = nt[r.id]
                if (l == null || uzakKazanir(l.guncel, l.silindi, r.guncel, r.silindi)) nt[r.id] = r
            }
            return SyncBundle(bm.values.toList(), nt.values.toList(), yerel.disaAktarma)
        }
    }
}

/** Eşitlemenin yer imi ve not deposuna erişimi. Android'de `YerImleri` + `Koleksiyonlar`; testte bellek. */
interface KutuphaneKaynagi {
    fun disaAktar(): SyncBundle

    /** Uzak bloğu yerelle birleştirip kaydeder. Değişiklik olduysa true. */
    fun birlestir(uzak: SyncBundle): Boolean
}
