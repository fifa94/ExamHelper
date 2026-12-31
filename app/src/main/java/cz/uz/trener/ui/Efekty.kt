package cz.uz.trener.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import cz.uz.trener.domain.Zvuk
import cz.uz.trener.domain.vyskaZaSerii
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Všechny efekty běží přes Animatable. Když jsou v systému vypnuté animace, skočí rovnou na konec,
 * takže se nic nenakreslí. Vypínač v aplikaci je [LokalniEfekty].
 */
val LokalniEfekty = staticCompositionLocalOf { true }

/** Přehraje zvuk v dané výšce. Vypínač zvuků řeší ten, kdo funkci dodá. */
val LokalniZvuk = staticCompositionLocalOf<(Zvuk, Float) -> Unit> { { _, _ -> } }

private val BarvyJisker =
    listOf(Color(0xFFF2A93B), Color(0xFFC2301C), Color(0xFF0B8F70), Color(0xFFFF8F78), Color(0xFF2E9AA3))

/** Slovo za sérii správných odpovědí, null = teď se neslaví. */
fun pochvalaZaSerii(serie: Int): String? = when {
    serie == 3 -> "Paráda!"
    serie == 5 -> "Skvěle!"
    serie == 8 -> "Famózní!"
    serie >= 12 && serie % 4 == 0 -> "Nezastavitelná!"
    else -> null
}

/** Jedna raketa ohňostroje. Souřadnice jsou v podílech obrazovky, časy v sekundách. */
private class Raketa(
    val start: Float,
    val x: Float,
    val y: Float,
    val barva: Color,
    val druha: Color,
    val jiskry: List<Offset>,
) {
    val vybuch get() = start + STOUPANI
}

private const val STOUPANI = 0.45f
private const val HORENI = 1.3f
private const val ROZESTUP = 0.32f

private fun rakety(pocet: Int, random: Random): List<Raketa> = List(pocet) { i ->
    Raketa(
        start = i * ROZESTUP,
        x = 0.15f + 0.7f * ((i * 0.38f + random.nextFloat() * 0.25f) % 1f),
        y = 0.12f + 0.3f * random.nextFloat(),
        barva = BarvyJisker[i % BarvyJisker.size],
        druha = BarvyJisker[(i + 2) % BarvyJisker.size],
        jiskry = jiskry(46, random),
    )
}

private fun jiskry(pocet: Int, random: Random): List<Offset> = List(pocet) { i ->
    val uhel = 2 * PI * i / pocet + random.nextFloat() * 0.2
    val sila = 0.45f + 0.55f * random.nextFloat()
    Offset((cos(uhel) * sila).toFloat(), (sin(uhel) * sila).toFloat())
}

/** Jiskry rychle vyletí, zpomalí a pak padají. [cas] je od 0 do 1. */
private fun DrawScope.nakresliJiskry(
    stred: Offset,
    jiskry: List<Offset>,
    dosah: Float,
    cas: Float,
    barva: Color,
    druha: Color,
) {
    fun misto(smer: Offset, t: Float): Offset {
        val rozlet = 1 - (1 - t) * (1 - t) * (1 - t)
        return stred + smer * (dosah * rozlet) + Offset(0f, dosah * 0.55f * t * t)
    }
    val viditelnost = (1.4f * (1 - cas)).coerceIn(0f, 1f)
    jiskry.forEachIndexed { i, smer ->
        drawLine(
            color = if (i % 3 == 0) druha else barva,
            start = misto(smer, (cas - 0.07f).coerceAtLeast(0f)),
            end = misto(smer, cas),
            strokeWidth = 4.dp.toPx() * (1 - 0.6f * cas),
            cap = StrokeCap.Round,
            alpha = viditelnost,
        )
    }
}

/**
 * Ohňostroj přes celý [obsah]. Pustí se jen jednou, první dotyk ho ukončí a zároveň projde
 * na tlačítko pod ním, takže nikdy nezdržuje.
 */
