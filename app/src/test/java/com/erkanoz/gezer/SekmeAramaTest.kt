package com.erkanoz.gezer

import com.erkanoz.gezer.sekme.Sekme
import com.erkanoz.gezer.sekme.sekmelerdeAra
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SekmeAramaTest {
    @Test
    fun baslikAdresVeGrupBirlikteAranabilir() {
        val rapor = Sekme(1, "https://evrak.example.com/rapor").apply {
            baslik = "İşlem özeti"
            grup = "Duruşma"
        }
        val diger = Sekme(2, "https://diger.example.com").apply { baslik = "İşlem özeti" }

        assertEquals(listOf(rapor), sekmelerdeAra(listOf(rapor, diger), "islem EVRAK durusma", false))
        assertTrue(sekmelerdeAra(listOf(rapor, diger), "bulunmayan", false).isEmpty())
    }

    @Test
    fun kilitliGizliSekmeAramadaSonucVermez() {
        val gizli = Sekme(1, "https://example.com/ozel", gizli = true).apply { baslik = "Özel belge" }
        assertTrue(sekmelerdeAra(listOf(gizli), "ozel belge", true).isEmpty())
        assertEquals(listOf(gizli), sekmelerdeAra(listOf(gizli), "ozel belge", false))
    }
}
