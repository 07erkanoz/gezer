package com.erkanoz.gezer.koleksiyon

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class KoleksiyonOgesi(val adres: String, val baslik: String, val zaman: Long)

/** Bir iş için toplanan sayfalar (ör. bir dava dosyası). */
data class Koleksiyon(val id: Long, val ad: String, val ogeler: List<KoleksiyonOgesi>)

/** Bir sayfaya yazılan not ve sayfada vurgulanan metinler. */
data class SayfaNotu(val adres: String, val baslik: String, val metin: String, val vurgular: List<String>, val zaman: Long)

/**
 * Koleksiyonlar (Edge gibi) ve sayfa notları/vurguları. Hepsi yalnız bu
 * telefonda, uygulamanın kendi klasöründe durur.
 */
class Koleksiyonlar(ctx: Context) {
    private val dosya = File(ctx.filesDir, "koleksiyonlar.json")
    val liste = mutableStateListOf<Koleksiyon>()
    /** Anahtar: parçasız adres (`#...` atılır). */
    val notlar = mutableStateMapOf<String, SayfaNotu>()

    init {
        runCatching {
            val o = JSONObject(dosya.readText())
            val k = o.optJSONArray("koleksiyonlar") ?: JSONArray()
            for (i in 0 until k.length()) {
                val x = k.getJSONObject(i)
                val og = x.getJSONArray("ogeler")
                liste.add(Koleksiyon(x.getLong("id"), x.getString("ad"), (0 until og.length()).map { j ->
                    val y = og.getJSONObject(j)
                    KoleksiyonOgesi(y.getString("a"), y.optString("b"), y.optLong("z"))
                }))
            }
            val n = o.optJSONArray("notlar") ?: JSONArray()
            for (i in 0 until n.length()) {
                val x = n.getJSONObject(i)
                val v = x.optJSONArray("v") ?: JSONArray()
                val not = SayfaNotu(x.getString("a"), x.optString("b"), x.optString("m"), (0 until v.length()).map { v.getString(it) }, x.optLong("z"))
                notlar[anahtar(not.adres)] = not
            }
        }
    }

    fun anahtar(adres: String) = adres.substringBefore('#')

    fun olustur(ad: String): Koleksiyon {
        val k = Koleksiyon(System.currentTimeMillis(), ad.trim().ifBlank { "Koleksiyon" }, emptyList())
        liste.add(0, k)
        yaz()
        return k
    }

    fun ekle(k: Koleksiyon, adres: String, baslik: String): Boolean {
        val i = liste.indexOfFirst { it.id == k.id }
        if (i < 0 || liste[i].ogeler.any { it.adres == adres }) return false
        liste[i] = liste[i].copy(ogeler = listOf(KoleksiyonOgesi(adres, baslik, System.currentTimeMillis())) + liste[i].ogeler)
        yaz()
        return true
    }

    fun cikar(k: Koleksiyon, o: KoleksiyonOgesi) {
        val i = liste.indexOfFirst { it.id == k.id }
        if (i < 0) return
        liste[i] = liste[i].copy(ogeler = liste[i].ogeler - o)
        yaz()
    }

    fun sil(k: Koleksiyon) { liste.removeAll { it.id == k.id }; yaz() }

    /** Paylaşmak için düz metin: başlık, adres ve (varsa) not. */
    fun metin(k: Koleksiyon): String = buildString {
        appendLine(k.ad)
        appendLine()
        k.ogeler.forEach { o ->
            appendLine("• ${o.baslik.ifBlank { o.adres }}")
            appendLine("  ${o.adres}")
            notlar[anahtar(o.adres)]?.let { n ->
                if (n.metin.isNotBlank()) appendLine("  Not: ${n.metin.replace("\n", "\n  ")}")
                n.vurgular.forEach { appendLine("  “$it”") }
            }
        }
    }

    fun not(adres: String): SayfaNotu? = notlar[anahtar(adres)]

    fun notYaz(adres: String, baslik: String, metin: String) {
        val a = anahtar(adres)
        val eski = notlar[a]
        if (metin.isBlank() && eski?.vurgular.isNullOrEmpty()) notlar.remove(a)
        else notlar[a] = SayfaNotu(a, baslik.ifBlank { eski?.baslik.orEmpty() }, metin, eski?.vurgular.orEmpty(), System.currentTimeMillis())
        yaz()
    }

    fun vurguEkle(adres: String, baslik: String, metin: String) {
        val t = metin.trim().take(1000)
        if (t.isEmpty()) return
        val a = anahtar(adres)
        val eski = notlar[a]
        notlar[a] = SayfaNotu(a, baslik.ifBlank { eski?.baslik.orEmpty() }, eski?.metin.orEmpty(),
            (eski?.vurgular.orEmpty() + t).distinct(), System.currentTimeMillis())
        yaz()
    }

    fun notSil(adres: String) { notlar.remove(anahtar(adres)); yaz() }

    private fun yaz() {
        val k = JSONArray()
        liste.forEach { x ->
            val og = JSONArray()
            x.ogeler.forEach { og.put(JSONObject().put("a", it.adres).put("b", it.baslik).put("z", it.zaman)) }
            k.put(JSONObject().put("id", x.id).put("ad", x.ad).put("ogeler", og))
        }
        val n = JSONArray()
        notlar.values.forEach { x ->
            n.put(JSONObject().put("a", x.adres).put("b", x.baslik).put("m", x.metin).put("v", JSONArray(x.vurgular)).put("z", x.zaman))
        }
        runCatching { dosya.writeText(JSONObject().put("koleksiyonlar", k).put("notlar", n).toString()) }
    }
}
