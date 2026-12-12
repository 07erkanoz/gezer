package com.erkanoz.gezer.ui

import android.view.View
import android.view.WindowInsets as AndroidInsets
import android.view.WindowInsetsController
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView

internal enum class SistemCubuguKipi { NORMAL, TARAYICI, VIDEO }

internal val LocalSistemCubuguKipi = compositionLocalOf { SistemCubuguKipi.NORMAL }

@Composable
internal fun tarayiciKenarPayi(): WindowInsets = when (LocalSistemCubuguKipi.current) {
    SistemCubuguKipi.NORMAL -> WindowInsets.safeDrawing
    SistemCubuguKipi.TARAYICI -> WindowInsets.displayCutout.union(WindowInsets.ime).union(WindowInsets.navigationBars)
    SistemCubuguKipi.VIDEO -> WindowInsets.displayCutout.union(WindowInsets.ime)
}

/** Her pencere kendi sistem çubuklarını yönetir; geçici Android hareketleri bu tercihi değiştirmez. */
@Composable
internal fun PencereCubuklari(kip: SistemCubuguKipi = LocalSistemCubuguKipi.current) {
    val gorunum = LocalView.current
    DisposableEffect(gorunum, kip) {
        fun uygula() {
            val denetleyici = gorunum.windowInsetsController ?: return
            denetleyici.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            when (kip) {
                SistemCubuguKipi.NORMAL -> denetleyici.show(AndroidInsets.Type.systemBars())
                SistemCubuguKipi.TARAYICI -> {
                    denetleyici.hide(AndroidInsets.Type.statusBars())
                    // Android'in geri gezinmesi için alt sistem alanı görünür kalır.
                    denetleyici.show(AndroidInsets.Type.navigationBars())
                }
                SistemCubuguKipi.VIDEO -> denetleyici.hide(AndroidInsets.Type.systemBars())
            }
        }
        val dinleyici = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = uygula()
            override fun onViewDetachedFromWindow(v: View) = Unit
        }
        gorunum.addOnAttachStateChangeListener(dinleyici)
        if (gorunum.isAttachedToWindow) uygula()
        onDispose { gorunum.removeOnAttachStateChangeListener(dinleyici) }
    }
}

@Composable
internal fun GezerUyariPenceresi(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    val tamEkran = LocalSistemCubuguKipi.current != SistemCubuguKipi.NORMAL
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = if (tamEkran) Modifier.windowInsetsPadding(tarayiciKenarPayi()) else Modifier,
        title = {
            PencereCubuklari()
            title()
        },
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        properties = androidx.compose.ui.window.DialogProperties(decorFitsSystemWindows = !tamEkran),
    )
}
