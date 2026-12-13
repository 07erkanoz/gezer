package com.erkanoz.gezer.esitleme

import com.erkanoz.gezer.koleksiyon.Koleksiyonlar
import com.erkanoz.gezer.yerimi.YerImleri
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Bellekte kasa: Android aynasıyla aynı birleştirme kuralı. */
class BellekKasa(var acik: Boolean = true) : KasaKaynagi {
    var b = KasaBundle.BOS
    override fun disaAktar() = if (acik) b else null
    override fun birlestir(uzak: KasaBundle): Boolean {
        val y = KasaBundle.birlestir(b, uzak); val d = y.ozet() != b.ozet(); b = y; return d
    }
    fun kaydet(koken: String, k: String, s: String, u: Long = SyncBundle.simdiSn()) {
        b = b.copy(kayitlar = b.kayitlar.filter { it.anahtar != "$koken\n$k" } + SyncSifre(koken, k, s, false, u, false))
    }
    fun sil(koken: String, k: String, u: Long) {
        b = b.copy(kayitlar = b.kayitlar.map { if (it.anahtar == "$koken\n$k") it.copy(sifre = "", guncel = u, silindi = true) else it })
    }
    fun sifre(koken: String, k: String) = b.kayitlar.firstOrNull { it.anahtar == "$koken\n$k" && !it.silindi }?.sifre
}

class KasaBloguTest {
    @Test fun kokenLinuxIleAyni() {
        assertEquals("https://www.amazon.com.tr", KasaBundle.koken("https://www.Amazon.com.tr/giris?x=1"))
        assertEquals("https://a.tr", KasaBundle.koken("https://a.tr:443/"))
        assertEquals("http://127.0.0.1:8080", KasaBundle.koken("http://127.0.0.1:8080/x"))
        assertNull(KasaBundle.koken("javascript:alert(1)"))
        assertNull(KasaBundle.koken("file:///etc/passwd"))
    }

    @Test fun birlestirmeLww() {
        val a = "https://a.tr"
        val yerel = KasaBundle(listOf(
            SyncSifre(a, "ali", "eski", false, 10, false),
            SyncSifre(a, "veli", "yerel", false, 10, false),
            SyncSifre(a, "can", "kalir", false, 10, false),
        ), listOf("https://banka.tr"))
        val uzak = KasaBundle(listOf(
            SyncSifre(a, "ali", "yeni", true, 11, false),     // daha yeni: uzak kazanır
            SyncSifre(a, "veli", "uzak", false, 10, false),   // eşit: yerel kalır
            SyncSifre(a, "can", "", false, 12, true),         // silme (mezar taşı)
            SyncSifre("https://b.tr/yol", "x", "s", false, 1, false), // yeni, koken düzelir
            SyncSifre(a, "", "s", false, 99, false),          // kullanıcısız: atlanır
            SyncSifre(a, "bos", "", false, 99, false),        // şifresiz ve silinmemiş: atlanır
        ), listOf("https://kumar.tr/"))
        val m = KasaBundle.birlestir(yerel, uzak).kayitlar.associateBy { it.anahtar }
        assertEquals("yeni", m["$a\nali"]!!.sifre); assertTrue(m["$a\nali"]!!.otomatik)
        assertEquals("yerel", m["$a\nveli"]!!.sifre)
        assertTrue(m["$a\ncan"]!!.silindi); assertEquals("", m["$a\ncan"]!!.sifre)
        assertEquals("s", m["https://b.tr\nx"]!!.sifre)
        assertEquals(4, m.size)
        assertEquals(setOf("https://banka.tr", "https://kumar.tr"), KasaBundle.birlestir(yerel, uzak).asla.toSet())
    }

    @Test fun linuxBiciminiOkurYazar() {
        val linux = """{"version":1,"entries":[{"origin":"https://www.amazon.com.tr","username":"ali@x.com","password":"p1",
            "autoLogin":true,"updatedAt":1797000000,"deleted":false},{"origin":"https://x.tr","username":"u","password":"",
            "autoLogin":false,"updatedAt":5,"deleted":true}],"neverSave":["https://banka.example"]}"""
        val b = KasaBundle.coz(JSONObject(linux))
        assertEquals(2, b.kayitlar.size)
        assertEquals(listOf("https://banka.example"), b.asla)
        val geri = KasaBundle.coz(JSONObject(b.json().toString()))
        assertEquals(b.kayitlar.toSet(), geri.kayitlar.toSet())
        assertEquals(b.ozet(), geri.ozet())
        val j = b.json().getJSONArray("entries").getJSONObject(0)
        assertEquals(setOf("origin", "username", "password", "autoLogin", "updatedAt", "deleted"), j.keys().asSequence().toSet())
        assertFalse("şifre günlüğe düşmez", b.kayitlar.toString().contains("p1"))
    }

