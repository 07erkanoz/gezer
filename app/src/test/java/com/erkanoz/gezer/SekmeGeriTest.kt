package com.erkanoz.gezer

import android.content.SharedPreferences
import com.erkanoz.gezer.sekme.SekmeYoneticisi
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SekmeGeriTest {
    @Test
    fun sagBolmeBaslangicaDonerkenSolSekmeVeAcikSayfaKorunur() {
        val y = yonetici()
        val sol = y.yeni("https://example.com/sol")
        val sag = y.yeni("https://example.com/sag", yanBolmede = true)

        y.odaktaBaslangicaDon()
        y.odaktaBaslangicaDon()

        assertSame(sol, y.etkin)
        assertSame(y.yan, y.odakta)
        assertTrue(y.odakta!!.baslangicSayfasi)
        assertTrue(sag in y.sekmeler)
        assertEquals(3, y.sekmeler.size)
    }

    @Test
    fun solBolmeVarOlanBosSekmeyiKullanirVeSagBolmeyiKorur() {
        val y = yonetici()
        val sol = y.yeni("https://example.com/sol")
        val bos = y.yeni(goster = false)
        val sag = y.yeni("https://example.com/sag", yanBolmede = true)
        y.bolmeyeOdaklan(sol)

        y.odaktaBaslangicaDon()

        assertSame(bos, y.etkin)
        assertSame(bos, y.odakta)
        assertSame(sag, y.yan)
        assertTrue(sol in y.sekmeler)
        assertEquals(3, y.sekmeler.size)
    }

    private fun yonetici(): SekmeYoneticisi {
        val editorTipi = SharedPreferences.Editor::class.java
        val editor = Proxy.newProxyInstance(editorTipi.classLoader, arrayOf(editorTipi)) { nesne, metot, _ ->
            when (metot.name) {
                "putString" -> nesne
                "apply" -> null
                else -> error(metot.name)
            }
        }
        val tercihTipi = SharedPreferences::class.java
        val tercihler = Proxy.newProxyInstance(tercihTipi.classLoader, arrayOf(tercihTipi)) { _, metot, _ ->
            if (metot.name == "edit") editor else error(metot.name)
        } as SharedPreferences
        return SekmeYoneticisi(tercihler)
    }
}
