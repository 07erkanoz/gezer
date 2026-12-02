package com.erkanoz.gezer.indirme

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.erkanoz.gezer.GezerApp
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.R
import com.erkanoz.gezer.ui.boyutYaz

/**
 * İndirme sürerken uygulama arka plana geçse (ya da ekran kapansa) de
 * Android süreci kapatmasın diye ön plan hizmeti. Bildirimde ilerleme gösterir,
 * son indirme bitince kendini kapatır ve "İndirme bitti" bildirimi bırakır.
 */
class IndirmeServisi : Service() {
    private val ana = Handler(Looper.getMainLooper())
    private val bitenler = HashSet<Long>()
    private val app get() = application as GezerApp

    companion object {
        private const val KANAL = "indirmeler"
        private const val KANAL_BITTI = "indirme_bitti"
        private const val NO = 7101

        fun baslat(ctx: Context) {
            runCatching { ctx.startForegroundService(Intent(ctx, IndirmeServisi::class.java)) }
        }

        fun kanallar(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(KANAL, "Süren indirmeler", NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel(KANAL_BITTI, "Biten indirmeler", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        kanallar(this)
        app.indirmeler.liste.filter { it.durum == Durum.BITTI }.forEach { bitenler.add(it.id) }
        startForeground(NO, bildirim(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        ana.removeCallbacks(guncelle)
        ana.post(guncelle)
        return START_NOT_STICKY
    }

    private val guncelle = object : Runnable {
        override fun run() {
            val y = app.indirmeler
            val nm = getSystemService(NotificationManager::class.java)
            y.liste.filter { it.durum == Durum.BITTI && bitenler.add(it.id) }.forEach { bittiBildir(nm, it) }
            if (y.surenSayisi == 0) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return
            }
            nm.notify(NO, bildirim())
            ana.postDelayed(this, 1000)
        }
    }

    private fun acilis(): PendingIntent = PendingIntent.getActivity(this, 0,
        Intent(this, MainActivity::class.java).setAction(MainActivity.INDIRMELERI_AC).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun bildirim(): Notification {
        val suren = app.indirmeler.liste.filter { it.durum == Durum.SURUYOR }
        val inen = suren.sumOf { it.inen }
        val toplam = if (suren.all { it.toplam > 0 }) suren.sumOf { it.toplam } else -1L
        val b = Notification.Builder(this, KANAL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(if (suren.size == 1) suren[0].dosyaAdi else "${suren.size} dosya iniyor")
            .setContentText(if (toplam > 0) "${boyutYaz(inen)} / ${boyutYaz(toplam)}" else boyutYaz(inen))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(acilis())
        if (toplam > 0) b.setProgress(1000, (inen * 1000 / toplam).toInt(), false) else b.setProgress(0, 0, true)
        return b.build()
    }

    private fun bittiBildir(nm: NotificationManager, i: Indirme) {
        nm.notify((i.id % 100000).toInt() + 8000, Notification.Builder(this, KANAL_BITTI)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("İndirme bitti")
            .setContentText(i.dosyaAdi)
            .setAutoCancel(true)
            .setContentIntent(acilis())
            .build())
    }

    override fun onDestroy() {
        ana.removeCallbacks(guncelle)
        super.onDestroy()
    }
}
