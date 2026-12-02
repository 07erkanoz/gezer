package com.erkanoz.gezer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkanoz.gezer.MainActivity
import kotlinx.coroutines.delay
import org.json.JSONObject
import org.json.JSONTokener

/** Sayfadaki (ya da tam ekrandaki) videonun durumu. */
data class VideoDurumu(val duraklatildi: Boolean, val sure: Double, val uzunluk: Double)

/** Önce tam ekrandaki video, yoksa sayfada en büyük görünen video. */
private const val BUL = "(function(){var f=document.fullscreenElement,v=null;" +
    "if(f){v=f.tagName==='VIDEO'?f:f.querySelector('video');}" +
    "if(!v){var en=0;document.querySelectorAll('video').forEach(function(x){var r=x.getBoundingClientRect(),a=r.width*r.height;if(a>en){en=a;v=x;}});}" +
    "return v;})()"

private fun calistir(e: MainActivity, komut: String, sonuc: ((String?) -> Unit)? = null) {
    val wv = e.sekmeler.odakta?.webView
    if (wv == null) { sonuc?.invoke(null); return }
    wv.evaluateJavascript("(function(){var v=$BUL;if(!v)return null;$komut})()", sonuc)
}

/**
 * Masa duruşunda (yarı katlı) alt yarıdaki video denetimleri: oynat/duraklat,
 * 10 sn geri/ileri ve konum çubuğu. Video üst yarıda kalır, parmak ekranı örtmez.
 * Video yoksa hiçbir şey çizilmez.
 */
@Composable
fun VideoDenetimi(e: MainActivity, modifier: Modifier = Modifier) {
    var d by remember { mutableStateOf<VideoDurumu?>(null) }
    var surukleniyor by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            calistir(e, "return JSON.stringify({p:v.paused,t:v.currentTime,d:isFinite(v.duration)?v.duration:0});") { j ->
                d = runCatching {
                    val ic = JSONTokener(j ?: "null").nextValue() as? String ?: return@runCatching null
                    val o = JSONObject(ic)
                    VideoDurumu(o.optBoolean("p", true), o.optDouble("t", 0.0), o.optDouble("d", 0.0))
                }.getOrNull()
            }
            delay(500)
        }
    }
    val v = d ?: return
    Column(
        modifier.widthIn(max = 640.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Renk.Panel2).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Video", color = Renk.Yazi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("${sureYaz(surukleniyor?.toDouble()?.times(v.uzunluk) ?: v.sure)} / ${sureYaz(v.uzunluk)}", color = Renk.Soluk, fontSize = 12.sp)
        }
        if (v.uzunluk > 0) Slider(
            value = surukleniyor ?: (v.sure / v.uzunluk).toFloat().coerceIn(0f, 1f),
            onValueChange = { surukleniyor = it },
            onValueChangeFinished = {
                surukleniyor?.let { o -> calistir(e, "v.currentTime=v.duration*$o;") }
                surukleniyor = null
            },
            colors = SliderDefaults.colors(thumbColor = Renk.Yazi, activeTrackColor = Renk.Yazi, inactiveTrackColor = Renk.Cizgi),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IkonDugme(Icons.Filled.Replay10, "10 saniye geri", { calistir(e, "v.currentTime=Math.max(0,v.currentTime-10);") }, boyut = 56.dp)
            Box(Modifier.clip(RoundedCornerShape(50)).background(Renk.Yazi)) {
                IkonDugme(if (v.duraklatildi) Icons.Filled.PlayArrow else Icons.Filled.Pause, if (v.duraklatildi) "Oynat" else "Duraklat",
                    { calistir(e, "if(v.paused)v.play();else v.pause();") }, boyut = 64.dp, renk = Renk.Murekkep)
            }
            IkonDugme(Icons.Filled.Forward10, "10 saniye ileri", { calistir(e, "v.currentTime=v.currentTime+10;") }, boyut = 56.dp)
        }
    }
}

private fun sureYaz(sn: Double): String {
    val t = sn.toLong().coerceAtLeast(0)
    val s = t / 3600
    val d = (t % 3600) / 60
    val n = t % 60
    return if (s > 0) "%d:%02d:%02d".format(s, d, n) else "%d:%02d".format(d, n)
}

/** Tam ekran video + masa duruşu: alt yarıya konan pencere içeriği. */
@Composable
fun MasaVideoPaneli(e: MainActivity) {
    GezerTema(true) {
        Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0D)).padding(16.dp), contentAlignment = Alignment.Center) {
            VideoDenetimi(e)
        }
    }
}
