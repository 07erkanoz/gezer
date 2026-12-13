package com.erkanoz.gezer.esitleme

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

data class Cihaz(val id: String, val ad: String, val platform: String, val sonGorulme: Long)

/** Akış paylaşımı (`item`). `gonderen` boşsa bu cihazdan gönderildi. Zaman milisaniye. */
data class Paylasim(
    val id: String, val tur: String, val baslik: String, val adres: String, val metin: String,
    val gonderen: String = "", val gonderenId: String = "", val hedef: String = "",
    val alicilar: List<String> = emptyList(), val zaman: Long,
) {
    fun json(): JSONObject = JSONObject().put("id", id).put("kind", tur).put("title", baslik).put("url", adres).put("text", metin)
        .put("from", gonderen).put("fromId", gonderenId).put("target", hedef).put("to", JSONArray(alicilar)).put("at", zaman)

    companion object {
        val TURLER = setOf("link", "text", "note", "quote", "tab")

        fun coz(o: JSONObject) = Paylasim(
            o.optString("id"), o.optString("kind"), o.optString("title"), o.optString("url"), o.optString("text"),
            o.optString("from"), o.optString("fromId"), o.optString("target"),
            o.optJSONArray("to")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(), o.optLong("at"),
        )

        /** Gelen öğeyi temizle: tür beyaz listede, adres yalnız http(s), başlık 300, metin 20 000 karakter. */
        fun temizle(p: Paylasim, kimden: Cihaz, simdi: Long): Paylasim? {
            if (p.tur !in TURLER) return null
            val adres = if (Sifre.webAdresi(p.adres)) p.adres.take(4000) else ""
            val metin = p.metin.take(20_000)
            if (adres.isEmpty() && metin.isBlank()) return null
            return Paylasim(
                id = p.id.takeIf { it.isNotEmpty() && it.length <= 40 } ?: Sifre.rastgeleKimlik(),
                tur = p.tur, baslik = p.baslik.take(300), adres = adres, metin = metin,
                gonderen = kimden.ad, gonderenId = kimden.id, zaman = if (p.zaman > 0) minOf(p.zaman, simdi) else simdi,
            )
        }
    }
}

data class SekmeRef(val adres: String, val baslik: String)

data class UzakSekmeler(val cihazId: String, val ad: String, val platform: String, val zaman: Long, val sekmeler: List<SekmeRef>)

/** Bu cihazın halka üyeliği. `anahtar` base64url. */
data class Baglanti(val sunucu: String, val halka: String, val anahtar: String, val cihaz: String, val belirtec: String) {
    val anahtarBayt: ByteArray? get() = Sifre.anahtarCoz(anahtar)
}

/** Eşleştirme QR'ı (bu cihaz halka kurup davet açınca). */
data class Davet(val kod: String, val bitis: Long)

class EsitlemeHatasi(mesaj: String) : Exception(mesaj)

/**
 * Gezer eşitleme istemcisi (Linux `src/flow.rs` ile aynı protokol). Durum `dosya`da (JSON, anahtar dahil:
 * uygulamanın özel klasöründe, yedeğe girmez). Saf JVM: Android'e bağımlı değil, sunucuyla uçtan uca
 * birim testi var. Ağ işlemleri çağıran iş parçacığında çalışır; ana iş parçacığından çağırma.
 */