    @Test fun yerImiPosVeBilinmeyenAlanlarKorunur() {
        val linux = """{"version":1,"bookmarks":[
            {"id":"1","title":"B","url":"https://b.tr/","folder":"Hukuk/Dava","updatedAt":5,"deleted":false,"pos":2.0,"renk":"kirmizi"},
            {"id":"2","title":"A","url":"https://a.tr/","folder":"Hukuk/Dava","updatedAt":5,"deleted":false,"pos":1.0},
            {"id":"3","title":"C","url":"https://c.tr/","folder":"Hukuk/Dava","updatedAt":9,"deleted":false}],"notes":[]}"""
        val b = SyncBundle.coz(JSONObject(linux))
        assertEquals(2.0, b.yerImleri[0].pos, 0.0)
        val j = b.json().getJSONArray("bookmarks")
        assertEquals("kirmizi", j.getJSONObject(0).getString("renk"))
        assertEquals(2.0, j.getJSONObject(0).getDouble("pos"), 0.0)
        assertFalse("pos 0 ise yazılmaz", j.getJSONObject(2).has("pos"))

        // Telefona uygulanınca sıra: pos 0 (en yeni) önce, sonra 1, 2; diske yazılıp yeniden okununca alanlar durur
        val d = Files.createTempDirectory("gezer-pos").toFile()
        val y = YerImleri(File(d, "y.json"))
        val lib = DepoKutuphanesi(y, Koleksiyonlar(File(d, "k.json")))
        lib.birlestir(b)
        assertEquals(listOf("https://c.tr/", "https://a.tr/", "https://b.tr/"), y.liste.map { it.adres })
        val geri = DepoKutuphanesi(YerImleri(File(d, "y.json")), Koleksiyonlar(File(d, "k.json"))).disaAktar()
        val bb = geri.yerImleri.single { it.adres == "https://b.tr/" }
        assertEquals(2.0, bb.pos, 0.0)
        assertEquals("kirmizi", JSONObject(bb.ek).getString("renk"))
        assertEquals(b.ozet(), geri.ozet())
    }

    /** Gerçek sunucuyla: GEZER_SYNC_TEST=http://127.0.0.1:47900 (bkz. EsitlemeE2ETest). */
    @Test fun sifrelerIkiCihazArasindaEsitlenir() {
        val sunucu = System.getenv("GEZER_SYNC_TEST")
        assumeTrue(!sunucu.isNullOrBlank())
        fun motor(ad: String, k: BellekKasa) = EsitlemeMotoru(Files.createTempDirectory("gezer-kasa-$ad").toFile().resolve("e.json"),
            BellekKutuphane(), ad).also { it.kasa = k; assertTrue(it.sunucuDegistir(sunucu!!)) }
        val ka = BellekKasa(); val kb = BellekKasa(acik = false)
        val a = motor("linux", ka); val b = motor("telefon", kb)
        b.katil(EslesmeKodu.coz(a.davetOlustur().getOrThrow().kod).getOrThrow()).getOrThrow()

        // Kasa boş ve uzakta blok yok: yüklenmez. Kapalı kasa hiç gitmez.
        kb.kaydet("https://gizli.tr", "u", "gitmemeli")
        assertTrue(a.esitle()); assertTrue(b.esitle())
        ka.kaydet("https://www.amazon.com.tr", "ali@x.com", "p1")
        assertTrue(a.esitle())
        kb.acik = true; b.kasaSifirla()
        assertTrue(b.hata, b.esitle())
        assertEquals("p1", kb.sifre("https://www.amazon.com.tr", "ali@x.com"))
        assertTrue(a.esitle())
        assertEquals("açılınca telefondaki de gider", "gitmemeli", ka.sifre("https://gizli.tr", "u"))

        // Silme mezar taşıyla gider; neverSave birleşir; çakışmada (409) ikisi aynı sonuca varır
        val t = SyncBundle.simdiSn() + 5
        kb.sil("https://www.amazon.com.tr", "ali@x.com", t)
        ka.kaydet("https://c.tr", "c", "linux", t)
        ka.b = ka.b.copy(asla = listOf("https://banka.example"))
        assertTrue(a.esitle()); assertTrue(b.esitle()); assertTrue(a.esitle())
        assertNull(ka.sifre("https://www.amazon.com.tr", "ali@x.com"))
        assertEquals("linux", kb.sifre("https://c.tr", "c"))
        assertEquals(listOf("https://banka.example"), kb.b.asla)
        assertEquals(ka.b.ozet(), kb.b.ozet())
        assertEquals("", a.hata); assertEquals("", b.hata)
    }
}
