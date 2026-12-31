package cz.uz.trener.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cz.uz.trener.data.BarvaSovy
import cz.uz.trener.domain.Predmet
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.delay

enum class Nalada { KLID, RADOST, POVZBUZENI }

/** Souřadnice jsou z SVG na učební stránce, scéna je o 120 jednotek širší kvůli vybavení. */
private const val SIRKA = 420f
private const val VYSKA = 250f
private const val POSUN_SOVY = 60f

private fun cesta(d: String): Path = PathParser().parsePathString(d).toPath()

private object Tvar {
    val telo = cesta("M150 34c58 0 82 44 82 98 0 50-28 82-82 82s-82-32-82-82c0-54 24-98 82-98z")
    val stin = cesta("M190 46c30 18 42 50 42 86 0 50-28 82-82 82 44-20 62-90 40-168z")
    val usi = cesta("M78 62 70 14l44 28zM222 62l8-48-44 28z")
    val bricho = cesta("M150 112c36 0 52 28 52 56 0 30-20 46-52 46s-52-16-52-46c0-28 16-56 52-56z")
    val pirka =
        cesta("M124 150q9 10 18 0m16 0q9 10 18 0m-35 20q9 10 18 0m-41 18q9 10 18 0m18 0q9 10 18 0")
    val zobak = cesta("m140 106 10 22 10-22z")
    val praveKridlo = cesta("M222 130c26 6 34 24 30 44l-16 2c0-16-8-24-22-28z")
    val leveKridlo = cesta("M76 140c-24 0-42-18-50-46 24 4 44 14 58 30z")
    val stastneOci = cesta("M104 94q14-18 28 0M168 94q14-18 28 0")
    val oboci = cesta("M100 50q14-10 30-4M170 46q16-6 30 4")
}

private object B {
    val krem = Color(0xFFFFF1E2)
    val inkoust = Color(0xFF122A2D)
    val pecet = Color(0xFFC2301C)
    val drevo = Color(0xFFFFD9B5)
    val hrana = Color(0xFFE9B487)
    val zlata = Color(0xFFF2A93B)
    val zelena = Color(0xFF0B8F70)
    val nebe = Color(0xFFBFE3EA)
}

private class Peri(val svetle: Color, val tmave: Color, val bricho: Color)

private val PERI = mapOf(
    BarvaSovy.HNEDA to Peri(Color(0xFFC98A5B), Color(0xFFA96D42), Color(0xFFFFF1E2)),
    BarvaSovy.SEDA to Peri(Color(0xFF93A3AA), Color(0xFF6D7F88), Color(0xFFEFF4F5)),
    BarvaSovy.SNEZNA to Peri(Color(0xFFF3EFE6), Color(0xFFCFC6B6), Color(0xFFFFFFFF)),
    BarvaSovy.REZAVA to Peri(Color(0xFFDF7F45), Color(0xFFB55A2A), Color(0xFFFFE9D6)),
)

val LokalniBarvaSovy = staticCompositionLocalOf { BarvaSovy.HNEDA }

/** Jen hlava, pro výběr barvy. */
@Composable
fun HlavaSovy(barva: BarvaSovy) {
    val peri = PERI.getValue(barva)
    Canvas(Modifier.fillMaxWidth().aspectRatio(190f / 140f)) {
        scale(size.width / 190f, Offset.Zero) {
            clipRect(right = 190f, bottom = 140f) {
                translate(-55f, -6f) { sova(Nalada.KLID, 0f, peri) }
            }
        }
    }
}