class EsitlemeMotoru(
    private val dosya: File,
    private val kutuphane: KutuphaneKaynagi,
    varsayilanAd: String,
    private val platform: String = "android",
    /** Durum (cihazlar, paylaşımlar, hata…) değişince; herhangi bir iş parçacığından çağrılır. */
    var degisti: () -> Unit = {},
) {
    companion object {
        const val VARSAYILAN_SUNUCU = "https://avukathesap.com"
        private const val API = "/api/gezer/v1"
        private const val LIB = "lib"
        private const val KASA = "vault"
        private const val DESTEKSIZ = "Sunucu şifre eşitlemesini henüz desteklemiyor."
        private const val EN_COK_PAYLASIM = 500
    }

    private val kilit = Any()
    private val turKilidi = Any()
    private val mesgul = AtomicBoolean(false)

    // ── Kalıcı durum (hepsi `kilit` altında) ──
    var cihazAdi: String = varsayilanAd; private set
    var etkin: Boolean = true; private set
    var sunucu: String = VARSAYILAN_SUNUCU; private set
    var baglanti: Baglanti? = null; private set
    var cihazlar: List<Cihaz> = emptyList(); private set
    var paylasimlar: List<Paylasim> = emptyList(); private set
    private var gidenKutusu: List<Paylasim> = emptyList()
    var uzakSekmeler: List<UzakSekmeler> = emptyList(); private set
    private var yerelSekmeler: List<SekmeRef> = emptyList()
    private var libSurum = 0L
    private var libOzet = ""
    private var kasaSurum = 0L
    private var kasaOzet = ""
    private var sekmeOzet = ""
    private var paylasimSira = 0L
    private val blokSurumleri = HashMap<String, Long>()
    var sonEsitleme = 0L; private set
    var okunmamis = 0; private set

    // ── Geçici durum ──
    @Volatile var hata: String = ""; private set
    @Volatile var davet: Davet? = null; private set
    val calisiyor: Boolean get() = mesgul.get()
    val bagli: Boolean get() = synchronized(kilit) { baglanti != null }
    val bekleyen: Int get() = synchronized(kilit) { gidenKutusu.size }

    /** Şifre kasası (`vault` bloğu); null ya da `disaAktar()` null ise şifreler eşitlenmez. */
    @Volatile var kasa: KasaKaynagi? = null

    init { oku() }

    // ── Kalıcılık ──

    private fun oku() {
        val o = runCatching { JSONObject(dosya.readText()) }.getOrNull() ?: return
        synchronized(kilit) {
            o.optString("deviceName").takeIf { it.isNotBlank() }?.let { cihazAdi = it }
            etkin = o.optBoolean("enabled", true)
            sunucu = Sifre.sunucuTemizle(o.optString("server")) ?: VARSAYILAN_SUNUCU
            baglanti = o.optJSONObject("link")?.let {
                Baglanti(it.optString("server"), it.optString("group"), it.optString("key"), it.optString("device"), it.optString("token"))
            }?.takeIf { it.cihaz.isNotEmpty() && it.belirtec.isNotEmpty() && it.anahtarBayt != null }
            cihazlar = o.optJSONArray("devices").nesneler().map { Cihaz(it.optString("id"), it.optString("name"), it.optString("platform"), it.optLong("lastSeen")) }
            paylasimlar = o.optJSONArray("items").nesneler().map(Paylasim::coz)
            gidenKutusu = o.optJSONArray("outbox").nesneler().map(Paylasim::coz)
            uzakSekmeler = o.optJSONArray("remoteTabs").nesneler().map { r ->
                UzakSekmeler(r.optString("deviceId"), r.optString("name"), r.optString("platform"), r.optLong("at"),
                    r.optJSONArray("tabs").nesneler().map { SekmeRef(it.optString("url"), it.optString("title")) })
            }
            yerelSekmeler = o.optJSONArray("localTabs").nesneler().map { SekmeRef(it.optString("url"), it.optString("title")) }
            libSurum = o.optLong("libVer"); libOzet = o.optString("libHash"); sekmeOzet = o.optString("tabsHash")
            kasaSurum = o.optLong("vaultVer"); kasaOzet = o.optString("vaultHash")
            paylasimSira = o.optLong("itemSeq"); sonEsitleme = o.optLong("lastSync"); okunmamis = o.optInt("unread")
            o.optJSONObject("blobVers")?.let { b -> b.keys().forEach { blokSurumleri[it] = b.optLong(it) } }
        }
    }

    private fun yaz() {
        val metin = synchronized(kilit) {
            JSONObject()
                .put("deviceName", cihazAdi).put("enabled", etkin).put("server", sunucu)
                .put("link", baglanti?.let { JSONObject().put("server", it.sunucu).put("group", it.halka).put("key", it.anahtar).put("device", it.cihaz).put("token", it.belirtec) })
                .put("devices", JSONArray().apply { cihazlar.forEach { put(JSONObject().put("id", it.id).put("name", it.ad).put("platform", it.platform).put("lastSeen", it.sonGorulme)) } })
                .put("items", JSONArray().apply { paylasimlar.forEach { put(it.json()) } })
                .put("outbox", JSONArray().apply { gidenKutusu.forEach { put(it.json()) } })
                .put("remoteTabs", JSONArray().apply {
                    uzakSekmeler.forEach { r ->
                        put(JSONObject().put("deviceId", r.cihazId).put("name", r.ad).put("platform", r.platform).put("at", r.zaman)
                            .put("tabs", sekmeJson(r.sekmeler)))
                    }
                })
                .put("localTabs", sekmeJson(yerelSekmeler))
                .put("libVer", libSurum).put("libHash", libOzet).put("tabsHash", sekmeOzet).put("itemSeq", paylasimSira)
                .put("vaultVer", kasaSurum).put("vaultHash", kasaOzet)
                .put("blobVers", JSONObject(blokSurumleri as Map<*, *>)).put("lastSync", sonEsitleme).put("unread", okunmamis)
                .toString()
        }
        runCatching {
            dosya.parentFile?.mkdirs()
            val gecici = File(dosya.path + ".tmp")
            gecici.writeText(metin)
            if (!gecici.renameTo(dosya)) { dosya.writeText(metin); gecici.delete() }
        }
    }

    private fun haberVer() = runCatching { degisti() }

    private fun hataKoy(m: String) { hata = m; haberVer() }

    // ── Ayarlar ──

    fun etkinlestir(acik: Boolean) { synchronized(kilit) { etkin = acik }; yaz(); haberVer() }

    val aktif: Boolean get() = synchronized(kilit) { etkin && baglanti != null }

    fun adDegistir(ad: String) {
        val yeni = ad.trim().take(60).ifEmpty { return }
        synchronized(kilit) { cihazAdi = yeni }
        yaz(); haberVer()
        val b = baglanti ?: return
        val anahtar = b.anahtarBayt ?: return
        runCatching { istek("POST", b.sunucu, "/device", b.belirtec, JSONObject().put("name", Sifre.muhurle(anahtar, Sifre.aad(b.halka, "name"), yeni.toByteArray()))) }
    }

    /** Yalnız bir halkaya bağlı değilken. */
    fun sunucuDegistir(ham: String): Boolean {
        val s = Sifre.sunucuTemizle(ham.ifBlank { VARSAYILAN_SUNUCU }) ?: run { hataKoy("Sunucu adresi https:// ile başlamalı."); return false }
        synchronized(kilit) { if (baglanti != null) return false; sunucu = s }
        yaz(); hataKoy("")
        return true
    }

    /** Uygulamanın açık (gizli olmayan) sekmeleri; bir sonraki turda gerekirse yüklenir. */
    fun sekmeleriBildir(sekmeler: List<SekmeRef>): Boolean {
        val temiz = sekmeTemizle(sekmeler)
        val degisti = synchronized(kilit) { (temiz != yerelSekmeler).also { if (it) yerelSekmeler = temiz } }
        if (degisti) yaz()
        return degisti
    }

    fun okunduSay() { synchronized(kilit) { if (okunmamis == 0) return; okunmamis = 0 }; yaz(); haberVer() }

    fun paylasimSil(id: String) { synchronized(kilit) { paylasimlar = paylasimlar.filter { it.id != id } }; yaz(); haberVer() }

    fun paylasimlariTemizle() { synchronized(kilit) { paylasimlar = emptyList() }; yaz(); haberVer() }

    /** Öğeyi kaydeder ve halkaya gönderilmek üzere kuyruğa koyar (çevrimdışıyken de). `hedef` boşsa herkese. */
    fun gonder(hedef: String, tur: String, baslik: String, adres: String, metin: String): Boolean {
        if (tur !in Paylasim.TURLER) return false
        val p = synchronized(kilit) {
            val ben = baglanti?.cihaz
            val h = if (hedef == "*") "" else hedef
            val alicilar = cihazlar.filter { it.id != ben && (h.isEmpty() || it.id == h) }.map { it.ad }
            Paylasim(Sifre.rastgeleKimlik(), tur, baslik.take(300), if (Sifre.webAdresi(adres)) adres else "", metin.take(20_000),
                hedef = h, alicilar = alicilar, zaman = System.currentTimeMillis())
        }
        if (p.adres.isEmpty() && p.metin.isBlank()) return false
        synchronized(kilit) {
            paylasimlar = (listOf(p) + paylasimlar).take(EN_COK_PAYLASIM)
            if (baglanti != null) gidenKutusu = (gidenKutusu + p).take(200)
        }
        yaz(); haberVer()
        return true
    }

    // ── Eşleştirme ──

    /** Başka cihazın kodu ile halkaya katılır (çağıran iş parçacığında, ağ kullanır). */
    fun katil(kod: EslesmeKodu): Result<Unit> = tekIs {
        val ad = synchronized(kilit) { cihazAdi }
        val govde = JSONObject().put("group", kod.halka).put("secret", kod.giris)
            .put("name", Sifre.muhurle(kod.anahtar, Sifre.aad(kod.halka, "name"), ad.toByteArray())).put("platform", platform)
        val y = istek("POST", kod.sunucu, "/join", "", govde)
        if (y.kod != 200) throw EsitlemeHatasi(sunucuHatasi(y))
        val yeni = Baglanti(kod.sunucu, kod.halka, Sifre.b64url(kod.anahtar), y.govde.optString("device"), y.govde.optString("token"))
        if (yeni.cihaz.isEmpty() || yeni.belirtec.isEmpty()) throw EsitlemeHatasi("Sunucu yanıtı eksik.")
        baglanti?.let { eski -> runCatching { istek("DELETE", eski.sunucu, "/device?id=${eski.cihaz}", eski.belirtec, null, 10) } }
        baglan(yeni)
    }

    /** Halka yoksa kurar, 10 dakikalık davet açar; QR kodu `davet`e gelir. */
    fun davetOlustur(): Result<Davet> = tekIs {
        val b = baglanti ?: halkaKur()
        val anahtar = b.anahtarBayt ?: throw EsitlemeHatasi("Eşitleme anahtarı bozuk.")
        val giris = Sifre.b64url(Sifre.rastgeleBayt(18))
        val y = istek("POST", b.sunucu, "/invite", b.belirtec, JSONObject().put("secret", giris))
        if (y.kod == 401) { unut("Bu cihaz eşitlemeden çıkarılmış. Yeniden eşleştir."); throw EsitlemeHatasi("Bu cihaz eşitlemeden çıkarılmış.") }
        if (y.kod != 200) throw EsitlemeHatasi(sunucuHatasi(y))
        Davet(Sifre.kodOlustur(b.sunucu, b.halka, anahtar, giris), System.currentTimeMillis() + 10 * 60_000L).also { davet = it; haberVer() }
    }

    private fun halkaKur(): Baglanti {
        val (s, ad) = synchronized(kilit) { sunucu to cihazAdi }
        val anahtar = Sifre.rastgeleBayt(32)
        val halka = Sifre.onaltilik(Sifre.rastgeleBayt(16))
        val govde = JSONObject().put("group", halka).put("name", Sifre.muhurle(anahtar, Sifre.aad(halka, "name"), ad.toByteArray())).put("platform", platform)
        val y = istek("POST", s, "/group", "", govde)
        if (y.kod != 200) throw EsitlemeHatasi(sunucuHatasi(y))
        val b = Baglanti(s, halka, Sifre.b64url(anahtar), y.govde.optString("device"), y.govde.optString("token"))
        if (b.cihaz.isEmpty() || b.belirtec.isEmpty()) throw EsitlemeHatasi("Sunucu yanıtı eksik.")
        baglan(b)
        return b
    }

    private fun baglan(b: Baglanti) {
        synchronized(kilit) {
            baglanti = b; etkin = true; sunucu = b.sunucu
            libSurum = 0; libOzet = ""; sekmeOzet = ""; paylasimSira = 0; kasaSurum = 0; kasaOzet = ""
            blokSurumleri.clear(); uzakSekmeler = emptyList(); cihazlar = emptyList()
        }
        yaz(); hataKoy("")
    }

    /** Şifre eşitlemesi yeniden açılınca uzaktaki kasa baştan okunsun. */
    fun kasaSifirla() { synchronized(kilit) { kasaSurum = 0; kasaOzet = "" }; yaz() }

    /** Bağlantıyı unutur; yer imleri ve notlara dokunmaz. */
    private fun unut(mesaj: String) {
        synchronized(kilit) {
            baglanti = null; cihazlar = emptyList(); uzakSekmeler = emptyList(); blokSurumleri.clear(); gidenKutusu = emptyList()
        }
        davet = null
        yaz(); hataKoy(mesaj)
    }

    /** Bir cihazı halkadan çıkarır; boş ya da kendi kimliğiyse bu cihaz ayrılır. */
    fun cihazCikar(id: String) {
        val b = baglanti ?: return
        if (id.isEmpty() || id == b.cihaz) {
            unut("")
            runCatching { istek("DELETE", b.sunucu, "/device?id=${b.cihaz}", b.belirtec, null, 10) }
            return
        }
        if (!id.all { it.isLetterOrDigit() }) return
        synchronized(kilit) { cihazlar = cihazlar.filter { it.id != id }; uzakSekmeler = uzakSekmeler.filter { it.cihazId != id } }
        yaz(); haberVer()
        runCatching {
            val y = istek("DELETE", b.sunucu, "/device?id=$id", b.belirtec, null, 10)
            if (y.kod != 200) hataKoy(sunucuHatasi(y))
        }.onFailure { hataKoy(it.message ?: "Eşitleme sunucusuna ulaşılamadı.") }
    }

    private fun <T> tekIs(blok: () -> T): Result<T> {
        if (!mesgul.compareAndSet(false, true)) return Result.failure(EsitlemeHatasi("Başka bir eşitleme işlemi sürüyor."))
        haberVer()
        return try {
            hata = ""
            Result.success(blok())
        } catch (e: Exception) {
            val m = if (e is EsitlemeHatasi) e.message.orEmpty() else "Eşitleme sunucusuna ulaşılamadı."
            hata = m
            Result.failure(EsitlemeHatasi(m))
        } finally {
            mesgul.set(false); haberVer()
        }
    }

    // ── Eşitleme turu ──

    /** Tek tur: cihazlar, giden kutusu, yer imleri / notlar, sekmeler, gelenler. Başarılıysa true. */
    fun esitle(): Boolean = synchronized(turKilidi) { esitleKilitli() }

    private fun esitleKilitli(): Boolean {
        val b = synchronized(kilit) { baglanti?.takeIf { etkin } } ?: return false
        val anahtar = b.anahtarBayt ?: return false
        return try {
            tur(b, anahtar)
            synchronized(kilit) { sonEsitleme = System.currentTimeMillis() }
            yaz(); hataKoy("")
            true
        } catch (e: EsitlemeHatasi) {
            yaz(); hataKoy(e.message.orEmpty()); false
        } catch (e: IOException) {
            yaz(); hataKoy("Eşitleme sunucusuna ulaşılamadı."); false
        } catch (e: Exception) {
            yaz(); hataKoy("Eşitleme başarısız: ${e.javaClass.simpleName}"); false
        }
    }

    private fun tur(b: Baglanti, anahtar: ByteArray) {
        fun cagir(yontem: String, yol: String, govde: JSONObject? = null): Yanit {
            val y = istek(yontem, b.sunucu, yol, b.belirtec, govde, 30)
            if (y.kod == 401) {
                unut("Bu cihaz eşitlemeden çıkarıldı. Yeniden eşleştirebilirsin.")
                throw EsitlemeHatasi("Bu cihaz eşitlemeden çıkarıldı. Yeniden eşleştirebilirsin.")
            }
            return y
        }
        fun bekle(y: Yanit): JSONObject = if (y.kod == 200) y.govde else throw EsitlemeHatasi(sunucuHatasi(y))
        val aad = { kapsam: String -> Sifre.aad(b.halka, kapsam) }

        // 1) Halkanın durumu
        val durum = bekle(cagir("GET", "/state"))
        val yeniCihazlar = durum.optJSONArray("devices").nesneler().mapNotNull { d ->
            val id = d.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val ad = d.optString("name").takeIf { it.isNotEmpty() }?.let { Sifre.ac(anahtar, aad("name"), it) }
                ?.toString(Charsets.UTF_8)?.take(60) ?: "Cihaz"
            Cihaz(id, ad, d.optString("platform").take(20), d.optLong("lastSeen"))
        }
        val bloklar = HashMap<String, Long>()
        durum.optJSONObject("blobs")?.let { o -> o.keys().forEach { k -> bloklar[k] = o.optJSONObject(k)?.optLong("ver") ?: 0L } }
        synchronized(kilit) {
            cihazlar = yeniCihazlar
            val idler = yeniCihazlar.map { it.id }.toSet()
            uzakSekmeler = uzakSekmeler.filter { it.cihazId in idler }
        }
        haberVer()

        // 2) Giden paylaşımlar
        for (p in synchronized(kilit) { gidenKutusu }) {
            // Alıcı gönderenin adını kartta gösterir (Linux `from`/`fromId` okur); sunucu yine `by` ile doğrular.
            val tel = p.copy(gonderen = synchronized(kilit) { cihazAdi }, gonderenId = b.cihaz).json()
            val govde = JSONObject().put("data", Sifre.muhurle(anahtar, aad("item"), tel.toString().toByteArray())).put("target", p.hedef)
            val y = cagir("POST", "/items", govde)
            if (y.kod == 200 || y.kod == 400 || y.kod == 413) synchronized(kilit) { gidenKutusu = gidenKutusu.filter { it.id != p.id } }
            else throw EsitlemeHatasi(sunucuHatasi(y))
        }

        // 3) Yer imleri ve notlar: birleştir → gerekirse yükle; çakışmada yeniden dene (en çok 3 kez)
        var uzakSurum = bloklar[LIB] ?: 0L
        for (deneme in 0 until 3) {
            val bilinen = synchronized(kilit) { libSurum }
            if (uzakSurum != bilinen && uzakSurum > 0) {
                val blok = bekle(cagir("GET", "/blob?key=$LIB"))
                val surum = blok.optLong("ver", uzakSurum)
                val duz = blok.optString("data").takeIf { it.isNotEmpty() }?.let { Sifre.ac(anahtar, aad(LIB), it) }
                    ?: throw EsitlemeHatasi("Eşitlenen yer imleri çözülemedi (anahtar uyuşmuyor).")
                val uzak = runCatching { SyncBundle.coz(JSONObject(duz.toString(Charsets.UTF_8))) }.getOrNull()
                    ?: throw EsitlemeHatasi("Eşitlenen yer imleri okunamadı.")
                kutuphane.birlestir(uzak)
                synchronized(kilit) { libSurum = surum }
                uzakSurum = surum
            }
            val yerel = kutuphane.disaAktar()
            val ozet = yerel.ozet()
            val (taban, sonOzet) = synchronized(kilit) { libSurum to libOzet }
            if (ozet == sonOzet && taban == uzakSurum) break
            val govde = JSONObject().put("base", taban).put("data", Sifre.muhurle(anahtar, aad(LIB), yerel.json().toString().toByteArray()))
            val y = cagir("PUT", "/blob?key=$LIB", govde)
            when (y.kod) {
                200 -> { synchronized(kilit) { libSurum = y.govde.optLong("ver", taban + 1); libOzet = ozet }; break }
                409 -> uzakSurum = y.govde.optLong("ver", uzakSurum + 1)
                else -> throw EsitlemeHatasi(sunucuHatasi(y))
            }
        }

        // 3b) Şifre kasası: aynı yol, ayrı blok. Yerel boşsa ve uzakta blok yoksa yüklenmez.
        kasa?.let { k -> kasaTuru(k, anahtar, bloklar[KASA] ?: 0L, Sifre.aad(b.halka, KASA)) { y, yol, g -> cagir(y, yol, g) } }

        // 4) Sekmeler: bu cihazınkini yükle, diğerlerininkini indir
        val sekmeAnahtari = "tabs-${b.cihaz}"
        val benimkiler = synchronized(kilit) { yerelSekmeler }
        val sOzet = benimkiler.joinToString("\n") { "${it.adres}\t${it.baslik}" }.hashCode().toString() + ":" + benimkiler.size
        if (synchronized(kilit) { sekmeOzet } != sOzet) {
            val duz = JSONObject().put("at", System.currentTimeMillis()).put("tabs", sekmeJson(benimkiler)).toString()
            val y = cagir("PUT", "/blob?key=$sekmeAnahtari", JSONObject().put("base", -1).put("data", Sifre.muhurle(anahtar, aad(sekmeAnahtari), duz.toByteArray())))
            if (y.kod == 200) synchronized(kilit) { sekmeOzet = sOzet }
        }
        for ((anahtarAdi, surum) in bloklar) {
            val cihazId = anahtarAdi.removePrefix("tabs-").takeIf { anahtarAdi.startsWith("tabs-") } ?: continue
            if (cihazId == b.cihaz || synchronized(kilit) { blokSurumleri[anahtarAdi] } == surum) continue
            val cihaz = yeniCihazlar.firstOrNull { it.id == cihazId } ?: continue
            val blok = bekle(cagir("GET", "/blob?key=$anahtarAdi"))
            val deger = blok.optString("data").takeIf { it.isNotEmpty() }?.let { Sifre.ac(anahtar, aad(anahtarAdi), it) }
                ?.let { runCatching { JSONObject(it.toString(Charsets.UTF_8)) }.getOrNull() } ?: continue
            val sekmeler = sekmeTemizle(deger.optJSONArray("tabs").nesneler().map { SekmeRef(it.optString("url"), it.optString("title")) })
            synchronized(kilit) {
                uzakSekmeler = (uzakSekmeler.filter { it.cihazId != cihaz.id } +
                    UzakSekmeler(cihaz.id, cihaz.ad, cihaz.platform, minOf(deger.optLong("at"), System.currentTimeMillis()), sekmeler))
                    .sortedByDescending { it.zaman }
                blokSurumleri[anahtarAdi] = surum
            }
        }

        // 5) Gelen paylaşımlar
        val sonra = synchronized(kilit) { paylasimSira }
        val gelen = bekle(cagir("GET", "/items?after=$sonra"))
        var yeni = 0
        val simdi = System.currentTimeMillis()
        gelen.optJSONArray("items").nesneler().forEach { g ->
            val sira = g.optLong("seq")
            val kimden = g.optString("by")
            if (kimden != b.cihaz) {
                val p = g.optString("data").takeIf { it.isNotEmpty() }?.let { Sifre.ac(anahtar, aad("item"), it) }
                    ?.let { runCatching { Paylasim.coz(JSONObject(it.toString(Charsets.UTF_8))) }.getOrNull() }
                if (p != null && (p.hedef.isEmpty() || p.hedef == b.cihaz)) {
                    val cihaz = yeniCihazlar.firstOrNull { it.id == kimden } ?: Cihaz(kimden, "Cihaz", "", 0)
                    Paylasim.temizle(p, cihaz, simdi)?.let { t ->
                        synchronized(kilit) {
                            if (paylasimlar.none { it.id == t.id }) { paylasimlar = (listOf(t) + paylasimlar).take(EN_COK_PAYLASIM); yeni++ }
                        }
                    }
                }
            }
            synchronized(kilit) { paylasimSira = maxOf(paylasimSira, sira) }
        }
        if (yeni > 0) synchronized(kilit) { okunmamis += yeni }
    }

    private fun kasaTuru(k: KasaKaynagi, anahtar: ByteArray, ilkSurum: Long, kasaAad: String, cagir: (String, String, JSONObject?) -> Yanit) {
        fun bekle(y: Yanit): JSONObject = if (y.kod == 200) y.govde else throw EsitlemeHatasi(sunucuHatasi(y))
        if (k.disaAktar() == null) return
        var uzakSurum = ilkSurum
        for (deneme in 0 until 3) {
            if (uzakSurum != synchronized(kilit) { kasaSurum } && uzakSurum > 0) {
                val g = cagir("GET", "/blob?key=$KASA", null)
                if (g.kod == 400 || g.kod == 404) { kasaUyari = DESTEKSIZ; return }
                val blok = bekle(g)
                val surum = blok.optLong("ver", uzakSurum)
                val duz = blok.optString("data").takeIf { it.isNotEmpty() }?.let { Sifre.ac(anahtar, kasaAad, it) }
                    ?: throw EsitlemeHatasi("Eşitlenen şifreler çözülemedi (anahtar uyuşmuyor).")
                val uzak = runCatching { KasaBundle.coz(JSONObject(duz.toString(Charsets.UTF_8))) }.getOrNull()
                    ?: throw EsitlemeHatasi("Eşitlenen şifreler okunamadı.")
                duz.fill(0.toByte())
                k.birlestir(uzak)
                synchronized(kilit) { kasaSurum = surum }
                uzakSurum = surum
            }
            val yerel = k.disaAktar() ?: return
            val ozet = yerel.ozet()
            val (taban, sonOzet) = synchronized(kilit) { kasaSurum to kasaOzet }
            if (ozet == sonOzet && taban == uzakSurum) break
            if (yerel.bos() && uzakSurum == 0L) break
            val duz = yerel.json().toString().toByteArray()
            val govde = JSONObject().put("base", taban).put("data", Sifre.muhurle(anahtar, kasaAad, duz))
            duz.fill(0.toByte())
            val y = cagir("PUT", "/blob?key=$KASA", govde)
            when (y.kod) {
                200 -> { synchronized(kilit) { kasaSurum = y.govde.optLong("ver", taban + 1); kasaOzet = ozet }; kasaUyari = ""; break }
                409 -> uzakSurum = y.govde.optLong("ver", uzakSurum + 1)
                // Eski sunucu `vault` anahtarını tanımaz: yer imi ve sekme eşitlemesi bozulmasın, yalnız uyarılır.
                400, 404 -> { kasaUyari = DESTEKSIZ; return }
                else -> throw EsitlemeHatasi(sunucuHatasi(y))
            }
        }
    }

    /** Şifre eşitlemesine özgü, öteki eşitlemeyi durdurmayan uyarı (boşsa sorun yok). */
    @Volatile var kasaUyari: String = ""; private set

    // ── HTTP ──

    data class Yanit(val kod: Int, val govde: JSONObject)

    private fun istek(yontem: String, sunucu: String, yol: String, belirtec: String, govde: JSONObject?, zamanAsimi: Int = 15): Yanit {
        val c = URL("$sunucu$API$yol").openConnection() as HttpURLConnection
        try {
            c.requestMethod = yontem
            c.connectTimeout = zamanAsimi * 1000
            c.readTimeout = zamanAsimi * 1000
            c.instanceFollowRedirects = false
            c.useCaches = false
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("User-Agent", "Gezer-Android")
            if (belirtec.isNotEmpty()) c.setRequestProperty("Authorization", "Bearer $belirtec")
            if (govde != null) {
                val b = govde.toString().toByteArray()
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setFixedLengthStreamingMode(b.size)
                c.outputStream.use { it.write(b) }
            }
            val kod = c.responseCode
            val akis = if (kod >= 400) c.errorStream else c.inputStream
            val metin = akis?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            return Yanit(kod, runCatching { JSONObject(metin) }.getOrDefault(JSONObject()))
        } finally {
            c.disconnect()
        }
    }

    private fun sunucuHatasi(y: Yanit) = y.govde.optString("error").takeIf { it.isNotEmpty() }?.take(160) ?: "Sunucu isteği reddetti (${y.kod})."
}

private fun JSONArray?.nesneler(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun sekmeJson(l: List<SekmeRef>) = JSONArray().apply { l.forEach { put(JSONObject().put("url", it.adres).put("title", it.baslik)) } }

/** En çok 60 sekme, yalnız http(s). */
internal fun sekmeTemizle(l: List<SekmeRef>) = l.filter { Sifre.webAdresi(it.adres) }.take(60).map { SekmeRef(it.adres.take(2000), it.baslik.take(200)) }
