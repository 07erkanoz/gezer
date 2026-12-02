package com.erkanoz.gezer

import com.erkanoz.gezer.guncelleme.Guncelleyici
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuncellemeTest {
    @Test fun surumKarsilastirma() {
        assertTrue(Guncelleyici.yeniMi("v0.1.2", "0.1.1"))
        assertTrue(Guncelleyici.yeniMi("v0.1.10", "0.1.9"))
        assertTrue(Guncelleyici.yeniMi("1.0", "0.9.9"))
        assertFalse(Guncelleyici.yeniMi("v0.1.1", "0.1.1"))
        assertFalse(Guncelleyici.yeniMi("v0.1.0", "0.1.1"))
        assertFalse(Guncelleyici.yeniMi("v0.1.1-beta", "0.1.1"))
    }
}
