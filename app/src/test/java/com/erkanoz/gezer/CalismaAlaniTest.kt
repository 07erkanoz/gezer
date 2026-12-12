package com.erkanoz.gezer

import android.content.SharedPreferences
import com.erkanoz.gezer.sekme.Sekme
import com.erkanoz.gezer.sekme.SekmeYoneticisi
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CalismaAlaniTest {
    @Test
    fun calismaAlaniKayitliEkSekmeyiArkaPlandaGeriAcar() {
        val tercihler = bellekTercihleri()
        val y = SekmeYoneticisi(tercihler).apply { geriYukle() }
        y.yeni("https://example.com/sol")
        y.yeni("https://example.com/sag", yanBolmede = true)
        val alan = y.ciftKaydet("Dava")!!
        val ek = y.yeni("https://example.com/ek", goster = false).apply { baslik = "Ek dosya" }
        y.ciftSekmeleriniKaydet(alan, setOf(ek.adres, alan.sol))
        y.kapat(ek)

        val yeniden = SekmeYoneticisi(tercihler).apply { geriYukle() }
        val kayit = yeniden.ciftler.first { it.id == alan.id }
        assertEquals(listOf(ek.adres), kayit.ekSekmeler.map { it.adres })
        yeniden.ciftAc(kayit)
        assertEquals("Ek dosya", yeniden.sekmeler.single { it.adres == ek.adres }.baslik)
        assertEquals(alan.sol, yeniden.odakta?.adres)
    }

    @Test
    fun pdfGecmisiVeSekmeDurumuYenidenAcilincaKorunur() {
        val tercihler = bellekTercihleri()
        val y = SekmeYoneticisi(tercihler).apply { yerelArsiv = { it.startsWith("gezer-pdf:") }; geriYukle() }
        val ilk = y.yeni("gezer-pdf:bir.pdf#sayfa=3")
        y.pdfIlerle(ilk, "gezer-pdf:iki.pdf")
        val web = y.yeni("https://example.com/").apply { baslik = "Örnek"; uykuKaydirma = 160 }
        y.sekmeler.add(Sekme(1000L, "https://example.com/gizli", gizli = true))
        y.kaydet()

        val yeniden = SekmeYoneticisi(tercihler).apply { yerelArsiv = y.yerelArsiv; geriYukle() }
        val pdf = yeniden.sekmeler.single { it.id == ilk.id }
        assertTrue(yeniden.pdfGeri(pdf))
        assertEquals("gezer-pdf:bir.pdf#sayfa=3", pdf.adres)
        val webKaydi = yeniden.sekmeler.single { it.id == web.id }
        assertEquals("Örnek", webKaydi.baslik)
        assertEquals(160, webKaydi.uykuKaydirma)
        assertTrue(yeniden.sekmeler.none { it.adres.endsWith("/gizli") })
    }

    @Test
    fun eskiKayitlarAcilirVeSabitlenenAlanYenidenAcilincaOndeKalir() {
        val tercihler = bellekTercihleri()
        val y = SekmeYoneticisi(tercihler).apply { geriYukle() }
        assertTrue(y.ciftler.none { it.sabit })

        y.ciftSabitle(1, true)
        val yeniden = SekmeYoneticisi(tercihler).apply { geriYukle() }
        assertEquals(listOf(1L, 2L), yeniden.siraliCiftler.map { it.id })

        yeniden.ciftSabitle(1, false)
        assertEquals(listOf(2L, 1L), yeniden.siraliCiftler.map { it.id })
        assertFalse(SekmeYoneticisi(tercihler).apply { geriYukle() }.ciftler.last().sabit)
    }

    @Test
    fun sabitlenenAlaninDuzeniGuncelleninceSabitlemeKorunur() {
        val y = SekmeYoneticisi(bellekTercihleri()).apply { geriYukle() }
        y.ciftSabitle(1, true)
        y.yeni("https://example.com/sol")
        y.yeni("https://example.com/sag", yanBolmede = true)

        val guncel = y.ciftKaydet("Dava")!!
        assertEquals(1L, guncel.id)
        assertTrue(guncel.sabit)
        assertEquals("https://example.com/sag", guncel.sag)
    }

    @Test
    fun calismaAlaniAcikSekmeleriYenidenKullanirVeSecilenYaniOdaklar() {
        val tercihler = bellekTercihleri()
        val y = SekmeYoneticisi(tercihler).apply { geriYukle() }
        val sol = y.yeni("https://example.com/sol")
        val sag = y.yeni("https://example.com/sag", yanBolmede = true)
        val alan = y.ciftKaydet("Dava")!!
        val oncekiSayi = y.sekmeler.size

        y.ciftAc(alan, sagOdakli = true)
        assertSame(sol, y.etkin)
        assertSame(sag, y.odakta)
        assertEquals(oncekiSayi, y.sekmeler.size)
        val yeniden = SekmeYoneticisi(tercihler).apply { geriYukle() }
        assertEquals(sag.adres, yeniden.odakta?.adres)

        y.ciftAc(alan)
        assertSame(sol, y.odakta)
        assertSame(sag, y.yan)
    }

    private fun bellekTercihleri(): SharedPreferences {
        val kayitlar = mutableMapOf(
            "ciftler" to """[{"id":2,"ad":"Diğer"},{"id":1,"ad":"Dava"}]""",
        )
        val editorTipi = SharedPreferences.Editor::class.java
        val editor = Proxy.newProxyInstance(editorTipi.classLoader, arrayOf(editorTipi)) { nesne, metot, args ->
            when (metot.name) {
                "putString" -> { kayitlar[args[0] as String] = args[1] as String; nesne }
                "apply" -> null
                else -> error(metot.name)
            }
        }
        val tercihTipi = SharedPreferences::class.java
        return Proxy.newProxyInstance(tercihTipi.classLoader, arrayOf(tercihTipi)) { _, metot, args ->
            when (metot.name) {
                "edit" -> editor
                "getString" -> kayitlar[args[0] as String] ?: args[1]
                else -> error(metot.name)
            }
        } as SharedPreferences
    }
}
