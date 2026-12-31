package cz.uz.trener.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cz.uz.trener.R
import cz.uz.trener.domain.HRANICE_SLOZENI
import cz.uz.trener.domain.Kariera
import cz.uz.trener.domain.Odmena
import cz.uz.trener.domain.Odznak
import cz.uz.trener.domain.POCET_V_TESTU

@Composable
fun OdznakyObrazovka(kariera: Kariera?, onZpet: () -> Unit) {
    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        HorniLista("Odznaky", onZpet)
        if (kariera == null) return@Column
        LazyColumn(contentPadding = odsazeni(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { KartaKariery(kariera) }
            val ziskane = kariera.odznaky.filter { it.ziskany }
            if (ziskane.isNotEmpty()) {
                item { Text("Získané", Modifier.semantics { heading() }, style = Pisma.h2, color = barvy.ink) }
                items(ziskane, key = { it.id }) { RadekOdznaku(it) }
            }
            if (kariera.nejblizsi.isNotEmpty()) {
                item { Text("Na cestě", Modifier.semantics { heading() }, style = Pisma.h2, color = barvy.ink) }
                items(kariera.nejblizsi, key = { it.id }) { RadekOdznaku(it) }
            }
        }
    }
}

/** Hodnost, cesta k další a odznak, který je nejblíž. */
@Composable
fun KartaKariery(kariera: Kariera, onOdznaky: (() -> Unit)? = null) {
    Karta {
        Text("Tvoje hodnost", style = Pisma.male, color = barvy.mute)
        Text(kariera.hodnost.nazev, style = Pisma.h2, color = barvy.ink)
        val dalsi = kariera.dalsiHodnost
        if (dalsi == null) {
            Text("Výš už to v úřadě nejde.", style = Pisma.telo, color = barvy.ink)
        } else {
            val od = kariera.hodnost.odOdznaku
            PruhPokroku((kariera.ziskanych - od).toFloat() / (dalsi.odOdznaku - od))
            val chybi = sklonuj(dalsi.odOdznaku - kariera.ziskanych, "odznak", "odznaky", "odznaků")
            Text("${dalsi.nazev} za $chybi", style = Pisma.telo, color = barvy.ink)
        }
        if (onOdznaky != null) {
            kariera.nejblizsi.firstOrNull()?.let {
                Text("Nejblíž: ${it.popis}", style = Pisma.telo, color = barvy.ink)
            }
            Tlacitko(
                "Odznaky (${kariera.ziskanych} z ${kariera.odznaky.size})",
                onOdznaky,
                Modifier.fillMaxWidth(),
                Druh.VEDLEJSI,
            )
        }
    }
}

@Composable
private fun RadekOdznaku(odznak: Odznak) {
    Karta(Modifier.semantics(mergeDescendants = true) {}) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Razitko(odznak.ziskany)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(odznak.nazev, style = Pisma.teloSilne, color = barvy.ink)
                Text(odznak.popis, style = Pisma.male, color = barvy.mute)
                if (!odznak.ziskany && odznak.cil > 1) {
                    PruhPokroku(odznak.hotovo.toFloat() / odznak.cil)
                    Text("${odznak.hotovo} z ${odznak.cil}", style = Pisma.male, color = barvy.ink)
                }
            }
        }
    }
}