/** Sova u stolu se vším, co si do kanceláře zatím vysloužila. */
@Composable
fun SovaVKancelari(
    predmety: Set<Predmet>,
    nalada: Nalada,
    popis: String,
    modifier: Modifier = Modifier,
) {
    val pohyb = LokalniEfekty.current
    val peri = PERI.getValue(LokalniBarvaSovy.current)
    val mrknuti = remember { Animatable(0f) }
    val poskok = remember { Animatable(0f) }
    LaunchedEffect(pohyb) {
        while (pohyb) {
            delay(3_800)
            mrknuti.animateTo(1f, tween(90))
            mrknuti.animateTo(0f, tween(130))
        }
    }
    LaunchedEffect(nalada, pohyb) {
        if (pohyb && nalada == Nalada.RADOST) {
            poskok.snapTo(0f)
            poskok.animateTo(3f, tween(1_300, easing = FastOutSlowInEasing))
        }
    }
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(SIRKA / VYSKA)
            .semantics { contentDescription = popis },
    ) {
        scale(size.width / SIRKA, Offset.Zero) {
            pozadi(predmety)
            if (Predmet.KRESLO in predmety) translate(POSUN_SOVY, 0f) { kreslo() }
            translate(POSUN_SOVY, -14f * abs(sin(poskok.value * Math.PI)).toFloat()) {
                rotate(if (nalada == Nalada.POVZBUZENI) -5f else 0f, Offset(150f, 214f)) {
                    sova(nalada, mrknuti.value, peri)
                }
            }
            stul(predmety, peri)
        }
    }
}

private fun DrawScope.obdelnik(barva: Color, x: Float, y: Float, s: Float, v: Float, roh: Float = 0f) =
    drawRoundRect(barva, Offset(x, y), Size(s, v), CornerRadius(roh))

private fun DrawScope.pozadi(predmety: Set<Predmet>) {
    if (Predmet.OKNO in predmety) {
        obdelnik(B.drevo, 8f, 8f, 104f, 92f, 4f)
        obdelnik(B.nebe, 15f, 15f, 90f, 78f)
        drawCircle(B.zlata, 10f, Offset(84f, 36f))
        drawPath(cesta("M15 93V74q22-22 44-6t46-8v33z"), B.zelena)
        obdelnik(B.drevo, 57f, 15f, 5f, 78f)
        obdelnik(B.drevo, 15f, 50f, 90f, 5f)
    }
    if (Predmet.DIPLOM in predmety) {
        obdelnik(B.zlata, 318f, 4f, 66f, 46f, 3f)
        obdelnik(Color.White, 323f, 9f, 56f, 36f)
        drawPath(cesta("M331 18h40M331 26h28"), Color(0xFF9FB5B4), style = Stroke(3f))
        drawCircle(B.pecet, 6f, Offset(367f, 36f))
    }
    if (Predmet.POLICKA in predmety) {
        val sanony = listOf(B.pecet, B.zlata, B.zelena, B.krem, B.pecet, B.zelena)
        sanony.forEachIndexed { i, barva ->
            obdelnik(barva, 314f + i * 16f, 70f, 14f, 44f, 2f)
            obdelnik(Color.White.copy(alpha = 0.85f), 317f + i * 16f, 80f, 8f, 12f)
        }
        obdelnik(B.drevo, 306f, 114f, 108f, 8f, 2f)
    }
}

private fun DrawScope.kreslo() {
    obdelnik(Color(0xFF7A2114), 46f, 56f, 208f, 170f, 34f)
    obdelnik(B.pecet, 56f, 66f, 188f, 160f, 28f)
}

private fun DrawScope.sova(nalada: Nalada, mrknuti: Float, peri: Peri) {
    if (nalada != Nalada.KLID) drawPath(Tvar.leveKridlo, peri.tmave)
    drawPath(Tvar.telo, peri.svetle)
    drawPath(Tvar.stin, peri.tmave)
    drawPath(Tvar.usi, peri.tmave)
    drawPath(Tvar.bricho, peri.bricho)
    drawPath(Tvar.pirka, peri.svetle, style = Stroke(3f, cap = StrokeCap.Round))
    listOf(118f, 182f).forEach { x ->
        drawCircle(Color.White, 32f, Offset(x, 90f))
        drawCircle(B.pecet, 33f, Offset(x, 90f), style = Stroke(4f))
    }
    if (nalada == Nalada.RADOST) {
        drawPath(Tvar.stastneOci, B.inkoust, style = Stroke(7f, cap = StrokeCap.Round))
    } else {
        listOf(122f, 178f).forEach { x ->
            val vyska = 30f * (1f - 0.92f * mrknuti)
            drawOval(B.inkoust, Offset(x - 15f, 92f - vyska / 2), Size(30f, vyska))
            if (mrknuti < 0.4f) drawCircle(Color.White, 5f, Offset(x + 5f, 86f))
        }
        if (nalada == Nalada.POVZBUZENI) {
            drawPath(Tvar.oboci, B.inkoust, style = Stroke(5f, cap = StrokeCap.Round))
        }
    }
    drawPath(Tvar.zobak, B.zlata)
}

