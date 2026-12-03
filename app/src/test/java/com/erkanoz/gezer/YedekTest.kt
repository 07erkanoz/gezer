package com.erkanoz.gezer

import com.erkanoz.gezer.ayar.Yedek
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Şifreli yedeğin şifreleme katmanı (testte az turla; gerçek yedek 210.000 tur). */
class YedekTest {
    private val veri = """{"surum":1,"not":"Dava 2026/41 · ğüşıöç"}""".toByteArray()

    @Test fun dogruParolaIleAcilir() {
        val b = Yedek.sifrele(veri, "gizli-parola".toCharArray(), tur = 1000)
        assertArrayEquals(veri, Yedek.ac(b, "gizli-parola".toCharArray(), tur = 1000))
    }

    @Test fun yanlisParolaReddedilir() {
        val b = Yedek.sifrele(veri, "gizli-parola".toCharArray(), tur = 1000)
        assertThrows(IllegalArgumentException::class.java) { Yedek.ac(b, "yanlis-parola".toCharArray(), tur = 1000) }
    }

    @Test fun degistirilmisDosyaReddedilir() {
        val b = Yedek.sifrele(veri, "gizli-parola".toCharArray(), tur = 1000)
        b[b.size - 5] = (b[b.size - 5].toInt() xor 1).toByte()
        assertThrows(IllegalArgumentException::class.java) { Yedek.ac(b, "gizli-parola".toCharArray(), tur = 1000) }
    }

    @Test fun baskaDosyaReddedilir() {
        assertThrows(IllegalArgumentException::class.java) { Yedek.ac(ByteArray(100) { 7 }, "x".toCharArray(), tur = 1000) }
    }

    @Test fun herYedekFarkliTuzVeIvKullanir() {
        val a = Yedek.sifrele(veri, "p".toCharArray(), tur = 1000)
        val b = Yedek.sifrele(veri, "p".toCharArray(), tur = 1000)
        assertNotEquals(a.toList(), b.toList())
    }
}
