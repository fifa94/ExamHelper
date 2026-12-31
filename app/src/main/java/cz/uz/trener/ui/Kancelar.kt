package cz.uz.trener.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.uz.trener.R
import cz.uz.trener.domain.Hlasky
import cz.uz.trener.domain.Kancelar
import cz.uz.trener.domain.Predmet
import cz.uz.trener.domain.ZNAMEK_ZA_TEST
import cz.uz.trener.domain.Zvuk
import cz.uz.trener.domain.vyberHlasku
import kotlin.math.floor
import kotlin.math.sin

val LokalniHlasky = staticCompositionLocalOf { Hlasky() }

fun znamek(pocet: Int) = sklonuj(pocet, "známka", "známky", "známek")

private const val NEJDELSI_JMENO = 20

@Composable
fun KancelarObrazovka(
    kancelar: Kancelar?,
    jmeno: String,
    onJmeno: (String) -> Unit,
    onZpet: () -> Unit,
) {
    var pojmenovani by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        HorniLista(if (jmeno.isBlank()) "Kancelář" else "Kancelář, $jmeno", onZpet)
        if (kancelar == null) return@Column
        LazyColumn(contentPadding = odsazeni(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                SovaVKancelari(
                    kancelar.predmety,
                    Nalada.KLID,
                    popisSceny(kancelar),
                    Modifier.background(barvy.top, Tvary.karta).padding(12.dp),
                )
            }
            item {
                Karta {
                    Text(znamek(kancelar.znamek), style = Pisma.h2, color = barvy.ink)
                    val dalsi = kancelar.dalsi
                    if (dalsi == null) {
                        Text("Kancelář je kompletní.", style = Pisma.telo, color = barvy.ink)
                    } else {
                        val od = Predmet.entries.lastOrNull { it in kancelar.predmety }?.odZnamek ?: 0
                        PruhPokroku((kancelar.znamek - od).toFloat() / (dalsi.odZnamek - od))
                        Text(
                            "${dalsi.nazev} za ${sklonuj(dalsi.odZnamek - kancelar.znamek, "známku", "známky", "známek")}",
                            style = Pisma.telo,
                            color = barvy.ink,
                        )
                    }
                    Text(
                        "Známku dostaneš za ranní poštu a za vyřízený rest, " +
                            "$ZNAMEK_ZA_TEST známky za odevzdaný ostrý test.",
                        style = Pisma.male,
                        color = barvy.mute,
                    )
                    Tlacitko(
                        if (jmeno.isBlank()) "Pojmenovat sovu" else "Přejmenovat sovu",
                        { pojmenovani = true },
                        Modifier.fillMaxWidth(),
                        Druh.VEDLEJSI,
                    )
                }
            }
            items(Predmet.entries, key = { it.name }) { predmet ->
                val ma = predmet in kancelar.predmety
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp).semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (ma) Ikona(R.drawable.ic_spravne, barvy.ok, "Máš") else Spacer(Modifier.size(24.dp))
                    Text(
                        predmet.nazev,
                        Modifier.weight(1f),
                        style = Pisma.telo,
                        color = if (ma) barvy.ink else barvy.mute,
                    )
                    Text(znamek(predmet.odZnamek), style = Pisma.male, color = barvy.mute)
                }
            }
        }
    }
    if (pojmenovani) {
        var text by rememberSaveable { mutableStateOf(jmeno) }
        AlertDialog(
            onDismissRequest = { pojmenovani = false },
            title = { Text("Jak se sova jmenuje?") },
            text = {
                OutlinedTextField(
                    text,
                    { text = it.take(NEJDELSI_JMENO) },
                    label = { Text("Jméno sovy", style = Pisma.male) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton({
                    onJmeno(text.trim())
                    pojmenovani = false
                }) { Text("Uložit") }
            },
            dismissButton = { TextButton({ pojmenovani = false }) { Text("Zrušit") } },
        )
    }
}

fun popisSceny(kancelar: Kancelar): String =
    if (kancelar.predmety.isEmpty()) "Sova u prázdného stolu"
    else "Sova v kanceláři. Má tu: " + kancelar.predmety.joinToString { it.nazev.lowercase() }

/** Sova s hláškou na konci učení nebo testu. */
@Composable
fun SovaRekla(kancelar: Kancelar, nalada: Nalada, seminko: Long) {
    val hlasky = LokalniHlasky.current
    val hlaska = (if (nalada == Nalada.RADOST) hlasky.radost else hlasky.povzbuzeni).vyberHlasku(seminko)
    Column(
        Modifier.fillMaxWidth().background(barvy.top, Tvary.karta).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        hlaska?.let { Text(it, style = Pisma.h3, color = barvy.naTop) }
        SovaVKancelari(kancelar.predmety, nalada, popisSceny(kancelar))
    }
}

/** Stoh nevyřízených spisů. Víc než dvanáct už se neodliší, číslo je vždy vedle v textu. */
@Composable
fun StohSpisu(pocet: Int, modifier: Modifier = Modifier) {
    val okraj = barvy.mute
    val list = barvy.bg
    val stuha = barvy.red
    Canvas(modifier.size(64.dp, 72.dp)) {
        val vyska = 5.dp.toPx()
        repeat(pocet.coerceIn(0, 12)) { i ->
            // Každý spis leží trochu jinak, ale vždy stejně.
            val x = 6.dp.toPx() + (4 * sin(i * 2.4)).toFloat().dp.toPx()
            val y = size.height - (i + 1) * (vyska + 1.dp.toPx())
            val rozmer = Size(48.dp.toPx(), vyska)
            drawRoundRect(okraj, Offset(x, y), rozmer, CornerRadius(1.dp.toPx()))
            drawRect(list, Offset(x + 1.dp.toPx(), y + 1.dp.toPx()), Size(rozmer.width - 2.dp.toPx(), vyska - 2.dp.toPx()))
            drawRect(stuha, Offset(x + 34.dp.toPx(), y), Size(5.dp.toPx(), vyska))
        }
    }
}

private const val DELKA_SKARTACE_MS = 1_100

/** Orazítkované spisy zajedou do skartovačky a vypadnou jako proužky. Naráz jich ukáže nejvýš tři. */
@Composable
fun Skartovacka(pocet: Int, prave: Boolean) {
    val kusu = pocet.coerceIn(1, 3)
    val efekty = LokalniEfekty.current
    val zvuk = LokalniZvuk.current
    var hotovo by rememberSaveable { mutableStateOf(!prave) }
    val prubeh = remember { Animatable(if (hotovo || !efekty) kusu.toFloat() else 0f) }
    LaunchedEffect(Unit) {
        while (!hotovo && prubeh.value < kusu) {
            zvuk(Zvuk.SKARTOVACKA, 1f)
            prubeh.animateTo(
                floor(prubeh.value) + 1f,
                tween(DELKA_SKARTACE_MS, delayMillis = 250, easing = LinearEasing),
            )
        }
        hotovo = true
    }
    val stroj = barvy.mute
    val papir = if (barvy.bg == Color.White) Color.White else Color(0xFFE9F3F1)
    val linka = Color(0xFF9FB5B4)
    Canvas(
        Modifier.fillMaxWidth().height(150.dp)
            .semantics { contentDescription = "Skartovačka zpracovala vyřízené spisy" },
    ) {
        val stred = size.width / 2
        val listS = 64.dp.toPx()
        val listV = 66.dp.toPx()
        val sterbina = 74.dp.toPx()
        val telo = 26.dp.toPx()
        val t = prubeh.value
        val zlomek = t - floor(t)
        val vlevo = stred - listS / 2

        // Spis nad štěrbinou, na začátku už má otisk razítka.
        if (t < kusu) {
            clipRect(bottom = sterbina) {
                val y = sterbina - listV + zlomek * listV
                drawRect(papir, Offset(vlevo, y), Size(listS, listV))
                repeat(4) { i ->
                    drawRect(linka, Offset(vlevo + 8.dp.toPx(), y + (10 + i * 9).dp.toPx()), Size(listS * 0.6f, 2.dp.toPx()))
                }
                rotate(-12f, Offset(stred + 12.dp.toPx(), y + 46.dp.toPx())) {
                    drawCircle(
                        Color(0xFFC2301C),
                        10.dp.toPx(),
                        Offset(stred + 12.dp.toPx(), y + 46.dp.toPx()),
                        style = Stroke(3.dp.toPx()),
                    )
                }
            }
        }
        // Proužky pod strojem, po dojetí zůstanou ležet.
        val delka = (if (t >= kusu) 1f else zlomek) * 44.dp.toPx()
        clipRect(top = sterbina + telo) {
            val pruhu = 11
            repeat(pruhu) { i ->
                val x = vlevo + i * listS / pruhu
                val y = sterbina + telo + (if (t >= kusu) 6 * sin(i * 1.9) else 0.0).toFloat()
                drawRect(papir, Offset(x, y), Size(listS / pruhu - 2.dp.toPx(), delka))
                drawRect(linka, Offset(x, y), Size(1.dp.toPx(), delka))
            }
        }
        drawRoundRect(
            stroj,
            Offset(stred - 60.dp.toPx(), sterbina),
            Size(120.dp.toPx(), telo),
            CornerRadius(6.dp.toPx()),
        )
        drawCircle(Color(0xFF6FD6B6), 3.dp.toPx(), Offset(stred + 48.dp.toPx(), sterbina + telo / 2))
    }
}
