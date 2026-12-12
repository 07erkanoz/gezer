package com.erkanoz.gezer.guncelleme

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.erkanoz.gezer.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** GitHub'daki bir sürüm. */
data class Surum(val surum: String, val notlar: String, val apk: String, val sha256: String, val sayfa: String)

/**
 * Güncelleme: GitHub sürümlerine (ön sürümler dahil) bakar, bu sürümden yeniyse
 * APK'yı indirir, SHA-256'sını sürümdeki .sha256 dosyasıyla karşılaştırır ve
 * Android'in paket yükleyicisine verir. Android ayrıca imzanın aynı olduğunu
 * denetler: başka anahtarla imzalanmış bir APK bu sürümün üstüne kurulamaz.
 */
class Guncelleyici(private val ctx: Context) {
    companion object {
        const val DEPO = "07erkanoz/gezer"
        const val SONUC = "com.erkanoz.gezer.GUNCELLEME_SONUCU"
        private const val GUN = 24 * 3600_000L
        private val SHA256 = Regex("^[0-9a-fA-F]{64}$")

        internal fun saglamaDegeri(metin: String): String {
            val deger = metin.trim().substringBefore(' ').substringBefore('\t')
            require(SHA256.matches(deger)) { "Geçersiz SHA-256 dosyası." }
            return deger.lowercase()
        }

        internal fun dogrulanabilirApk(dosyalar: Map<String, String>): Pair<String, String>? {
            val ad = dosyalar.keys.firstOrNull { it.endsWith(".apk") && "$it.sha256" in dosyalar } ?: return null
            return dosyalar.getValue(ad) to dosyalar.getValue("$ad.sha256")
        }

        /** "v0.1.10" > "0.1.9". Sayı olmayan kısımlar yok sayılır. */
        fun yeniMi(aday: String, simdiki: String): Boolean {
            fun parca(s: String) = s.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
            val a = parca(aday); val b = parca(simdiki)
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }
    }

    private val tercih = ctx.getSharedPreferences("gezer", Context.MODE_PRIVATE)
    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var yeni by mutableStateOf<Surum?>(null)
        private set
    /** Kullanıcıya gösterilecek kısa durum (indiriliyor %40, doğrulanıyor...). */
    var durum by mutableStateOf<String?>(null)
        private set
    var calisiyor by mutableStateOf(false)
        private set

    /** Açılışta: ayar açıksa ve son denetimden 1 gün geçtiyse. */
    fun gerekirseDenetle(otomatik: Boolean) {
        if (!otomatik || BuildConfig.DEBUG) return
        if (System.currentTimeMillis() - tercih.getLong("guncellemeSon", 0) < GUN) {
            // Daha önce bulunan sürüm hâlâ kurulmadıysa hatırla.
            tercih.getString("guncellemeBulunan", null)?.let { j -> runCatching { coz(JSONArray(j)) }.getOrNull()?.let { yeni = it } }
            return
        }
        denetle(elle = false)
    }

    fun denetle(elle: Boolean, bitti: ((String) -> Unit)? = null) {
        if (calisiyor) return
        calisiyor = true
        if (elle) durum = "Denetleniyor…"
        kapsam.launch {
            val sonuc = withContext(Dispatchers.IO) {
                runCatching { getir("https://api.github.com/repos/$DEPO/releases?per_page=15").toString(Charsets.UTF_8) }
            }
            calisiyor = false
            sonuc.onSuccess { metin ->
                tercih.edit().putLong("guncellemeSon", System.currentTimeMillis()).apply()
                val s = runCatching { coz(JSONArray(metin)) }.getOrNull()
                yeni = s
                tercih.edit().apply { if (s != null) putString("guncellemeBulunan", metin) else remove("guncellemeBulunan") }.apply()
                durum = null
                bitti?.invoke(if (s != null) "Gezer ${s.surum} hazır." else "Gezer güncel (${BuildConfig.VERSION_NAME}).")
            }.onFailure {
                durum = null
                bitti?.invoke("GitHub'a ulaşılamadı.")
            }
        }
    }

    /** Sürüm listesinden bu sürümden yeni, APK'sı olan en büyük sürüm. */
    private fun coz(d: JSONArray): Surum? {
        var en: Surum? = null
        for (i in 0 until d.length()) {
            val r = d.getJSONObject(i)
            if (r.optBoolean("draft")) continue
            val tag = r.optString("tag_name")
            if (!yeniMi(tag, BuildConfig.VERSION_NAME)) continue
            if (en != null && !yeniMi(tag, en.surum)) continue
            val varliklar = r.optJSONArray("assets") ?: continue
            val dosyalar = linkedMapOf<String, String>()
            for (j in 0 until varliklar.length()) {
                val v = varliklar.getJSONObject(j)
                val ad = v.optString("name"); val url = v.optString("browser_download_url")
                if (url.isNotBlank()) dosyalar[ad] = url
            }
            val (apk, sha256) = dogrulanabilirApk(dosyalar) ?: continue
            en = Surum(tag.removePrefix("v"), r.optString("body"), apk, sha256, r.optString("html_url"))
        }
        return en
    }

