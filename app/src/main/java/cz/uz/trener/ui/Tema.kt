package cz.uz.trener.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.uz.trener.R

/** Barvy ze zadání, kapitola Vzhled. */
@Immutable
data class Barvy(
    val top: Color,
    val bg: Color,
    val panel: Color,
    val ink: Color,
    val mute: Color,
    val line: Color,
    val soft: Color,
    val red: Color,
    val ok: Color,
) {
    // Na horní ploše je text světlý v obou režimech, stejně jako na učební stránce.
    val naTop: Color = Color.White
    val naTopMute: Color = Color(0xFFD8EBE9)
    val merunka: Color = Color(0xFFFFD9B5)
    val naMerunce: Color = Color(0xFF122A2D)

    /** Ikony a výběr na pozadí. V tmavém režimu by petrolejová zanikla. */
    val zvyrazneni: Color = if (bg == Color.White) top else ok
}

private val Svetle = Barvy(
    top = Color(0xFF0B5258),
    bg = Color(0xFFFFFFFF),
    panel = Color(0xFFF1F6F5),
    ink = Color(0xFF122A2D),
    mute = Color(0xFF4A6366),
    line = Color(0xFFCBD9D8),
    soft = Color(0xFFFFE8D3),
    red = Color(0xFFC2301C),
    ok = Color(0xFF0B6B55),
)

private val Tmave = Barvy(
    top = Color(0xFF07393E),
    bg = Color(0xFF0C1F22),
    panel = Color(0xFF12292D),
    ink = Color(0xFFE9F3F1),
    mute = Color(0xFFA3BCBB),
    line = Color(0xFF2C494C),
    soft = Color(0xFF3A2A1F),
    red = Color(0xFFFF8F78),
    ok = Color(0xFF6FD6B6),
)

@OptIn(ExperimentalTextApi::class)
private val Alegreya = FontFamily(
    Font(
        R.font.alegreya,
        FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

private val AlegreyaSans = FontFamily(
    Font(R.font.alegreya_sans_regular, FontWeight.Normal),
    Font(R.font.alegreya_sans_medium, FontWeight.Medium),
    Font(R.font.alegreya_sans_bold, FontWeight.Bold),
)

// Alegreya má výchozí skákavé číslice. „lnum“ je srovná na výšku, „tnum“ i na šířku.
private fun nadpis(velikost: Int) = TextStyle(
    fontFamily = Alegreya,
    fontWeight = FontWeight.Bold,
    fontSize = velikost.sp,
    lineHeight = (velikost * 1.2f).sp,
    fontFeatureSettings = "lnum",
)

private fun text(velikost: Int, vaha: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = AlegreyaSans,
    fontWeight = vaha,
    fontSize = velikost.sp,
    lineHeight = (velikost * 1.4f).sp,
    fontFeatureSettings = "lnum",
)

/** Nejmenší text je 16 sp. */
@Immutable
object Pisma {
    val h1 = nadpis(34)
    val h2 = nadpis(24)
    val h3 = nadpis(20)
    val velkeCislo = nadpis(64)
    val telo = text(18)
    val teloSilne = text(18, FontWeight.Bold)
    val moznost = text(18, FontWeight.Medium)
    val male = text(16)
    val cas = text(20, FontWeight.Bold).copy(fontFeatureSettings = "lnum, tnum")
}

object Tvary {
    val tlacitko = RoundedCornerShape(6.dp)
    val karta = RoundedCornerShape(10.dp)
}

private val LokalniBarvy = staticCompositionLocalOf { Svetle }

val barvy: Barvy
    @Composable get() = LokalniBarvy.current

@Composable
fun TemaTrener(tmavy: Boolean = isSystemInDarkTheme(), obsah: @Composable () -> Unit) {
    val b = if (tmavy) Tmave else Svetle
    val zaklad = if (tmavy) darkColorScheme() else lightColorScheme()
    CompositionLocalProvider(LokalniBarvy provides b) {
        // Material se používá jen na dialog a potvrzovací prvky, ať ladí se zbytkem.
        MaterialTheme(
            colorScheme = zaklad.copy(
                primary = b.zvyrazneni,
                onPrimary = if (tmavy) b.bg else Color.White,
                background = b.bg,
                onBackground = b.ink,
                surface = b.bg,
                onSurface = b.ink,
                surfaceContainerHigh = b.panel,
                surfaceContainerHighest = b.line,
                onSurfaceVariant = b.mute,
                outline = b.line,
                error = b.red,
            ),
            typography = Typography(
                headlineSmall = Pisma.h2,
                bodyLarge = Pisma.telo,
                bodyMedium = Pisma.telo,
                labelLarge = Pisma.teloSilne,
            ),
            content = obsah,
        )
    }
}
