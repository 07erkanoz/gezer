package com.erkanoz.gezer.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Okuma modunda sesli okuma: telefonun kendi ses motoru (internet gerekmez,
 * Türkçe ses yüklüyse Türkçe okur). Paragraf paragraf okur; okunan paragraf
 * ekranda işaretlenir ve kaydırılarak görünür tutulur.
 */
object Seslendirici {
    private var tts: TextToSpeech? = null
    private var hazir = false
    private var bekleyen: (() -> Unit)? = null
    private val ana = Handler(Looper.getMainLooper())

    /** Okunan sekme (yoksa -1) ve okunan blok sırası. */
    var sekmeId by mutableLongStateOf(-1L)
        private set
    var sira by mutableIntStateOf(-1)
        private set
    var caliyor by mutableStateOf(false)
        private set
    var hiz by mutableStateOf(1.0f)

    private var bloklar: List<String> = emptyList()

    private fun kur(ctx: Context, sonra: () -> Unit) {
        if (tts != null) { if (hazir) sonra() else bekleyen = sonra; return }
        bekleyen = sonra
        tts = TextToSpeech(ctx.applicationContext) { durum ->
            hazir = durum == TextToSpeech.SUCCESS
            ana.post { if (hazir) bekleyen?.invoke(); bekleyen = null }
        }.apply {
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String) { ana.post { sira = id.substringBefore('.').toIntOrNull() ?: sira } }
                override fun onDone(id: String) {
                    if (id.startsWith("${bloklar.lastIndex}.") && id.endsWith("son")) ana.post { caliyor = false; sira = -1 }
                }
                @Deprecated("API") override fun onError(id: String) { ana.post { caliyor = false } }
            })
        }
    }

    /** Türkçeye özgü harfler azsa İngilizce kabul edilir (İngilizce sayfayı Türkçe sesle okumasın). */
    private fun dil(metin: String): Locale {
        val ornek = metin.take(4000)
        val tr = ornek.count { it in "çğıöşüÇĞİÖŞÜ" }
        return if (tr * 400 >= ornek.length) Locale.forLanguageTag("tr-TR") else Locale.US
    }

    fun baslat(ctx: Context, sekme: Long, metinler: List<String>, baslangic: Int = 0) {
        kur(ctx) {
            val t = tts ?: return@kur
            bloklar = metinler
            t.stop()
            val l = dil(metinler.joinToString(" "))
            if (t.isLanguageAvailable(l) >= TextToSpeech.LANG_AVAILABLE) t.language = l
            t.setSpeechRate(hiz)
            val sinir = (TextToSpeech.getMaxSpeechInputLength() - 100).coerceAtLeast(500)
            for (i in baslangic.coerceIn(0, metinler.size)..metinler.lastIndex) {
                val parcalar = metinler[i].chunked(sinir)
                parcalar.forEachIndexed { j, p ->
                    val id = if (j == parcalar.lastIndex) "$i.son" else "$i.$j"
                    t.speak(p, TextToSpeech.QUEUE_ADD, null, id)
                }
            }
            sekmeId = sekme
            sira = baslangic
            caliyor = true
        }
    }

    fun durdur() {
        tts?.stop()
        caliyor = false
        sira = -1
        sekmeId = -1L
    }
}
