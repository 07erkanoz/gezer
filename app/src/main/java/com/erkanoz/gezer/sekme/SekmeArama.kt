package com.erkanoz.gezer.sekme

import java.text.Normalizer
import java.util.Locale

private val isaretler = Regex("\\p{M}+")
private val bosluklar = Regex("\\s+")

private fun aramaMetni(metin: String): String =
    Normalizer.normalize(metin.lowercase(Locale.ROOT).replace('ı', 'i'), Normalizer.Form.NFD)
        .replace(isaretler, "")

internal fun sekmelerdeAra(sekmeler: List<Sekme>, sorgu: String, gizliKilitli: Boolean): List<Sekme> {
    val kelimeler = aramaMetni(sorgu.trim()).split(bosluklar).filter { it.isNotEmpty() }
    return sekmeler.filter { s ->
        if (s.gizli && gizliKilitli) return@filter false
        val metin = aramaMetni("${s.gorunenBaslik} ${s.adres} ${s.grup.orEmpty()}")
        kelimeler.all { it in metin }
    }
}
