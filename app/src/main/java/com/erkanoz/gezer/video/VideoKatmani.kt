package com.erkanoz.gezer.video

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.Window
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.abs

/**
 * Tam ekran videonun üstündeki hareket katmanı. Sitenin kendi oynatıcısı olduğu gibi kalır;
 * katman dokunuşları ona geçirir, yalnız şu hareketleri kendisi alır:
 *  - Sol / sağ üçte bire çift dokun: 10 sn geri / ileri (seri dokunuşlar katlanır).
 *  - Solda dikey kaydır: parlaklık; sağda dikey kaydır: ses.
 *  - Basılı tut: 2× hız (bırakınca normal).
 * Ekranın üst/alt kenarı (sistem hareketleri) katmana alınmaz.
 */
@SuppressLint("ViewConstructor")
class VideoKatmani(
    ctx: Context,
    private val icerik: View,
    private val pencere: Window,
    /** YouTube gibi kendi çift dokunma atlaması olan oynatıcılarda çift dokunma bizde değil. */
    private val ciftDokunmaKendinde: Boolean,
    private val komut: (String) -> Unit,
) : FrameLayout(ctx) {

    private val yog = resources.displayMetrics.density
    private val esik = ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()
    private val ses = ctx.getSystemService(AudioManager::class.java)

    private val gosterge = TextView(ctx).apply {
        setTextColor(Color.WHITE)
        textSize = 17f
        setPadding((18 * yog).toInt(), (10 * yog).toInt(), (18 * yog).toInt(), (10 * yog).toInt())
        background = GradientDrawable().apply { cornerRadius = 22 * yog; setColor(0x99000000.toInt()) }
        visibility = GONE
    }

    init {
        addView(icerik, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(gosterge, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    /** Görünümü bırak (tam ekran kapanırken WebView kendi görünümünü geri alır). */
    fun birak() { removeView(icerik) }

    private enum class Kip { YOK, PARLAKLIK, SES, HIZ }
    private var kip = Kip.YOK
    private var devraldi = false
    private var basX = 0f
    private var basY = 0f
    private var basDeger = 0f
    private var sonDokunma = 0L
    private var sonDokunmaX = 0f
    private var sonDokunmaY = 0f
    /** Son atlamanın yönü ve zamanı: hemen ardından tek dokunuş da atlar (YouTube gibi seri). */
    private var seriYon = 0
    private var seriSon = 0L
    private var seriToplam = 0
    private var sonOlay: MotionEvent? = null

    private val uzunBasma = Runnable {
        if (kip != Kip.YOK || devraldi) return@Runnable
        kip = Kip.HIZ
        devral()
        performHapticFeedback(HAPTIC_FEEDBACK_ENABLED)
        komut("hiz,2")
        goster("2×  ▶▶", Gravity.TOP or Gravity.CENTER_HORIZONTAL, kalici = true)
    }
    private val gizle = Runnable { gosterge.animate().alpha(0f).setDuration(180).withEndAction { gosterge.visibility = GONE }.start() }

    override fun dispatchTouchEvent(o: MotionEvent): Boolean {
        val kenar = 48 * yog
        when (o.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                kip = Kip.YOK; devraldi = false
                basX = o.x; basY = o.y
                sonOlay?.recycle(); sonOlay = MotionEvent.obtain(o)
                val simdi = SystemClock.uptimeMillis()
                val yon = when { o.x < width / 3f -> -1; o.x > width * 2f / 3f -> 1; else -> 0 }
                val cift = simdi - sonDokunma < ViewConfiguration.getDoubleTapTimeout() &&
                    abs(o.x - sonDokunmaX) < 80 * yog && abs(o.y - sonDokunmaY) < 80 * yog
                val seri = yon != 0 && yon == seriYon && simdi - seriSon < 700
                if (!ciftDokunmaKendinde && yon != 0 && (cift || seri)) {
                    // İkinci dokunuş oynatıcıya hiç gitmez (ilki gitti: denetimleri gösterir, zararsız).
                    devraldi = true
                    if (!seri) seriToplam = 0
                    seriYon = yon; seriSon = simdi; seriToplam += 10
                    komut("atla,${yon * 10}")
                    goster(if (yon < 0) "⟲  $seriToplam sn" else "$seriToplam sn  ⟳",
                        Gravity.CENTER_VERTICAL or (if (yon < 0) Gravity.START else Gravity.END))
                    return true
                }
                if (o.y > kenar && o.y < height - kenar) postDelayed(uzunBasma, 450)
            }
            MotionEvent.ACTION_MOVE -> {
                sonOlay?.recycle(); sonOlay = MotionEvent.obtain(o)
                val dx = o.x - basX; val dy = o.y - basY
                if (kip == Kip.YOK && !devraldi && (abs(dx) > esik || abs(dy) > esik)) {
                    removeCallbacks(uzunBasma)
                    if (abs(dy) > 2 * abs(dx) && basY > kenar && basY < height - kenar) {
                        kip = if (basX < width / 2f) Kip.PARLAKLIK else Kip.SES
                        basY = o.y
                        basDeger = if (kip == Kip.PARLAKLIK) parlaklik() else
                            ses.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / ses.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        devral()
                    }
                }
                when (kip) {
                    Kip.PARLAKLIK -> {
                        val d = (basDeger - (o.y - basY) / (height * 0.6f)).coerceIn(0.01f, 1f)
                        pencere.attributes = pencere.attributes.apply { screenBrightness = d }
                        goster("☀  %${(d * 100).toInt()}", Gravity.TOP or Gravity.CENTER_HORIZONTAL, kalici = true)
                    }
                    Kip.SES -> {
                        val en = ses.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        val d = (basDeger - (o.y - basY) / (height * 0.6f)).coerceIn(0f, 1f)
                        ses.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(d * en), 0)
                        goster((if (d == 0f) "🔇" else "🔊") + "  %${(d * 100).toInt()}", Gravity.TOP or Gravity.CENTER_HORIZONTAL, kalici = true)
                    }
                    else -> Unit
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(uzunBasma)
                if (kip == Kip.HIZ) komut("hiz,1")
                if (kip != Kip.YOK) postDelayed(gizle, 350)
                if (o.actionMasked == MotionEvent.ACTION_UP && kip == Kip.YOK && !devraldi) {
                    sonDokunma = SystemClock.uptimeMillis(); sonDokunmaX = o.x; sonDokunmaY = o.y
                } else sonDokunma = 0L
                val al = devraldi
                kip = Kip.YOK; devraldi = false
                if (al) return true
            }
        }
        if (devraldi) return true
        return super.dispatchTouchEvent(o)
    }

    /** Hareketi oynatıcıdan al: ona bir "iptal" gönder, gerisini kendimiz işleriz. */
    private fun devral() {
        if (devraldi) return
        devraldi = true
        val o = sonOlay ?: return
        val iptal = MotionEvent.obtain(o).apply { action = MotionEvent.ACTION_CANCEL }
        super.dispatchTouchEvent(iptal)
        iptal.recycle()
    }

    private fun parlaklik(): Float {
        val p = pencere.attributes.screenBrightness
        if (p >= 0f) return p
        return runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(0.5f)
    }

    private fun goster(metin: String, yer: Int, kalici: Boolean = false) {
        removeCallbacks(gizle)
        gosterge.text = metin
        (gosterge.layoutParams as LayoutParams).let { lp ->
            val pay = (48 * yog).toInt()
            lp.gravity = yer
            lp.setMargins(pay, pay, pay, pay)
            gosterge.layoutParams = lp
        }
        gosterge.animate().cancel()
        gosterge.alpha = 1f
        gosterge.visibility = VISIBLE
        if (!kalici) postDelayed(gizle, 650)
    }
}
