package com.erkanoz.gezer

import com.erkanoz.gezer.uyap.UyapProtokol
import com.erkanoz.gezer.uyap.UyapProtokol.Gecersiz
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.net.URLEncoder
import java.time.Instant

/**
 * Eklentinin `test/worker.test.mjs` içindeki doğrulama vakalarının karşılığı.
 * Akış örnekleri oradaki `flow()`, `webFlow()`, `uetsFlow()` ile aynı kurulur.
 */
class UyapProtokolTest {
    private val auth = "https://giris.turkiye.gov.tr/OAuth2AuthorizationServer/AuthorizationController?"
    private val callback = "https://mobilws.uyap.gov.tr/portaldmz/avukat.html"
    private fun q(vararg p: Pair<String, String>) =
        p.joinToString("&") { (k, v) -> URLEncoder.encode(k, Charsets.UTF_8) + "=" + URLEncoder.encode(v, Charsets.UTF_8) }
    private val simdi = System.currentTimeMillis()
    private fun bitis(ms: Long = 600_000) = Instant.ofEpochMilli(simdi + ms).toString()

    private fun mobil(state: String = "a".repeat(43)) = auth + q("response_type" to "code",
        "scope" to "Kimlik-Dogrula;Ad-Soyad", "redirect_uri" to callback,
        "client_id" to "27e1dfc0-8536-11e4-b4a9-0800200c9a66", "state" to state, "loginTypeIndex" to "1")
    private fun web(state: String = "0") = auth + q("response_type" to "code", "scope" to "Kimlik-Dogrula",
        "redirect_uri" to "https://avukat.uyap.gov.tr/login.uyap",
        "client_id" to "27e1dfc0-8536-11e4-b4a9-0800200c9a66", "state" to state, "loginTypeIndex" to "2")
    private fun uets(state: String = "U".repeat(20) + "7".repeat(20)) = auth + q("response_type" to "code",
        "client_id" to "3eb20db1-e7a9-441e-9535-9a4f6d0da604", "state" to state, "scope" to "Kimlik-Dogrula",
        "redirect_uri" to "https://api.etebligat.gov.tr/v1/auth/_edevlet")

    private fun dogrula(url: String, state: String, flowId: String = "a".repeat(32), son: String = bitis()) =
        UyapProtokol.akisDogrula(flowId, state, son, url, simdi)

    @Test fun mobilAkisKabul() {
        val a = dogrula(mobil(), "a".repeat(43))
        assertEquals("mobil", a.profil)
        assertEquals(callback, a.donusAdresi)
    }

    @Test fun webAkisiStateSifirKabul() = assertEquals("web", dogrula(web(), "0").profil)

    @Test fun uetsAkisiKabul() = assertEquals("uets", dogrula(uets(), "U".repeat(20) + "7".repeat(20)).profil)

    @Test fun bozukAkislarReddedilir() {
        val st = "a".repeat(43)
        assertThrows(Gecersiz::class.java) { dogrula(mobil(), st, son = Instant.ofEpochMilli(0).toString()) }
        assertThrows(Gecersiz::class.java) { dogrula(mobil(), st, son = bitis(20 * 60_000)) }
        assertThrows(Gecersiz::class.java) { dogrula(mobil() + "&state=evil", st) }
        assertThrows(Gecersiz::class.java) { dogrula(mobil().replace("giris.turkiye.gov.tr", "evil.test"), st) }
        assertThrows(Gecersiz::class.java) { dogrula(mobil(), "b".repeat(43)) }
        assertThrows(Gecersiz::class.java) { dogrula(mobil("kisa"), "kisa") } // mobilde 32+ hane
        assertThrows(Gecersiz::class.java) { dogrula(mobil() + "#x", st) }
        assertThrows(Gecersiz::class.java) { dogrula(mobil(), st, flowId = "kisa") }
        assertThrows(Gecersiz::class.java) { dogrula(web().replace("loginTypeIndex=2", "loginTypeIndex=1"), "0") }
        val u = "U".repeat(20) + "7".repeat(20)
        assertThrows(Gecersiz::class.java) { dogrula(uets() + "&loginTypeIndex=1", u) }
        assertThrows(Gecersiz::class.java) { dogrula(uets().replace("3eb20db1", "27e1dfc0"), u) }
    }

    @Test fun donusAdresiTemizlenir() {
        val st = "a".repeat(43)
        val iyi = "$callback?code=example-code&state=$st"
        assertEquals(iyi, UyapProtokol.donusAdresi("$iyi&fazla=1", st, callback))
        for (url in listOf("$iyi&code=other-code", "$iyi#x", iyi.replace("mobilws.uyap.gov.tr", "evil.test"),
            "$callback?code=example-code&state=${"b".repeat(43)}", iyi.replace("example-code", "a")))
            assertNull(url, UyapProtokol.donusAdresi(url, st, callback))
    }

    @Test fun uetsPortalDonusu() {
        val st = "U".repeat(20) + "7".repeat(20)
        assertEquals("uets:$st", UyapProtokol.uetsDonusu("https://ptt.etebligat.gov.tr/login/?state=$st", st))
        assertNull(UyapProtokol.uetsDonusu("https://evil.test/login/?state=$st", st))
        assertNull(UyapProtokol.uetsDonusu("https://ptt.etebligat.gov.tr/login/?state=baska", st))
    }

    @Test fun tarihBicimleri() {
        assertEquals(0L, UyapProtokol.tarihCoz("1970-01-01T00:00:00.000Z"))
        assertEquals(0L, UyapProtokol.tarihCoz("1970-01-01T03:00:00+03:00"))
        assertNull(UyapProtokol.tarihCoz("dün"))
    }
}
