package com.erkanoz.gezer.sekme

import android.os.Bundle
import android.os.Parcel
import android.util.AtomicFile
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.File

/** WebView geçmişi uygulamaya özel dosyada kalır, dışarı verilen yedeğe girmez. */
internal class OturumDurumu(dosya: File) {
    private val kayit = AtomicFile(dosya)

    fun temizle() = kayit.delete()

    fun yaz(sekmeler: List<Sekme>) {
        val durum = Bundle()
        sekmeler.asSequence().filter { !it.gizli && it.adres.startsWith("http") }
            .filter { it.webView != null || it.uykuDurumu != null }
            .sortedByDescending { it.sonKullanim }.take(8).forEach { s ->
                val wv = s.webView
                val nav = runCatching {
                    if (wv == null) s.uykuDurumu else Bundle().apply {
                        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAVE_STATE)) {
                            WebViewCompat.saveState(wv, this, 64 * 1024, true)
                        } else wv.saveState(this)
                    }
                }.getOrNull() ?: return@forEach
                val bayt = nav.paketle()?.takeIf { it.size <= 72 * 1024 } ?: return@forEach
                durum.putBundle(s.id.toString(), Bundle().apply {
                    putString("adres", wv?.url ?: s.adres)
                    putByteArray("gecmis", bayt)
                })
            }
        val bayt = durum.paketle() ?: return
        runCatching {
            val akis = kayit.startWrite()
            try { akis.write(bayt); kayit.finishWrite(akis) }
            catch (hata: Exception) { kayit.failWrite(akis); throw hata }
        }
    }

    fun oku(sekmeler: List<Sekme>) {
        val durum = runCatching {
            kayit.openRead().use { it.readNBytes(640 * 1024 + 1) }
                .takeIf { it.size <= 640 * 1024 }?.paketiAc()
        }.getOrNull() ?: return
        sekmeler.forEach { s ->
            if (!s.gizli) runCatching {
                val kayitli = durum.getBundle(s.id.toString())
                if (kayitli?.getString("adres") == s.adres) s.uykuDurumu = kayitli?.getByteArray("gecmis")?.paketiAc()
            }
        }
    }

    private fun Bundle.paketle(): ByteArray? {
        val p = Parcel.obtain()
        return try { p.writeBundle(this); p.marshall() } catch (_: RuntimeException) { null } finally { p.recycle() }
    }

    private fun ByteArray.paketiAc(): Bundle? {
        val p = Parcel.obtain()
        return try { p.unmarshall(this, 0, size); p.setDataPosition(0); p.readBundle() }
        catch (_: RuntimeException) { null } finally { p.recycle() }
    }
}