private fun DrawScope.stul(predmety: Set<Predmet>, peri: Peri) {
    if (Predmet.LAMPA in predmety) {
        drawPath(cesta("M34 158 8 214h84L62 158z"), Color(0x55FFE9A8))
        drawPath(cesta("M20 212V150l22-18"), B.zlata, style = Stroke(6f, cap = StrokeCap.Round))
        drawPath(cesta("M34 122l34 18-8 20-36-12z"), B.zlata)
        obdelnik(B.zlata, 6f, 208f, 30f, 7f, 3f)
    }
    obdelnik(B.drevo, 0f, 214f, SIRKA, 36f)
    obdelnik(B.hrana, 0f, 214f, SIRKA, 7f)
    if (Predmet.KYTKA in predmety) {
        drawPath(cesta("M392 184q-24-8-22-36 24 6 22 36q-2-32 20-42 6 28-20 42q-4-26 0-48"), B.zelena)
        drawPath(cesta("M392 186V146"), B.zelena, style = Stroke(4f))
        drawPath(cesta("M374 184h36l-5 32h-26z"), B.pecet)
    }
    if (Predmet.HRNEK in predmety) {
        drawPath(cesta("M352 192q14 0 14 9t-14 9"), Color.White, style = Stroke(5f))
        obdelnik(Color.White, 326f, 186f, 28f, 30f, 5f)
        obdelnik(B.zelena, 326f, 196f, 28f, 7f)
        drawPath(
            cesta("M334 180q-5-7 0-13t0-13M346 180q-5-7 0-13t0-13"),
            Color.White.copy(alpha = 0.6f),
            style = Stroke(3f, cap = StrokeCap.Round),
        )
    }
    translate(POSUN_SOVY, 0f) {
        rotate(-4f, Offset(70f, 208f)) {
            obdelnik(Color.White, 14f, 196f, 118f, 30f)
            drawPath(cesta("M22 205h46m-46 8h60"), Color(0xFF9FB5B4), style = Stroke(3f))
            drawCircle(B.pecet, 10f, Offset(110f, 210f), style = Stroke(3f))
        }
        val zlate = Predmet.ZLATE_RAZITKO in predmety
        val razitko = if (zlate) B.zlata else B.pecet
        val drzadlo = if (zlate) Color(0xFFB87512) else Color(0xFF7A2114)
        drawPath(Tvar.praveKridlo, peri.tmave)
        obdelnik(drzadlo, 236f, 150f, 14f, 34f, 5f)
        obdelnik(razitko, 222f, 182f, 42f, 16f, 3f)
        obdelnik(drzadlo, 226f, 198f, 34f, 8f)
    }
}

@Preview
@Composable
private fun UkazkaPrazdne() = SovaVKancelari(emptySet(), Nalada.KLID, "", Modifier.background(Color(0xFF0B5258)))

@Preview
@Composable
private fun UkazkaRadosti() =
    SovaVKancelari(Predmet.entries.toSet(), Nalada.RADOST, "", Modifier.background(Color(0xFF07393E)))

@Preview
@Composable
private fun UkazkaPovzbuzeni() = SovaVKancelari(
    setOf(Predmet.HRNEK, Predmet.LAMPA),
    Nalada.POVZBUZENI,
    "",
    Modifier.background(Color(0xFF0B5258)).padding(8.dp),
)