@Composable
fun Ohnostroj(spustit: Boolean, pocetRaket: Int, modifier: Modifier = Modifier, obsah: @Composable () -> Unit) {
    var hotovo by rememberSaveable { mutableStateOf(false) }
    var zahrano by rememberSaveable { mutableStateOf(false) }
    val bezi = spustit && !hotovo && LokalniEfekty.current
    val prehraj = LokalniZvuk.current
    LaunchedEffect(spustit) {
        // Fanfára zazní i s vypnutým ohňostrojem.
        if (spustit && !zahrano) prehraj(Zvuk.FANFARA, 1f)
        if (spustit) zahrano = true
    }
    Box(
        modifier.pointerInput(bezi) {
            if (bezi) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    hotovo = true
                }
            }
        },
    ) {
        obsah()
        if (bezi) {
            val haptika = LocalHapticFeedback.current
            val zvuk = LokalniZvuk.current
            val rakety = remember { rakety(pocetRaket, Random.Default) }
            val delka = rakety.last().vybuch + HORENI
            val cas = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                cas.animateTo(delka, tween((delka * 1_000).roundToInt(), easing = LinearEasing))
                hotovo = true
            }
            LaunchedEffect(Unit) {
                snapshotFlow { rakety.count { cas.value >= it.vybuch } }.collect {
                    if (it > 0) {
                        haptika.performHapticFeedback(HapticFeedbackType.Confirm)
                        // Každá raketa práskne trochu jinak.
                        zvuk(Zvuk.VYBUCH, 0.8f + 0.1f * (it * 3 % 5))
                    }
                }
            }
            Canvas(Modifier.matchParentSize()) {
                rakety.forEach { r ->
                    val cil = Offset(r.x * size.width, r.y * size.height)
                    val odStartu = cas.value - r.start
                    if (odStartu in 0f..STOUPANI) {
                        val t = FastOutSlowInEasing.transform(odStartu / STOUPANI)
                        val y = size.height + (cil.y - size.height) * t
                        drawLine(
                            r.barva,
                            Offset(cil.x, y + 34.dp.toPx() * (1 - t)),
                            Offset(cil.x, y),
                            4.dp.toPx(),
                            StrokeCap.Round,
                        )
                    }
                    val horeni = (cas.value - r.vybuch) / HORENI
                    if (horeni in 0f..1f) {
                        nakresliJiskry(cil, r.jiskry, size.width * 0.36f, horeni, r.barva, r.druha)
                    }
                }
            }
        }
    }
}

/** Zapružení a jiskry u správné možnosti, zatřesení u chybné. */
@Composable
fun OdezvaMoznosti(stav: StavMoznosti, slavit: Boolean, serie: Int, obsah: @Composable () -> Unit) {
    val zvuk = LokalniZvuk.current
    val efekty = LokalniEfekty.current
    val haptika = LocalHapticFeedback.current
    val zvetseni = remember { Animatable(1f) }
    val posun = remember { Animatable(0f) }
    val vyboj = remember { Animatable(0f) }
    val jiskry = remember { jiskry(26, Random.Default) }

    LaunchedEffect(stav) {
        if (stav == StavMoznosti.SPRAVNA && slavit) zvuk(Zvuk.CINKNUTI, vyskaZaSerii(serie))
        if (stav == StavMoznosti.CHYBNA) zvuk(Zvuk.CHYBA, 1f)
        if (!efekty) return@LaunchedEffect
        if (stav == StavMoznosti.SPRAVNA && slavit) {
            haptika.performHapticFeedback(HapticFeedbackType.Confirm)
            zvetseni.snapTo(1.06f)
            zvetseni.animateTo(1f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMedium))
        }
        if (stav == StavMoznosti.CHYBNA) {
            haptika.performHapticFeedback(HapticFeedbackType.Reject)
            posun.animateTo(
                0f,
                keyframes {
                    durationMillis = 300
                    -8f at 50
                    8f at 120
                    -5f at 190
                    3f at 250
                },
            )
        }
    }
    LaunchedEffect(stav) {
        if (efekty && slavit && stav == StavMoznosti.SPRAVNA) vyboj.animateTo(1f, tween(750, easing = LinearEasing))
    }
    Box(
        Modifier
            .zIndex(if (vyboj.isRunning) 1f else 0f)
            .graphicsLayer {
                scaleX = zvetseni.value
                scaleY = zvetseni.value
                translationX = posun.value.dp.toPx()
            }
            .drawWithContent {
                drawContent()
                val t = vyboj.value
                if (t > 0f && t < 1f) {
                    nakresliJiskry(center, jiskry, size.width * 0.42f, t, BarvyJisker[0], BarvyJisker[2])
                }
            },
    ) { obsah() }
}

