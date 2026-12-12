package com.erkanoz.gezer

import com.erkanoz.gezer.guncelleme.Guncelleyici
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuncellemeTest {
    @Test fun apkYalnizcaKendiSaglamaDosyasiylaEslesir() {
        val dosyalar = mapOf("gezer.apk" to "apk", "eski.apk.sha256" to "eski")
        assertNull(Guncelleyici.dogrulanabilirApk(dosyalar))
        assertEquals("apk" to "sha", Guncelleyici.dogrulanabilirApk(dosyalar + ("gezer.apk.sha256" to "sha")))
    }

    @Test fun sha256DosyasindaBuyukHarfVeDosyaAdiDesteklenir() {
        assertEquals("af".repeat(32), Guncelleyici.saglamaDegeri("AF".repeat(32) + " *gezer.apk\n"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun eksikSha256Reddedilir() {
        Guncelleyici.saglamaDegeri("abcdef  gezer.apk")
    }

    @Test fun surumKarsilastirma() {
        assertTrue(Guncelleyici.yeniMi("v0.1.2", "0.1.1"))
        assertTrue(Guncelleyici.yeniMi("v0.1.10", "0.1.9"))
        assertTrue(Guncelleyici.yeniMi("1.0", "0.9.9"))
        assertFalse(Guncelleyici.yeniMi("v0.1.1", "0.1.1"))
        assertFalse(Guncelleyici.yeniMi("v0.1.0", "0.1.1"))
        assertFalse(Guncelleyici.yeniMi("v0.1.1-beta", "0.1.1"))
    }
}
