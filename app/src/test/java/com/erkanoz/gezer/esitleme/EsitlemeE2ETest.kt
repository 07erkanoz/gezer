package com.erkanoz.gezer.esitleme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.nio.file.Files

/** Bellekte kitaplık: Android depoları gibi aynı birleştirme kuralını kullanır. */
class BellekKutuphane : KutuphaneKaynagi {
    var b = SyncBundle(emptyList(), emptyList())
    override fun disaAktar() = b.copy(disaAktarma = SyncBundle.simdiSn())
    override fun birlestir(uzak: SyncBundle): Boolean {
        val yeni = SyncBundle.birlestir(b, uzak)
        val d = yeni.ozet() != b.ozet(); b = yeni; return d
    }
    fun ekle(adres: String, baslik: String, u: Long = SyncBundle.simdiSn()) {
        b = b.copy(yerImleri = b.yerImleri.filter { it.adres != adres } + SyncYerImi(Sifre.rastgeleKimlik(), baslik, adres, "", u, false))
    }
    fun sil(adres: String, u: Long = SyncBundle.simdiSn()) {
        b = b.copy(yerImleri = b.yerImleri.map { if (it.adres == adres) it.copy(guncel = u, silindi = true) else it })
    }
    fun var_(adres: String) = b.yerImleri.any { it.adres == adres && !it.silindi }
}

/**
 * Gerçek sunucuyla uçtan uca:
 *   GEZER_TEST_PORT=47900 node <gezerlinux>/server/test-gezer-sync.cjs
 *   GEZER_SYNC_TEST=http://127.0.0.1:47900 ./gradlew :app:testDebugUnitTest --tests '*EsitlemeE2ETest*'
 */
class EsitlemeE2ETest {
    private val sunucu = System.getenv("GEZER_SYNC_TEST")

    private fun motor(ad: String, lib: KutuphaneKaynagi, platform: String = "android"): EsitlemeMotoru {
        val d = Files.createTempDirectory("gezer-e2e-$ad").toFile()
        return EsitlemeMotoru(java.io.File(d, "esitleme.json"), lib, ad, platform).also { assertTrue(it.sunucuDegistir(sunucu!!)) }
    }

    @Test fun ikiCihazSunucuUzerindenEsitlenir() {
        assumeTrue("GEZER_SYNC_TEST verilmedi", !sunucu.isNullOrBlank())
        val libA = BellekKutuphane(); val libB = BellekKutuphane()
        val a = motor("masaustu", libA, "linux")
        val b = motor("telefon", libB)

        libA.ekle("https://lifeos.com.tr/", "LifeOS")
        libA.ekle("https://silinecek.tr/", "Silinecek")
        a.sekmeleriBildir(listOf(SekmeRef("https://avukatos.com.tr/dava", "Dava"), SekmeRef("file:///etc/passwd", "x")))

        val davet = a.davetOlustur().getOrThrow()
        val kod = EslesmeKodu.coz(davet.kod).getOrThrow()
        b.katil(kod).getOrThrow()
        assertTrue("kod tek kullanımlık", b.katil(kod).isFailure)
        assertTrue("başarısız katılım bağlantıyı bozmaz", b.bagli)

        assertTrue(a.esitle()); assertTrue(b.esitle())
        assertTrue("yer imi b'ye gelmeli", libB.var_("https://lifeos.com.tr/"))
        assertEquals(1, b.uzakSekmeler.size)
        assertEquals("masaustu", b.uzakSekmeler[0].ad)
        assertEquals(listOf("https://avukatos.com.tr/dava"), b.uzakSekmeler[0].sekmeler.map { it.adres })
        assertEquals(setOf("masaustu", "telefon"), b.cihazlar.map { it.ad }.toSet())

        // b'de silme, not ve paylaşım → a'ya
        libB.sil("https://silinecek.tr/", SyncBundle.simdiSn() + 1)
        libB.b = libB.b.copy(notlar = listOf(SyncNot("n1", "https://lifeos.com.tr/", "LifeOS", "alıntı", "not", "", 1, SyncBundle.simdiSn(), false)))
        b.sekmeleriBildir(listOf(SekmeRef("https://kiratahsil.com/", "Kira")))
        assertTrue(b.gonder("", "link", "Bak", "https://lifeos.com.tr/indir", ""))
        assertTrue(b.esitle()); assertTrue(a.esitle())
        assertFalse("silme eşitlenmeli", libA.var_("https://silinecek.tr/"))
        assertEquals(1, libA.b.notlar.size)
        assertTrue(a.paylasimlar.any { it.adres == "https://lifeos.com.tr/indir" && it.gonderen == "telefon" })
        assertEquals(1, a.okunmamis)
        assertEquals("https://kiratahsil.com/", a.uzakSekmeler.single().sekmeler.single().adres)
        assertEquals("", a.hata)

        // Çakışma: ikisi de değiştirip eşitler → 409 sonrası birleşir, ikisi aynı sonuca varır
        libA.ekle("https://a-tarafi.tr/", "A"); libB.ekle("https://b-tarafi.tr/", "B")
        assertTrue(a.esitle()); assertTrue(b.esitle()); assertTrue(a.esitle())
        assertEquals(libA.b.ozet(), libB.b.ozet())
        assertTrue(libA.var_("https://b-tarafi.tr/") && libB.var_("https://a-tarafi.tr/"))

        // Hedefli paylaşım yalnız hedefe
        val aId = a.baglanti!!.cihaz
        assertTrue(b.gonder(aId, "text", "", "", "yalnız sana"))
        assertTrue(b.esitle()); assertTrue(a.esitle())
        assertNotNull(a.paylasimlar.firstOrNull { it.metin == "yalnız sana" })

        // a, b'yi çıkarır → b'nin bir sonraki eşitlemesi 401 alır ve bağlantıyı unutur, verisine dokunmaz
        a.cihazCikar(b.baglanti!!.cihaz)
        assertFalse(b.esitle())
        assertFalse("çıkarılan cihaz halkadan düşmeli", b.bagli)
        assertTrue(libB.var_("https://lifeos.com.tr/"))
        a.cihazCikar("")
        assertFalse(a.bagli)
    }
}