/** Otisk razítka, u nezískaného odznaku jen prázdné místo na něj. */
@Composable
private fun Razitko(ziskany: Boolean) {
    val barva = if (ziskany) barvy.red else barvy.line
    Box(
        Modifier.size(48.dp).rotate(-10f).border(3.dp, barva, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (ziskany) {
            Box(
                Modifier.size(38.dp).border(1.dp, barva, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Ikona(R.drawable.ic_spravne, barva, "Získaný") }
        }
    }
}

/** Všechno, co přineslo jedno učení nebo test: resty, povýšení, známky, vybavení a odznaky. */
@Composable
fun NovaOdmena(odmena: Odmena, prave: Boolean) {
    if (odmena.prazdna) return
    if (odmena.vyrizenychRestu > 0) {
        Karta {
            Text(
                "Vyřízeno: ${sklonuj(odmena.vyrizenychRestu, "rest", "resty", "restů")}",
                Modifier.semantics { heading() },
                style = Pisma.h3,
                color = barvy.ink,
            )
            Skartovacka(odmena.vyrizenychRestu, prave)
        }
    }
    if (odmena == Odmena(vyrizenychRestu = odmena.vyrizenychRestu)) return
    Karta(barva = barvy.soft) {
        odmena.povyseni?.let {
            Text("Povýšení!", Modifier.semantics { heading() }, style = Pisma.h2, color = barvy.red)
            Text("Tvoje nová hodnost: ${it.nazev}", style = Pisma.teloSilne, color = barvy.ink)
        }
        if (odmena.znamek > 0) {
            Text("+${znamek(odmena.znamek)} do kanceláře", style = Pisma.teloSilne, color = barvy.ink)
        }
        odmena.predmety.forEach {
            Text("Nové v kanceláři: ${it.nazev.lowercase()}", style = Pisma.teloSilne, color = barvy.ink)
        }
        if (odmena.razitek > 0) {
            Text(
                "Na resty přibylo ${sklonuj(odmena.razitek, "razítko", "razítka", "razítek")}.",
                style = Pisma.telo,
                color = barvy.ink,
            )
        }
        if (odmena.odznaky.isNotEmpty()) {
            Text(
                if (odmena.odznaky.size == 1) "Nový odznak" else "Nové odznaky",
                Modifier.semantics { heading() },
                style = Pisma.h3,
                color = barvy.ink,
            )
        }
        odmena.odznaky.forEachIndexed { i, odznak ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Dopad(prave, zpozdeniMs = 500 + i * 300) { Razitko(ziskany = true) }
                Text(odznak.nazev, style = Pisma.teloSilne, color = barvy.ink)
            }
        }
    }
}

private const val TESTU_V_GRAFU = 10

/** Body z posledních testů proti hranici složení. Přesná čísla jsou v seznamu pod grafem. */
@Composable
fun GrafTestu(testyOdNejnovejsiho: List<HotovyTest>) {
    val body = testyOdNejnovejsiho.take(TESTU_V_GRAFU).reversed().map { it.vysledek.spravne }
    val b = barvy
    val meric = rememberTextMeasurer()
    val popis = "Body v posledních testech od nejstaršího: ${body.joinToString()}. Hranice je $HRANICE_SLOZENI."

    Karta {
        Text("Body v posledních testech", Modifier.semantics { heading() }, style = Pisma.h3, color = b.ink)
        Canvas(Modifier.fillMaxWidth().height(170.dp).semantics { contentDescription = popis }) {
            val nahore = 26.dp.toPx()
            val vyska = size.height - nahore
            fun y(hodnota: Int) = size.height - vyska * hodnota / POCET_V_TESTU

            // Popisek hranice má vlastní pruh vpravo, aby se nekryl se sloupci.
            val popisek = meric.measure("$HRANICE_SLOZENI", Pisma.male.copy(color = b.mute))
            val sirkaPlochy = size.width - popisek.size.width - 8.dp.toPx()
            val krok = sirkaPlochy / TESTU_V_GRAFU
            val sirka = minOf(krok - 2.dp.toPx(), 20.dp.toPx())
            val roh = CornerRadius(4.dp.toPx())

            body.forEachIndexed { i, bodu ->
                val vlevo = i * krok + (krok - sirka) / 2
                val sloupec = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = vlevo,
                            top = minOf(y(bodu), size.height - 2.dp.toPx()),
                            right = vlevo + sirka,
                            bottom = size.height,
                            topLeftCornerRadius = roh,
                            topRightCornerRadius = roh,
                        ),
                    )
                }
                drawPath(sloupec, if (bodu >= HRANICE_SLOZENI) b.ok else b.mute)
                if (i == body.lastIndex) {
                    val cislo = meric.measure("$bodu", Pisma.teloSilne.copy(color = b.ink))
                    drawText(
                        cislo,
                        topLeft = Offset(vlevo + (sirka - cislo.size.width) / 2, y(bodu) - cislo.size.height),
                    )
                }
            }
            val hranice = y(HRANICE_SLOZENI)
            drawRect(b.ink, Offset(0f, hranice), Size(sirkaPlochy, 1.dp.toPx()))
            drawText(popisek, topLeft = Offset(size.width - popisek.size.width, hranice - popisek.size.height / 2))
            drawRect(b.line, Offset(0f, size.height - 1.dp.toPx()), Size(sirkaPlochy, 1.dp.toPx()))
        }
        Text("Čára je hranice složení, vpravo je nejnovější test.", style = Pisma.male, color = b.mute)
    }
}

@Preview
@Composable
private fun UkazkaOdznaku() = TemaTrener(tmavy = false) {
    OdznakyObrazovka(
        Kariera(
            listOf(
                Odznak("a", "První razítko", "Dokonči první ostrý test, na výsledku nezáleží.", 1, 1),
                Odznak("b", "Pět spisů", "Dokonči 5 ostrých testů.", 3, 5),
            ),
        ),
    ) {}
}
