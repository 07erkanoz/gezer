package com.erkanoz.gezer.esitleme

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class EsitlemeTest {
    @Test fun muhurBlokYerineBagli() {
        val k = Sifre.rastgeleBayt(32)
        val a = Sifre.aad("g1", "lib")
        val m = Sifre.muhurle(k, a, "merhaba".toByteArray())
        assertEquals("merhaba", Sifre.ac(k, a, m)!!.toString(Charsets.UTF_8))
        assertNull("başka kapsama taşınamaz", Sifre.ac(k, Sifre.aad("g1", "tabs-x"), m))
        assertNull(Sifre.ac(Sifre.rastgeleBayt(32), a, m))
        val ham = Base64.getDecoder().decode(m)
        ham[20] = (ham[20].toInt() xor 1).toByte()
        assertNull("değiştirilmiş blok reddedilir", Sifre.ac(k, a, Base64.getEncoder().encodeToString(ham)))
        // nonce(12) + "merhaba"(7) + etiket(16)
        assertEquals(35, Base64.getDecoder().decode(m).size)
    }

    /** Node (OpenSSL) ile üretilmiş blok: `chacha20-poly1305`, anahtar 0..31, nonce 0..11, AAD "gezer/1|g|name". */
    @Test fun baskaUygulamaninBlogunuAcar() {
        val k = ByteArray(32) { it.toByte() }
        val blok = "AAECAwQFBgcICQoLxZJmdVFqeahgaweYEml0n9nDX9xP"
        assertEquals("Linux", Sifre.ac(k, "gezer/1|g|name", blok)?.toString(Charsets.UTF_8))
    }

    @Test fun eslesmeKodu() {
        val k = ByteArray(32) { 7 }
        val g = "0123456789abcdef0123456789abcdef"
        val kod = Sifre.kodOlustur("https://avukathesap.com", g, k, "abcdefghijklmnopqrstuvwx")
        val c = EslesmeKodu.coz(kod).getOrThrow()
        assertEquals("https://avukathesap.com", c.sunucu)
        assertEquals(g, c.halka)
        assertTrue(c.anahtar.contentEquals(k))
        // Linux'un ürettiği biçim (url crate: sunucu yüzde kodlu)
        val linux = "gezer-esitle://katil?s=https%3A%2F%2Favukathesap.com&g=$g&k=${Sifre.b64url(k)}&j=abcdefghijklmnopqrstuvwx"
        assertEquals("https://avukathesap.com", EslesmeKodu.coz(linux).getOrThrow().sunucu)
        assertTrue(EslesmeKodu.coz("https://ornek.tr").isFailure)
        assertTrue("http yalnız yerelde", EslesmeKodu.coz(linux.replace("https%3A", "http%3A")).isFailure)
        assertTrue(EslesmeKodu.coz(linux.replace("&g=$g", "&g=xyz")).isFailure)
        assertTrue(EslesmeKodu.coz(linux.replace("&j=abcdefghijklmnopqrstuvwx", "&j=kisa")).isFailure)
        assertNotNull(Sifre.sunucuTemizle("http://127.0.0.1:47900"))
        assertNull(Sifre.sunucuTemizle("https://u:p@ornek.tr"))
        assertEquals("https://avukathesap.com", Sifre.sunucuTemizle("https://avukathesap.com/"))
    }

    private fun im(adres: String, u: Long, sil: Boolean = false, b: String = "b") = SyncYerImi("i", b, adres, "", u, sil)

    @Test fun birlestirmeKurali() {
        val yerel = SyncBundle(listOf(im("https://a.tr/", 10), im("https://b.tr/", 10), im("https://c.tr/", 10, b = "yerel")), emptyList())
        val uzak = SyncBundle(listOf(
            im("https://a.tr/", 10, sil = true), // aynı saniye: silme kazanır
            im("https://b.tr/", 9, sil = true),  // eski: yerel kalır
            im("https://c.tr/", 10, b = "uzak"), // tam eşit: yerel kalır
            im("https://d.tr/", 1),              // yeni
            im("javascript:alert(1)", 99),       // web değil: atlanır
        ), emptyList())
        val m = SyncBundle.birlestir(yerel, uzak).yerImleri.associateBy { it.adres }
        assertTrue(m["https://a.tr/"]!!.silindi)
        assertFalse(m["https://b.tr/"]!!.silindi)
        assertEquals("yerel", m["https://c.tr/"]!!.baslik)
        assertNotNull(m["https://d.tr/"])
        assertEquals(4, m.size)
        // Sıra ters de olsa iki cihaz aynı sonuca varır
        val ters = SyncBundle.birlestir(uzak, yerel).yerImleri.associateBy { it.adres }
        assertTrue(ters["https://a.tr/"]!!.silindi)
    }

    @Test fun bundleJsonGidisDonus() {
        val b = SyncBundle(listOf(im("https://a.tr/", 5)), listOf(
            SyncNot("n1", "https://a.tr/", "A", "alıntı", "not", "", 1, 2, false, listOf("v1", "v2"))), 7)
        val c = SyncBundle.coz(JSONObject(b.json().toString()))
        assertEquals(b.yerImleri, c.yerImleri)
        assertEquals(b.notlar, c.notlar)
        assertEquals(b.ozet(), SyncBundle(b.yerImleri.reversed(), b.notlar, 99).ozet())
    }

    @Test fun gelenPaylasimTemizlenir() {
        val c = Cihaz("d", "Telefon", "android", 0)
        assertNull(Paylasim.temizle(Paylasim("1", "link", "", "javascript:alert(1)", "", zaman = 1), c, 10))
        assertNull(Paylasim.temizle(Paylasim("1", "exe", "", "", "x", zaman = 1), c, 10))
        val p = Paylasim.temizle(Paylasim("1", "link", "x".repeat(400), "https://ornek.tr", "", zaman = 99), c, 10)!!
        assertEquals("Telefon", p.gonderen)
        assertEquals(300, p.baslik.length)
        assertEquals(10, p.zaman)
    }
}
