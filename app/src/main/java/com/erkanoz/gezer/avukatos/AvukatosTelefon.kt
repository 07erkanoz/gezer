package com.erkanoz.gezer.avukatos

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.erkanoz.gezer.MainActivity
import com.erkanoz.gezer.R
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * AvukatOS'un telefona yaptırdığı işler: süre/duruşma hatırlatmaları (alarm),
 * AvukatOS bildirimleri (yalnız bildirim okuyabilen cihaz anahtarıyla yoklama),
 * mobil imza kodu. Hepsi yalnız AvukatOS sayfası Gezer içinde istediğinde kurulur.
 * UYAP'a hiçbir istek gitmez; yoklama yalnız AvukatOS sunucusuna gider.
 */
object AvukatosTelefon {
    const val KANAL_HATIRLATMA = "avukatos-hatirlatma"
    const val KANAL_BILDIRIM = "avukatos-bildirim"
    const val KANAL_IMZA = "avukatos-imza"
    private const val HATIRLAT = "com.erkanoz.gezer.AVUKATOS_HATIRLAT"
    private const val YOKLA = "com.erkanoz.gezer.AVUKATOS_YOKLA"
    private const val IMZA_BILDIRIM_NO = 7001
    private const val YOKLAMA_ARALIGI = 30 * 60_000L

    private fun tercih(ctx: Context) = ctx.getSharedPreferences("avukatos", Context.MODE_PRIVATE)

