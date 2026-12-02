package com.erkanoz.gezer.uyap

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * AvukatOS UYAP eklentisinin `protocol.mjs` dosyasının Kotlin karşılığı.
 * Kaynak: avukatos/banaozel/extensions/uyap/protocol.mjs (0.3.0).
 *
 * KURALLAR BİREBİR AYNI TUTULUR: uygulama (AvukatOS web) Gezer'i kurulu
 * eklenti sanır ve aynı akış nesnesini gönderir. Burada gevşeyen bir kontrol,
 * eklentide bilinçli olarak kapatılmış bir yolu açar. Bu dosya saf Kotlin'dir
 * (Android sınıfı yok) ki JVM testleriyle eklentinin testleri karşılaştırılabilsin.
 */
object UyapProtokol {
    const val KANAL = "avukatos-uyap-v1"
    /** Eklenti sürümü: uygulama ekranda gösteriyor, karar vermek için değil. */
    const val SURUM = "0.3.0"

    private const val AUTH = "https://giris.turkiye.gov.tr/OAuth2AuthorizationServer/AuthorizationController"
    private const val CLIENT = "27e1dfc0-8536-11e4-b4a9-0800200c9a66"
    private const val UETS_CLIENT = "3eb20db1-e7a9-441e-9535-9a4f6d0da604"
    const val UETS_PORTAL = "https://ptt.etebligat.gov.tr"

    data class Profil(
        val ad: String,
        val callback: String,
        val client: String,
        val scope: String,
        val loginTypeIndex: List<String>?,
        val state: Regex,
        val parametreSayisi: Int,
        val portal: String? = null,
    )

    val PROFILLER = listOf(
        Profil("mobil", "https://mobilws.uyap.gov.tr/portaldmz/avukat.html", CLIENT,
            "Kimlik-Dogrula;Ad-Soyad", listOf("1"), Regex("^[\\w-]{32,256}$"), 6),
        Profil("web", "https://avukat.uyap.gov.tr/login.uyap", CLIENT,
            "Kimlik-Dogrula", listOf("2", "3"), Regex("^[\\w-]{1,256}$"), 6),
        Profil("uets", "https://api.etebligat.gov.tr/v1/auth/_edevlet", UETS_CLIENT,
            "Kimlik-Dogrula", null, Regex("^[\\w-]{16,256}$"), 5, portal = UETS_PORTAL),
    )

    val PROFIL_ADLARI = PROFILLER.map { it.ad }
    /** Gezer adres değişikliklerini yüklemeden ÖNCE gördüğü için `yakalama` her zaman tam. */
    val YETENEKLER = listOf("odak", "yakalama", "hata-kodu", "uets")

    fun profilBul(callback: String?): Profil? = PROFILLER.firstOrNull { it.callback == callback }

    class Gecersiz(mesaj: String) : Exception(mesaj)

    data class Akis(
        val flowId: String,
        val state: String,
        val bitis: Long,
        val girisAdresi: String,
        val donusAdresi: String,
        val profil: String,
    )

    /** Adresin parçaları — JS `URL` nesnesinin burada gereken kadarı. */
    class Adres(val koken: String, val yol: String, val kullaniciVar: Boolean, val parcaVar: Boolean,
                val parametreler: List<Pair<String, String>>) {
        val kokenYol get() = koken + yol
        fun hepsi(ad: String) = parametreler.filter { it.first == ad }.map { it.second }
        fun tek(ad: String) = hepsi(ad).firstOrNull()
    }

    fun adresCoz(ham: String): Adres? = runCatching {
        val u = URI(ham)
        val sema = u.scheme?.lowercase() ?: return null
        val host = u.host?.lowercase() ?: return null
        val varsayilan = u.port == -1 || (sema == "https" && u.port == 443) || (sema == "http" && u.port == 80)
        val koken = if (varsayilan) "$sema://$host" else "$sema://$host:${u.port}"
        val yol = u.rawPath.let { if (it.isNullOrEmpty()) "/" else it }
        val params = u.rawQuery.orEmpty().split('&').filter { it.isNotEmpty() }.map { p ->
            val i = p.indexOf('=')
            if (i < 0) cozumle(p) to "" else cozumle(p.substring(0, i)) to cozumle(p.substring(i + 1))
        }
        Adres(koken, yol, u.rawUserInfo != null, u.rawFragment != null, params)
    }.getOrNull()

