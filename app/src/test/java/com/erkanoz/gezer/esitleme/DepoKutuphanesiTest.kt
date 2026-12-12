package com.erkanoz.gezer.esitleme

import com.erkanoz.gezer.koleksiyon.Koleksiyonlar
import com.erkanoz.gezer.yerimi.YerImleri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Android depolarının `lib` bloğuna eşlenmesi: yer imleri, alıntılar, sayfa notları ve silme izleri. */
class DepoKutuphanesiTest {
    private val dizin: File = Files.createTempDirectory("gezer-depo").toFile()
    private fun yerImleri() = YerImleri(File(dizin, "yerimleri.json"))
    private fun koleksiyonlar() = Koleksiyonlar(File(dizin, "koleksiyonlar.json"))

    @Test fun silmeIzleriKalicidirVeGider() {
        val y = yerImleri()
        var durtme = 0
        y.degisti = { durtme++ }
        y.ekle("LifeOS", "https://lifeos.com.tr/")
        y.cikar("https://lifeos.com.tr/")
        assertEquals(2, durtme)
        // Yeniden açınca iz durur, yer imi görünmez
        val y2 = yerImleri()
        assertFalse(y2.kayitli("https://lifeos.com.tr/"))
        val d = y2.disaAktar().single()
        assertTrue(d.silindi)
        assertTrue(d.guncel > 0)
        // Yeniden eklenince iz kalkar
        y2.ekle("LifeOS", "https://lifeos.com.tr/")
        assertFalse(y2.disaAktar().single().silindi)
    }

    @Test fun linuxBloguylaBirlestirme() {
        val y = yerImleri(); val k = koleksiyonlar()
        y.ekle("Yerel", "https://yerel.tr/")
        k.alintiEkle("https://mevzuat.gov.tr/tmk", "TMK", "Herkes haklarını kullanırken", metneBaglanti = false)
        k.notYaz("https://lifeos.com.tr/#bolum", "LifeOS", "sayfa notu")
        k.vurguEkle("https://lifeos.com.tr/", "LifeOS", "vurgu bir")
        k.vurguEkle("https://lifeos.com.tr/", "LifeOS", "vurgu iki")
        val lib = DepoKutuphanesi(y, k)
        val yerel = lib.disaAktar()
        assertEquals(1, yerel.yerImleri.size)
        assertEquals(2, yerel.notlar.size)
        val sayfa = yerel.notlar.single { it.id.startsWith("sayfa-") }
        assertEquals("https://lifeos.com.tr/", sayfa.adres)
        assertEquals("vurgu bir\n\nvurgu iki", sayfa.alinti)
        assertEquals("sayfa notu", sayfa.not)

        // Linux'tan gelen blok: yeni yer imi, yerelin silinmesi (daha yeni), yeni not, alıntının silinmesi,
        // sayfa notunun Linux'ta düzenlenmiş hali (highlights alanı yok: quote bölünür).
        val alinti = yerel.notlar.single { !it.id.startsWith("sayfa-") }
        val ileride = SyncBundle.simdiSn() + 5
        val uzak = SyncBundle(
            listOf(
                SyncYerImi("bm1", "LifeOS", "https://lifeos.com.tr/", "Hukuk", ileride, false),
                SyncYerImi("x", "", "https://yerel.tr/", "", ileride, true),
            ),
            listOf(
                SyncNot("qn1", "https://avukatos.com.tr/", "AvukatOS", "", "yalnız not", "", 100, 100, false),
                alinti.copy(guncel = ileride, silindi = true),
                sayfa.copy(alinti = "vurgu bir\n\nvurgu üç", not = "Linux'ta düzenlendi", guncel = ileride, vurgular = null),
            ),
        )
        assertTrue(lib.birlestir(uzak))
        assertTrue(y.kayitli("https://lifeos.com.tr/"))
        assertEquals("Hukuk", y.liste.first { it.adres == "https://lifeos.com.tr/" }.klasor)
        assertFalse(y.kayitli("https://yerel.tr/"))
        assertEquals(listOf("qn1"), k.alintilar.map { it.sid })
        assertEquals("yalnız not", k.alintilar.single().not)
        val n = k.not("https://lifeos.com.tr/")!!
        assertEquals("Linux'ta düzenlendi", n.metin)
        assertEquals(listOf("vurgu bir", "vurgu üç"), n.vurgular)
        // Aynı blok ikinci kez gelirse değişiklik yok
        assertFalse(lib.birlestir(uzak))

        // Diske yazıldı ve yeniden okununca aynı blok çıkar
        val yeniden = DepoKutuphanesi(yerImleri(), koleksiyonlar()).disaAktar()
        assertEquals(lib.disaAktar().ozet(), yeniden.ozet())
        assertTrue(yeniden.notlar.any { it.id == alinti.id && it.silindi })
    }
}