    fun kanallariKur(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(KANAL_HATIRLATMA, "AvukatOS hatırlatmaları", NotificationManager.IMPORTANCE_HIGH)
            .apply { description = "Duruşma ve süre hatırlatmaları" })
        nm.createNotificationChannel(NotificationChannel(KANAL_BILDIRIM, "AvukatOS bildirimleri", NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = "Tebligat, süre ve yeni evrak bildirimleri"; lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE })
        nm.createNotificationChannel(NotificationChannel(KANAL_IMZA, "Mobil imza kodu", NotificationManager.IMPORTANCE_HIGH))
    }

    /** Bildirime dokununca adres Gezer'de açılır (Gezer'in kendi isteği: geri tuşu uygulamadan çıkarmaz). */
    private fun acmaNiyeti(ctx: Context, adres: String, istek: Int): PendingIntent {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(adres)).setClass(ctx, MainActivity::class.java)
            .putExtra(android.provider.Browser.EXTRA_APPLICATION_ID, ctx.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(ctx, istek, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun goster(ctx: Context, kanal: String, no: Int, baslik: String, metin: String, adres: String?, kalici: Boolean = false) {
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        kanallariKur(ctx)
        val b = NotificationCompat.Builder(ctx, kanal).setSmallIcon(R.drawable.ic_pusula)
            .setContentTitle(baslik).setContentText(metin).setStyle(NotificationCompat.BigTextStyle().bigText(metin))
            .setAutoCancel(!kalici).setOngoing(kalici)
        adres?.let { b.setContentIntent(acmaNiyeti(ctx, it, no)) }
        runCatching { NotificationManagerCompat.from(ctx).notify(no, b.build()) }
    }

    // ── HATIRLATMALAR ────────────────────────────────────────────────────────

    /** Kesin alarm (izin varsa) ya da Doze'da da çalışan yakın alarm. Kayıt diskte: yeniden başlatmada geri kurulur. */
    fun hatirlatmaKur(ctx: Context, id: String, zaman: Long, baslik: String, ayrinti: String, adres: String): Boolean {
        if (zaman <= System.currentTimeMillis()) return false
        val liste = hatirlatmalar(ctx).apply { remove(id) }
        liste[id] = JSONObject().put("id", id).put("z", zaman).put("b", baslik).put("a", ayrinti).put("u", adres)
        kaydet(ctx, liste)
        alarmKur(ctx, id, zaman)
        return true
    }

    fun hatirlatmaSil(ctx: Context, id: String) {
        val liste = hatirlatmalar(ctx)
        if (liste.remove(id) != null) kaydet(ctx, liste)
        ctx.getSystemService(AlarmManager::class.java)?.cancel(alarmNiyeti(ctx, id))
    }

    private fun alarmNiyeti(ctx: Context, id: String) = PendingIntent.getBroadcast(ctx, id.hashCode(),
        Intent(ctx, AvukatosAlici::class.java).setAction(HATIRLAT).putExtra("id", id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun alarmKur(ctx: Context, id: String, zaman: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmNiyeti(ctx, id)
        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, pi)
    }

    private fun hatirlatmalar(ctx: Context): LinkedHashMap<String, JSONObject> {
        val m = LinkedHashMap<String, JSONObject>()
        runCatching {
            val d = JSONArray(tercih(ctx).getString("hatirlatmalar", "[]"))
            for (i in 0 until d.length()) d.getJSONObject(i).let { m[it.getString("id")] = it }
        }
        return m
    }

    private fun kaydet(ctx: Context, m: Map<String, JSONObject>) {
        val simdi = System.currentTimeMillis()
        val d = JSONArray()
        m.values.filter { it.optLong("z") > simdi - 86_400_000L }.takeLast(500).forEach { d.put(it) }
        tercih(ctx).edit().putString("hatirlatmalar", d.toString()).apply()
    }

    fun hatirlatmaCal(ctx: Context, id: String) {
        val h = hatirlatmalar(ctx)[id] ?: return
        goster(ctx, KANAL_HATIRLATMA, id.hashCode(), h.optString("b").ifBlank { "AvukatOS hatırlatması" },
            h.optString("a"), h.optString("u").ifBlank { null })
        hatirlatmaSil(ctx, id)
    }

    /** Telefon yeniden başladı: gelecekteki hatırlatmalar ve yoklama yeniden kurulur. */
    fun yenidenKur(ctx: Context) {
        val simdi = System.currentTimeMillis()
        hatirlatmalar(ctx).values.forEach { h -> h.optLong("z").takeIf { it > simdi }?.let { alarmKur(ctx, h.getString("id"), it) } }
        if (anahtar(ctx) != null) yoklamaPlanla(ctx)
    }

    // ── BİLDİRİMLER ──────────────────────────────────────────────────────────

    private fun anahtar(ctx: Context): Pair<String, String>? {
        val t = tercih(ctx)
        val a = t.getString("anahtar", null) ?: return null
        val u = t.getString("uc", null) ?: return null
        return a to u
    }

    /** Sayfa "Gezer'de bildirim al" dedi. Uç yalnız AvukatOS kökeninde /api/gezer/ altında olabilir. */
    fun abone(ctx: Context, anahtar: String, uc: String) {
        tercih(ctx).edit().putString("anahtar", anahtar).putString("uc", uc).putBoolean("ilkYoklama", true).apply()
        yoklamaPlanla(ctx)
        Thread { runCatching { yokla(ctx) } }.start()
    }

    fun iptal(ctx: Context, sunucuyaBildir: Boolean = true) {
        val a = anahtar(ctx)
        tercih(ctx).edit().remove("anahtar").remove("uc").remove("goruldu").apply()
        ctx.getSystemService(AlarmManager::class.java)?.cancel(yoklamaNiyeti(ctx))
        if (sunucuyaBildir && a != null) Thread { runCatching { istek(a.second.trimEnd('/') + "/cikis", a.first) } }.start()
    }

    private fun yoklamaNiyeti(ctx: Context) = PendingIntent.getBroadcast(ctx, 7002,
        Intent(ctx, AvukatosAlici::class.java).setAction(YOKLA), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun yoklamaPlanla(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java)?.setInexactRepeating(AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + YOKLAMA_ARALIGI, YOKLAMA_ARALIGI, yoklamaNiyeti(ctx))
    }

    /** POST, anahtar başlıkta (sorgu dizgisinde değil: sunucu günlüklerine yazılmasın). */
    private fun istek(adres: String, anahtar: String): Pair<Int, String> {
        val c = URL(adres).openConnection() as HttpURLConnection
        return try {
            c.requestMethod = "POST"; c.connectTimeout = 15000; c.readTimeout = 20000; c.doOutput = true
            c.setRequestProperty("X-Gezer-Anahtar", anahtar)
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write("{}".toByteArray()) }
            val kod = c.responseCode
            kod to (if (kod in 200..299) c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) } else "")
        } finally { c.disconnect() }
    }

    /** Yeni bildirimleri al, görülmemişleri göster. İlk yoklamada eskiler sessizce "görüldü" sayılır. 401: abonelik biter. */
    fun yokla(ctx: Context) {
        val (a, uc) = anahtar(ctx) ?: return
        val (kod, govde) = istek(uc, a)
        if (kod == 401) { iptal(ctx, sunucuyaBildir = false); return }
        if (kod !in 200..299) return
        val d = runCatching { JSONArray(govde) }.getOrNull() ?: return
        val t = tercih(ctx)
        val ilk = t.getBoolean("ilkYoklama", false)
        val goruldu = LinkedHashSet((t.getString("goruldu", "") ?: "").split('\n').filter { it.isNotBlank() })
        for (i in 0 until d.length()) {
            val o = d.optJSONObject(i) ?: continue
            val id = o.optString("id").ifBlank { continue }
            if (!goruldu.add(id) || ilk) continue
            goster(ctx, KANAL_BILDIRIM, ("b$id").hashCode(), o.optString("baslik").ifBlank { "AvukatOS" },
                o.optString("ozet"), o.optString("adres").ifBlank { null })
        }
        t.edit().putBoolean("ilkYoklama", false).putString("goruldu", goruldu.toList().takeLast(400).joinToString("\n")).apply()
    }

    // ── MOBİL İMZA KODU ──────────────────────────────────────────────────────

    fun imzaKodu(ctx: Context, kod: String, belge: String) =
        goster(ctx, KANAL_IMZA, IMZA_BILDIRIM_NO, "Mobil imza kodu: $kod",
            "Operatörün onay ekranında bu kodu doğrula." + if (belge.isNotBlank()) "\n$belge" else "", null, kalici = true)

    fun imzaBitti(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(IMZA_BILDIRIM_NO)

    internal fun alarmGeldi(ctx: Context, i: Intent) {
        when (i.action) {
            HATIRLAT -> i.getStringExtra("id")?.let { hatirlatmaCal(ctx, it) }
            YOKLA -> yokla(ctx)
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> yenidenKur(ctx)
        }
    }
}

/** Hatırlatma alarmı, bildirim yoklaması ve açılışta yeniden kurma. */
class AvukatosAlici : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val bitir = goAsync()
        Thread {
            try { runCatching { AvukatosTelefon.alarmGeldi(ctx.applicationContext, i) } } finally { bitir.finish() }
        }.start()
    }
}
