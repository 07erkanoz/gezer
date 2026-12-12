package com.erkanoz.gezer

import android.app.Application
import com.erkanoz.gezer.ayar.Ayarlar
import com.erkanoz.gezer.indirme.IndirmeYoneticisi
import com.erkanoz.gezer.kasa.SifreKasasi
import com.erkanoz.gezer.yerimi.YerImleri

/** Etkinlikten bağımsız yaşayan depolar: indirmeler, yer imleri, şifre kasası. */
class GezerApp : Application() {
    val indirmeler by lazy { IndirmeYoneticisi(this) }
    val yerImleri by lazy { YerImleri(this) }
    val kasa by lazy { SifreKasasi(this) }
    val ayarlar by lazy { Ayarlar(this) }
    val koleksiyonlar by lazy { com.erkanoz.gezer.koleksiyon.Koleksiyonlar(this) }
    val izinler by lazy { com.erkanoz.gezer.izin.SiteIzinleri(this) }
    val gecmis by lazy { com.erkanoz.gezer.gecmis.Gecmis(this) }
    val guncelleyici by lazy { com.erkanoz.gezer.guncelleme.Guncelleyici(this) }
    val ikonlar by lazy { com.erkanoz.gezer.ikon.Ikonlar(this) }
    val engelleyici by lazy { com.erkanoz.gezer.engel.Engelleyici(this) }
    /** Linux Gezer ile eşitleme (LifeOS sunucusu üzerinden, uçtan uca şifreli). */
    val esitleme by lazy { com.erkanoz.gezer.esitleme.Esitleme(this) }

    override fun onCreate() {
        super.onCreate()
        engelleyici // listeyi arka planda yüklemeye başla: ilk sayfa beklemesin
    }
}
