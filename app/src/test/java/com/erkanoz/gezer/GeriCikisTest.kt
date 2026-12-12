package com.erkanoz.gezer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeriCikisTest {
    @Test
    fun ayniAnaSayfadaIkiSaniyeIcindeIkinciGeriCikar() {
        val cikis = GeriCikis()
        assertFalse(cikis.basildi(1, 100))
        assertTrue(cikis.basildi(1, 1_900))
        assertFalse(cikis.basildi(1, 2_000))
    }

    @Test
    fun baskaSekmeSureAsimiVeSifirlamaYeniBirIlkBasmaSayilir() {
        val cikis = GeriCikis()
        assertFalse(cikis.basildi(1, 100))
        assertFalse(cikis.basildi(2, 200))
        assertFalse(cikis.basildi(2, 2_400))
        cikis.sifirla()
        assertFalse(cikis.basildi(2, 2_500))
        assertTrue(cikis.basildi(2, 2_600))
    }
}
