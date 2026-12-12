package com.erkanoz.gezer.izin

import android.content.Context
import androidx.compose.runtime.mutableStateListOf

/** Bir sitenin bir izin türü için hatırlanan kararı. */
data class SiteIzni(val koken: String, val tur: String, val izin: Boolean) {
    val turAdi: String get() = when (tur) {
        KAMERA -> "Kamera"
        MIKROFON -> "Mikrofon"
        KONUM -> "Konum"
        KORUMALI -> "Korumalı içerik"
        UCUNCU_TARAF_CEREZ -> "Üçüncü taraf çerezleri"
        else -> tur
    }
    companion object {
        const val KAMERA = "kamera"
        const val MIKROFON = "mikrofon"
        const val KONUM = "konum"
        const val KORUMALI = "korumali"
        const val UCUNCU_TARAF_CEREZ = "ucuncuTarafCerez"
    }
}

/**
 * Site izinleri: kullanıcı "Her zaman" ya da "Engelle" dediyse hatırlanır.
 * "Bu sefer" hatırlanmaz. Ayarlar'dan sıfırlanabilir.
 */
class SiteIzinleri(ctx: Context) {
    private val t = ctx.getSharedPreferences("izinler", Context.MODE_PRIVATE)
    val liste = mutableStateListOf<SiteIzni>()

    init {
        t.all.forEach { (k, v) ->
            val (koken, tur) = k.split('|', limit = 2).let { if (it.size == 2) it[0] to it[1] else return@forEach }
            if (v is Boolean) liste.add(SiteIzni(koken, tur, v))
        }
    }

    fun karar(koken: String, tur: String): Boolean? = liste.firstOrNull { it.koken == koken && it.tur == tur }?.izin

    fun hatirla(koken: String, tur: String, izin: Boolean) {
        liste.removeAll { it.koken == koken && it.tur == tur }
        liste.add(SiteIzni(koken, tur, izin))
        t.edit().putBoolean("$koken|$tur", izin).apply()
    }

    fun unut(i: SiteIzni) {
        liste.remove(i)
        t.edit().remove("${i.koken}|${i.tur}").apply()
    }
}