    private fun cozumle(s: String) = URLDecoder.decode(s, Charsets.UTF_8)
    private fun kodla(s: String) = URLEncoder.encode(s, Charsets.UTF_8)

    /** `validateFlow` — uygulamanın gönderdiği giriş akışı. */
    fun akisDogrula(flowId: Any?, state: Any?, bitis: Any?, girisUrl: Any?, simdi: Long): Akis {
        if (flowId !is String || !Regex("^[\\w-]{16,128}$").matches(flowId) || state !is String)
            throw Gecersiz("Geçersiz akış.")
        val son = (bitis as? String)?.let { tarihCoz(it) }
        if (son == null || son <= simdi || son > simdi + 11 * 60_000) throw Gecersiz("Girişin süresi dolmuş.")
        val url = (girisUrl as? String)?.let { adresCoz(it) } ?: throw Gecersiz("Geçersiz giriş adresi.")
        if (url.kokenYol != AUTH || url.kullaniciVar || url.parcaVar) throw Gecersiz("Geçersiz giriş adresi.")
        val profil = profilBul(url.tek("redirect_uri")) ?: throw Gecersiz("Tanınmayan dönüş adresi.")
        if (!profil.state.matches(state)) throw Gecersiz("Geçersiz akış.")
        val beklenen = mapOf(
            "client_id" to profil.client, "redirect_uri" to profil.callback, "response_type" to "code",
            "state" to state, "scope" to profil.scope,
        )
        for ((k, v) in beklenen) {
            val hepsi = url.hepsi(k)
            if (hepsi.size != 1 || hepsi[0] != v) throw Gecersiz("Giriş bilgileri uyuşmuyor.")
        }
        val lti = url.hepsi("loginTypeIndex")
        val ltiBozuk = if (profil.loginTypeIndex != null)
            lti.size != 1 || lti[0] !in profil.loginTypeIndex else lti.isNotEmpty()
        if (ltiBozuk) throw Gecersiz("Giriş bilgileri uyuşmuyor.")
        if (url.parametreler.size != profil.parametreSayisi) throw Gecersiz("Beklenmeyen giriş parametresi.")
        return Akis(flowId, state, son, girisUrl as String, profil.callback, profil.ad)
    }

    /** `callbackUrl` — yalnız kod ve state taşıyan, temizlenmiş dönüş adresi. */
    fun donusAdresi(ham: String, state: String, callback: String): String? {
        val u = adresCoz(ham) ?: return null
        if (u.kokenYol != callback || u.kullaniciVar || u.parcaVar) return null
        val st = u.hepsi("state")
        if (st.size != 1 || st[0] != state) return null
        val kodlar = u.hepsi("code")
        if (kodlar.size != 1 || kodlar[0].length < 8 || kodlar[0].length > 4096) return null
        return "$callback?code=${kodla(kodlar[0])}&state=${kodla(state)}"
    }

    /** `uetsDonusu` — PTT portalına bu akışın state'iyle dönüş. */
    fun uetsDonusu(ham: String, state: String): String? {
        val u = adresCoz(ham) ?: return null
        if (u.koken != UETS_PORTAL || u.kullaniciVar) return null
        val st = u.hepsi("state")
        if (st.size != 1 || st[0] != state) return null
        return "uets:$state"
    }

    /** Dönüş adresi (sorgu dahil) bu profilin geri çağrısına mı gidiyor? */
    fun geriCagriyaGidiyor(ham: String, callback: String): Boolean =
        adresCoz(ham)?.let { it.kokenYol == callback } == true

    /** JS `Date.parse` ISO-8601 biçimleri: 2026-12-02T12:00:00Z, +03:00, milisaniyeli. */
    fun tarihCoz(s: String): Long? = runCatching { java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli() }
        .recoverCatching { java.time.Instant.parse(s).toEpochMilli() }
        .getOrNull()
}
