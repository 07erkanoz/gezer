package com.erkanoz.gezer.esitleme

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.R
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.erkanoz.gezer.GezerApp
import com.erkanoz.gezer.koleksiyon.Koleksiyonlar
import com.erkanoz.gezer.yerimi.YerImleri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.TimeUnit

/** Yer imleri ve notlar `lib` bloğuna: Android depolarıyla protokol arasındaki köprü. */
internal open class DepoKutuphanesi(private val yerImleri: YerImleri, private val koleksiyonlar: Koleksiyonlar) : KutuphaneKaynagi {
    protected open fun <T> anada(is_: () -> T): T = is_()

    override fun disaAktar() = anada { SyncBundle(yerImleri.disaAktar(), koleksiyonlar.disaAktar()) }

    override fun birlestir(uzak: SyncBundle) = anada {
        val m = SyncBundle.birlestir(SyncBundle(yerImleri.disaAktar(), koleksiyonlar.disaAktar()), uzak)
        val a = yerImleri.uygula(m.yerImleri)
        val b = koleksiyonlar.uygula(m.notlar)
        a || b
    }
}

/** Depolar Compose durumu tuttuğu için hep ana iş parçacığında okunur/yazılır. */
private class AndroidKutuphane(yerImleri: YerImleri, koleksiyonlar: Koleksiyonlar) : DepoKutuphanesi(yerImleri, koleksiyonlar) {
    override fun <T> anada(is_: () -> T): T =
        if (Looper.myLooper() == Looper.getMainLooper()) is_() else runBlocking(Dispatchers.Main) { is_() }
}

/**
 * Uygulamadaki eşitleme: motoru, Compose durumunu ve zamanlamayı bir arada tutar.
 * Uygulama öndeyken 60 sn'de bir, yerel değişiklikten 1,5 sn sonra; arka planda WorkManager ile 15 dk'da bir.
 */
class Esitleme(private val app: GezerApp) {
    private val ana = Handler(Looper.getMainLooper())
    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val durtme = Channel<Unit>(Channel.CONFLATED)
    private var dongu: Job? = null

    /** Motor durumu her değiştiğinde artar; okuyan Compose bileşenleri yeniden çizilir. */
    var surum by mutableIntStateOf(0)
        private set

    /** Dışarıdan gelen `gezer-esitle:` bağlantısı: yalnız kod alanını doldurur, kendiliğinden katılmaz. */
    var bekleyenKod by mutableStateOf<String?>(null)

    /** Açık (gizli olmayan) sekmeler; etkinlik verir, ana iş parçacığında çağrılır. */
    var sekmeKaynagi: (() -> List<SekmeRef>)? = null

    /** Yeni paylaşım gelince (ana iş parçacığında, uygulama öndeyken). Arka planda sekme/bağlantı sistem bildirimi olur. */
    var gelince: ((Paylasim) -> Unit)? = null

    @Volatile private var ondeMi = false