/** Velké slovo uprostřed obrazovky při sérii správných odpovědí. Dotyky pouští skrz. */
@Composable
fun PochvalaZaSerii(serie: Int, modifier: Modifier = Modifier) {
    val slovo = pochvalaZaSerii(serie)
    if (slovo == null || !LokalniEfekty.current) return
    val velikost = remember(serie) { Animatable(0.3f) }
    val viditelnost = remember(serie) { Animatable(1f) }
    LaunchedEffect(serie) {
        velikost.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
    }
    LaunchedEffect(serie) { viditelnost.animateTo(0f, tween(350, delayMillis = 900)) }
    Box(modifier.fillMaxSize().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Text(
            "$slovo\n$serie v řadě",
            Modifier
                .graphicsLayer {
                    scaleX = velikost.value
                    scaleY = velikost.value
                    rotationZ = -5f
                    alpha = viditelnost.value
                }
                .background(barvy.bg, RoundedCornerShape(10.dp))
                .border(4.dp, barvy.red, RoundedCornerShape(10.dp))
                .padding(horizontal = 24.dp, vertical = 12.dp),
            style = Pisma.h1,
            color = barvy.red,
            textAlign = TextAlign.Center,
        )
    }
}

/** Dopad razítka: přiletí velké a zastaví se. */
@Composable
fun Dopad(spustit: Boolean, zpozdeniMs: Int = 0, obsah: @Composable () -> Unit) {
    val efekty = LokalniEfekty.current
    var dopadlo by rememberSaveable { mutableStateOf(!spustit) }
    val zvuk = LokalniZvuk.current
    val prubeh = remember { Animatable(if (dopadlo || !efekty) 1f else 0f) }
    val haptika = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        if (prubeh.value < 1f) {
            prubeh.animateTo(1f, tween(260, delayMillis = zpozdeniMs, easing = FastOutSlowInEasing))
            haptika.performHapticFeedback(HapticFeedbackType.LongPress)
            zvuk(Zvuk.RAZITKO, 1f)
        }
        dopadlo = true
    }
    Box(
        Modifier.graphicsLayer {
            val zvetseni = 1f + 1.6f * (1 - prubeh.value)
            scaleX = zvetseni
            scaleY = zvetseni
            alpha = prubeh.value
        },
    ) { obsah() }
}

/** „23 z 30“, kde první číslo naskakuje od nuly. Čtečka obrazovky dostane rovnou výsledek. */
@Composable
fun NaskakujiciSkore(hodnota: Int, celkem: Int, spustit: Boolean) {
    val efekty = LokalniEfekty.current
    var naskocilo by rememberSaveable { mutableStateOf(!spustit) }
    val cislo = remember(hodnota) { Animatable(if (naskocilo || !efekty) hodnota.toFloat() else 0f) }
    LaunchedEffect(hodnota) {
        cislo.animateTo(hodnota.toFloat(), tween(1_200, easing = FastOutSlowInEasing))
        naskocilo = true
    }
    Text(
        "${cislo.value.roundToInt()} z $celkem",
        Modifier.semantics { contentDescription = "$hodnota z $celkem" },
        style = Pisma.velkeCislo,
        color = barvy.ink,
    )
}

@Composable
fun RazitkoSchvaleno(spustit: Boolean) = Dopad(spustit, zpozdeniMs = 1_100) {
    Text(
        "SCHVÁLENO",
        Modifier
            .padding(vertical = 6.dp)
            .graphicsLayer { rotationZ = -4f }
            .border(4.dp, barvy.red, RoundedCornerShape(8.dp))
            .padding(horizontal = 18.dp, vertical = 6.dp),
        style = Pisma.h1,
        color = barvy.red,
    )
}