    /** İndir, doğrula, kur. Bilinmeyen kaynak izni yoksa önce o ayarı açar. */
    fun kur(etkinlik: android.app.Activity) {
        val s = yeni ?: return
        if (calisiyor) return
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(ctx, "Gezer'e uygulama yükleme izni ver, sonra yeniden \"Güncelle\"ye bas.", Toast.LENGTH_LONG).show()
            etkinlik.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
            return
        }
        calisiyor = true
        kapsam.launch {
            val hata = withContext(Dispatchers.IO) {
                runCatching {
                    val apk = File(ctx.cacheDir, "guncelleme/gezer-${s.surum}.apk").apply { parentFile?.mkdirs() }
                    try {
                        val beklenen = saglamaDegeri(getir(s.sha256).toString(Charsets.UTF_8))
                        indir(s.apk, apk) { yuzde -> kapsam.launch { durum = "İndiriliyor %$yuzde" } }
                        withContext(Dispatchers.Main) { durum = "Doğrulanıyor…" }
                        val gercek = MessageDigest.getInstance("SHA-256").let { md ->
                            apk.inputStream().use { g -> val t = ByteArray(64 * 1024); while (true) { val n = g.read(t); if (n < 0) break; md.update(t, 0, n) } }
                            md.digest().joinToString("") { "%02x".format(it) }
                        }
                        check(beklenen == gercek) { "İndirilen dosya bozuk (SHA-256 tutmuyor)." }
                        withContext(Dispatchers.Main) { durum = "Kuruluyor…" }
                        yukle(apk)
                    } finally {
                        apk.delete()
                    }
                }.exceptionOrNull()
            }
            calisiyor = false
            if (hata != null) {
                durum = null
                Toast.makeText(ctx, hata.message ?: "Güncelleme indirilemedi.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun yukle(apk: File) {
        val pi = ctx.packageManager.packageInstaller
        val p = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = pi.createSession(p)
        pi.openSession(id).use { o ->
            o.openWrite("gezer.apk", 0, apk.length()).use { yaz -> apk.inputStream().use { it.copyTo(yaz) }; o.fsync(yaz) }
            // Açık (explicit) niyet: alıcının intent-filter'ı yok; eylem adıyla gönderilen yayın ona ulaşmaz
            // ve Android'in "Güncelle" onay ekranı hiç açılmazdı.
            val niyet = Intent(ctx, GuncellemeAlici::class.java).setAction(SONUC)
            val bekleyen = PendingIntent.getBroadcast(ctx, id, niyet, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            o.commit(bekleyen.intentSender)
        }
    }

    private fun indir(adres: String, hedef: File, ilerleme: (Int) -> Unit) {
        val c = baglan(adres)
        try {
            check(c.responseCode in 200..299) { "İndirme başarısız (${c.responseCode})." }
            val toplam = c.contentLengthLong
            var alinan = 0L; var son = -1
            c.inputStream.use { g -> hedef.outputStream().use { y ->
                val t = ByteArray(64 * 1024)
                while (true) {
                    val n = g.read(t); if (n < 0) break
                    y.write(t, 0, n); alinan += n
                    if (toplam > 0) { val yz = (alinan * 100 / toplam).toInt(); if (yz != son) { son = yz; ilerleme(yz) } }
                }
            } }
        } finally { c.disconnect() }
    }

    private fun getir(adres: String): ByteArray {
        val c = baglan(adres)
        try {
            check(c.responseCode in 200..299) { "GitHub yanıtı: ${c.responseCode}" }
            return c.inputStream.use { it.readBytes() }
        } finally { c.disconnect() }
    }

    private fun baglan(adres: String) = (URL(adres).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000; readTimeout = 30000; instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Gezer/${BuildConfig.VERSION_NAME}")
        setRequestProperty("Accept", "application/vnd.github+json")
    }
}

/** Paket yükleyicinin sonucu: kullanıcı onayı gerekiyorsa onay ekranını açar. */
class GuncellemeAlici : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val onay = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                runCatching { ctx.startActivity(onay.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
                    Toast.makeText(ctx, "Kurulum onayı açılamadı: Gezer'i açıkken yeniden \"Güncelle\"ye bas.", Toast.LENGTH_LONG).show()
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> Toast.makeText(ctx, "Güncelleme kurulamadı: " +
                (i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "bilinmeyen hata"), Toast.LENGTH_LONG).show()
        }
    }
}