    val motor = EsitlemeMotoru(
        File(app.filesDir, "esitleme.json"),
        AndroidKutuphane(app.yerImleri, app.koleksiyonlar),
        varsayilanAd = "Gezer · " + (Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android"),
    ).also { m -> m.degisti = { ana.post { surum++ } } }

    /** Şifre kasasının `vault` bloğuyla eşitlenmesi (kapalıyken kasa halkaya hiç gitmez). */
    private val kasaEsitleyici = com.erkanoz.gezer.kasa.KasaEsitleyici(app, app.kasa, ::durt).also { motor.kasa = it }

    // Compose'dan okunan özellikler (surum'a abone olur)
    val bagli: Boolean get() { surum; return motor.bagli }
    val aktif: Boolean get() { surum; return motor.aktif }
    val sifreler: Boolean get() { surum; return kasaEsitleyici.acik }

    fun sifreleriAc(e: androidx.fragment.app.FragmentActivity, hata: (String) -> Unit) {
        kasaEsitleyici.ac(e, hata) { motor.kasaSifirla(); surum++; simdi() }
    }

    fun sifreleriKapat() { kasaEsitleyici.kapat(); surum++ }

    init {
        app.yerImleri.degisti = ::durt
        app.koleksiyonlar.degisti = ::durt
        zamanla()
    }

    fun durt() { if (motor.aktif) durtme.trySend(Unit) }

    /** Uygulama öne gelince başlar, arka plana geçince durur (arka planda WorkManager). */
    fun onde(acik: Boolean) {
        ondeMi = acik
        if (!acik) { dongu?.cancel(); dongu = null; sekmeleriAl(); if (motor.aktif) kapsam.launch { tur() }; return }
        if (dongu?.isActive == true) return
        dongu = kapsam.launch {
            delay(2_000)
            while (true) {
                if (motor.aktif) tur()
                withTimeoutOrNull(60_000) { durtme.receive() }
                delay(1_500) // peş peşe değişiklikleri tek turda topla
            }
        }
    }

    private fun sekmeleriAl() {
        val k = sekmeKaynagi ?: return
        if (Looper.myLooper() == Looper.getMainLooper()) motor.sekmeleriBildir(k())
    }

    /** Tek tur (IO iş parçacığında). Yeni gelen paylaşımları bildirir. */
    suspend fun tur(): Boolean {
        withContext(Dispatchers.Main) { sekmeleriAl() }
        val once = motor.paylasimlar.firstOrNull()?.id
        val oldu = withContext(Dispatchers.IO) { motor.esitle() }
        val gelen = motor.paylasimlar.takeWhile { it.id != once }.filter { it.gonderenId.isNotEmpty() }
        if (gelen.isNotEmpty()) withContext(Dispatchers.Main) {
            val g = gelince
            if (ondeMi && g != null) gelen.reversed().forEach(g)
            else gelen.filter { it.adres.isNotEmpty() }.forEach { bildirimGoster(it) }
        }
        zamanla()
        return oldu
    }

    /** "<cihaz> cihazından: <başlık>"; dokununca adres Gezer'de yeni sekmede açılır. */
    private fun bildirimGoster(p: Paylasim) {
        val nm = NotificationManagerCompat.from(app)
        if (!nm.areNotificationsEnabled()) return
        app.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(KANAL, "Diğer cihazlardan gelenler", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Öteki cihazdan gönderilen sekme ve bağlantılar" })
        val no = p.id.hashCode()
        val niyet = Intent(Intent.ACTION_VIEW, Uri.parse(p.adres)).setClass(app, MainActivity::class.java)
            .putExtra(android.provider.Browser.EXTRA_APPLICATION_ID, app.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val b = NotificationCompat.Builder(app, KANAL).setSmallIcon(R.drawable.ic_pusula)
            .setContentTitle("${p.gonderen} cihazından")
            .setContentText(p.baslik.ifBlank { p.adres })
            .setSubText(p.adres.substringAfter("://").substringBefore('/'))
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(app, no, niyet, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        runCatching { nm.notify(no, b.build()) }
    }

    fun simdi() { kapsam.launch { tur() } }

    fun katil(kod: EslesmeKodu, bitince: (Result<Unit>) -> Unit) {
        kapsam.launch {
            val r = motor.katil(kod)
            if (r.isSuccess) tur()
            withContext(Dispatchers.Main) { bekleyenKod = null; bitince(r) }
        }
    }

    fun davetOlustur(bitince: (Result<Davet>) -> Unit) {
        kapsam.launch {
            val r = motor.davetOlustur()
            if (r.isSuccess) { zamanla(); tur() }
            withContext(Dispatchers.Main) { bitince(r) }
        }
    }

    fun cihazCikar(id: String) { kapsam.launch { motor.cihazCikar(id); zamanla() } }

    fun etkinlestir(acik: Boolean) { motor.etkinlestir(acik); zamanla(); if (acik) simdi() }

    fun adDegistir(ad: String) { kapsam.launch { motor.adDegistir(ad) } }

    fun gonder(hedef: String, tur: String, baslik: String, adres: String, metin: String): Boolean =
        motor.gonder(hedef, tur, baslik, adres, metin).also { if (it) durt() }

    /** Arka plan eşitlemesi yalnız bir halkaya bağlıyken kurulu kalır. */
    private fun zamanla() {
        val wm = runCatching { WorkManager.getInstance(app) }.getOrNull() ?: return
        if (motor.aktif) {
            val is_ = PeriodicWorkRequestBuilder<EsitlemeIscisi>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(IS_ADI, ExistingPeriodicWorkPolicy.KEEP, is_)
        } else wm.cancelUniqueWork(IS_ADI)
    }

    companion object {
        const val IS_ADI = "gezer-esitleme"
        const val KANAL = "esitleme-gelen"
    }
}

/** Uygulama kapalıyken de eşitler (WorkManager, ağ varken 15 dk'da bir). */
class EsitlemeIscisi(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val e = (applicationContext as GezerApp).esitleme
        if (!e.motor.aktif) return Result.success()
        e.tur()
        return Result.success()
    }
}
