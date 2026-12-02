package com.erkanoz.gezer.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.erkanoz.gezer.ayar.Ayarlar
import com.erkanoz.gezer.ayar.TemaSecimi

/**
 * Kabuğun renk takımı. Üç tür var: açık, koyu ve "cam" (duvar kâğıdının
 * üstündeki saydam çubuklar). Bileşenler rengi `Renk.X` ile okur; hangi
 * takımın geçerli olduğunu bulunduğu yer belirler (`LocalPalet`).
 */
data class Palet(
    val koyu: Boolean,
    val murekkep: Color,  // kabuk zemini
    val panel: Color,     // kart, seçili sekme
    val panel2: Color,    // adres kutusu, ikincil yüzey
    val yazi: Color,
    val soluk: Color,
    val pasif: Color,
    val cizgi: Color,
)

val AcikPalet = Palet(false, Color(0xFFF3F4F6), Color(0xFFFFFFFF), Color(0xFFE7E9ED),
    Color(0xFF16191E), Color(0xFF5E6570), Color(0xFFA3A9B2), Color(0xFFDDE0E5))

val KoyuPalet = Palet(true, Color(0xFF0F1012), Color(0xFF1C1D20), Color(0xFF2A2B2F),
    Color(0xFFF2F2F3), Color(0xFFA1A1A8), Color(0xFF5A5A61), Color(0xFF2C2D31))

/** Koyu duvar kâğıdının üstü: saydam zemin, beyaz yazı, koyu buzlu kutular. */
val CamKoyuPalet = Palet(true, Color.Transparent, Color.Black.copy(alpha = 0.38f), Color.Black.copy(alpha = 0.55f),
    Color.White, Color.White.copy(alpha = 0.78f), Color.White.copy(alpha = 0.4f), Color.White.copy(alpha = 0.16f))

/** Açık duvar kâğıdının üstü: saydam zemin, koyu yazı, açık buzlu kutular. */
val CamAcikPalet = Palet(false, Color.Transparent, Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.72f),
    Color(0xFF16191E), Color(0xFF16191E).copy(alpha = 0.7f), Color(0xFF16191E).copy(alpha = 0.35f), Color.Black.copy(alpha = 0.12f))

val LocalPalet = staticCompositionLocalOf { AcikPalet }

object Renk {
    val Murekkep: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.murekkep
    val Zemin: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.murekkep
    val Panel: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.panel
    val Panel2: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.panel2
    val Yazi: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.yazi
    val Vurgu: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.yazi
    val VurguAcik: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.yazi
    val Turuncu: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.yazi
    val Soluk: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.soluk
    val Pasif: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.pasif
    val Cizgi: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.cizgi

    // Takımdan bağımsız sabitler (beyaz kartlar, sayfa, uyarılar).
    val Beyaz = Color(0xFFFFFFFF)
    val Koyu = Color(0xFF16191E)
    val GriYazi = Color(0xFF5E6570)
    val Ilerleme = Color(0xFF2F5BE8)
    val TuruncuAcik = Color(0xFF8A4B12)
    val Yesil = Color(0xFF1E7A46)
    val Kirmizi = Color(0xFFB3261E)
}

/** Yüzen şerit (Safari/Opera): yarı saydam, ince kenarlı. */
val SeritKoyu = Color(0xFF1C1C1F).copy(alpha = 0.68f)
val SeritAcik = Color(0xFFFFFFFF).copy(alpha = 0.72f)

/** Yarı saydam yüzeyler (sekme ekranı alt çubuğu vb.). */
val CamZemin: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.murekkep.copy(alpha = 0.94f)
val CamKenar: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.cizgi
val CamIc: Color @Composable @ReadOnlyComposable get() = LocalPalet.current.panel2

@Composable
fun koyuTemaMi(ayarlar: Ayarlar): Boolean = when (ayarlar.tema) {
    TemaSecimi.SISTEM -> isSystemInDarkTheme()
    TemaSecimi.ACIK -> false
    TemaSecimi.KOYU -> true
}

@Composable
fun GezerTema(koyu: Boolean, icerik: @Composable () -> Unit) {
    val p = if (koyu) KoyuPalet else AcikPalet
    val sema = if (koyu) darkColorScheme(
        primary = p.yazi, onPrimary = p.murekkep, background = p.murekkep, onBackground = p.yazi,
        surface = p.panel, onSurface = p.yazi, surfaceVariant = p.panel2, onSurfaceVariant = p.soluk,
        surfaceContainer = p.panel, surfaceContainerHigh = p.panel, outline = p.cizgi, error = Renk.Kirmizi,
    ) else lightColorScheme(
        primary = p.yazi, onPrimary = p.murekkep, background = p.murekkep, onBackground = p.yazi,
        surface = p.panel, onSurface = p.yazi, surfaceVariant = p.panel2, onSurfaceVariant = p.soluk,
        surfaceContainer = p.panel, surfaceContainerHigh = p.panel, outline = p.cizgi, error = Renk.Kirmizi,
    )
    CompositionLocalProvider(LocalPalet provides p) { MaterialTheme(colorScheme = sema, content = icerik) }
}
