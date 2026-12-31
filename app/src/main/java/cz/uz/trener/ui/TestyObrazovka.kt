package cz.uz.trener.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.uz.trener.R
import cz.uz.trener.domain.HRANICE_SLOZENI
import cz.uz.trener.domain.POCET_V_TESTU
import cz.uz.trener.domain.StavOtazky
import cz.uz.trener.domain.VYCHOZI_DAVKA
import cz.uz.trener.domain.Zamereni

/** Rozcestník: cvičný test, nebo ostrý test. */
@Composable
fun TestyObrazovka(
    stav: StavUvodu,
    onCvicny: () -> Unit,
    onOstry: () -> Unit,
    onPokracuj: (Long) -> Unit,
) {
    val pripraveno = stav as? StavUvodu.Pripraveno
    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        NadpisZalozky("Testy")
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (pripraveno != null) {
                pripraveno.bezici?.let { KartaBezicihoTestu(it, onPokracuj) }
                KartaKlice(pripraveno)
            }
            KartaTestu(
                "Cvičný test",
                listOf(
                    R.drawable.ic_nastaveni to "Vybereš si okruhy a počet otázek",
                    R.drawable.ic_spravne to "Správnou odpověď vidíš hned",
                    R.drawable.ic_hodiny to "Bez časového limitu",
                ),
            ) {
                Tlacitko(
                    "Sestavit cvičný test",
                    onCvicny,
                    Modifier.fillMaxWidth(),
                    zapnute = pripraveno?.jdeUcit == true,
                )
            }
            KartaTestu(
                "Ostrý test",
                listOf(
                    R.drawable.ic_testy to "$POCET_V_TESTU otázek ze všech okruhů jako u zkoušky",
                    R.drawable.ic_hodiny to "Limit 30 minut",
                    R.drawable.ic_spravne to "Složeno od $HRANICE_SLOZENI správných, výsledek až na konci",
                ),
            ) {
                Tlacitko(
                    "Připravit ostrý test",
                    onOstry,
                    Modifier.fillMaxWidth(),
                    // Běžící test má vlastní kartu, druhý vedle něj vzniknout nesmí.
                    zapnute = pripraveno?.jdeTest == true && pripraveno.bezici == null,
                )
            }
        }
    }
}

@Composable
private fun KartaTestu(nazev: String, vlastnosti: List<Pair<Int, String>>, tlacitko: @Composable () -> Unit) {
    Karta {
        Text(nazev, Modifier.semantics { heading() }, style = Pisma.h2, color = barvy.ink)
        vlastnosti.forEach { (ikona, text) -> Vlastnost(ikona, text) }
        tlacitko()
    }
}

@Composable
private fun Vlastnost(@DrawableRes ikona: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Ikona(ikona, barvy.zvyrazneni)
        Text(text, Modifier.weight(1f), style = Pisma.telo, color = barvy.ink)
    }
}

@Composable
fun KartaBezicihoTestu(test: BeziciTest, onPokracuj: (Long) -> Unit) {
    Karta(barva = barvy.soft) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Ikona(R.drawable.ic_hodiny, barvy.red)
            Text("Ostrý test běží", Modifier.weight(1f), style = Pisma.h3, color = barvy.ink)
            Text(casNaText(test.zbyvaMs), style = Pisma.cas, color = barvy.ink)
        }
        Tlacitko("Pokračovat v testu", { onPokracuj(test.sezeniId) }, Modifier.fillMaxWidth())
    }
}

/** Upozorní, že u některých otázek chybí správná odpověď. */
@Composable
fun KartaKlice(stav: StavUvodu.Pripraveno) {
    if (stav.sKlicem == stav.otazekVSade) return
    Karta(barva = barvy.soft) {
        Text("Klíč není úplný", style = Pisma.h3, color = barvy.ink)
        Text(
            "Správná odpověď je zatím u ${stav.sKlicem} z ${stav.otazekVSade} otázek. " +
                "Ostatní se do testů nezařadí." +
                if (stav.jdeTest) "" else " Ostrý test jich potřebuje aspoň $POCET_V_TESTU.",
            style = Pisma.telo,
            color = barvy.ink,
        )
    }
}

private val POCTY = listOf(10, VYCHOZI_DAVKA, 30)

@Composable
fun CvicnyObrazovka(
    stav: StavUvodu,
    onZacni: (okruhy: Set<Int>, zamereni: Zamereni, pocet: Int) -> Unit,
    onZpet: () -> Unit,
) {
    // Ukládají se vyřazené okruhy, na začátku jsou tedy vybrané všechny.
    var vyrazene by rememberSaveable { mutableStateOf(listOf<Int>()) }
    var zamereni by rememberSaveable { mutableStateOf(Zamereni.SMISENE) }
    var pocet by rememberSaveable { mutableIntStateOf(VYCHOZI_DAVKA) }

    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        HorniLista("Cvičný test", onZpet)
        if (stav !is StavUvodu.Pripraveno) return@Column
        val vybrane = stav.okruhy.map { it.id }.filter { it !in vyrazene }.toSet()
        val kDispozici = stav.okruhy.filter { it.id in vybrane }
            .sumOf { okruh -> zamereni.stavy.sumOf { okruh.pocty[it] ?: 0 } }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Skupina("Okruhy") {
                stav.okruhy.forEachIndexed { i, okruh ->
                    if (i > 0) Predel()
                    Zaskrtavaci(
                        okruh.nazev,
                        "Umíš ${okruh.pocty[StavOtazky.UMIM] ?: 0} z ${okruh.pocty.values.sum()}",
                        okruh.id in vybrane,
                    ) { zapnuto -> vyrazene = if (zapnuto) vyrazene - okruh.id else vyrazene + okruh.id }
                }
            }
            Skupina("Co procvičit") {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Volba("Mix", zamereni == Zamereni.SMISENE, Modifier.weight(1f)) { zamereni = Zamereni.SMISENE }
                    Volba("Chyby", zamereni == Zamereni.CHYBY, Modifier.weight(1f)) { zamereni = Zamereni.CHYBY }
                    Volba("Nové", zamereni == Zamereni.NOVE, Modifier.weight(1f)) { zamereni = Zamereni.NOVE }
                }
            }
            Skupina("Počet otázek") {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    POCTY.forEach { n -> Volba("$n", pocet == n, Modifier.weight(1f)) { pocet = n } }
                }
            }
        }
        SpodniLista {
            val skutecne = minOf(pocet, kDispozici)
            when {
                vybrane.isEmpty() -> Text("Vyber aspoň jeden okruh.", style = Pisma.telo, color = barvy.ink)
                kDispozici == 0 ->
                    Text("Takové otázky tu teď nejsou, zkus Mix.", style = Pisma.telo, color = barvy.ink)
                kDispozici < pocet ->
                    Text("K dispozici: ${otazek(kDispozici)}.", style = Pisma.telo, color = barvy.mute)
            }
            Tlacitko(
                if (skutecne == 0) "Začít" else "Začít, ${otazek(skutecne)}",
                { onZacni(vybrane, zamereni, pocet) },
                Modifier.fillMaxWidth(),
                zapnute = skutecne > 0,
            )
        }
    }
}

/** Pravidla před ostrým testem. Čas začne běžet až tlačítkem. */
@Composable
fun PredTestemObrazovka(onSpustit: () -> Unit, onZpet: () -> Unit) {
    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        HorniLista("Ostrý test", onZpet)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().background(barvy.top, Tvary.karta).padding(vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Cislo("$POCET_V_TESTU", "otázek")
                Cislo("30", "minut")
                Cislo("$HRANICE_SLOZENI", "na složení")
            }
            Text("Než začneš", Modifier.semantics { heading() }, style = Pisma.h2, color = barvy.ink)
            Vlastnost(R.drawable.ic_testy, "Mezi otázkami se můžeš vracet a odpovědi měnit.")
            Vlastnost(R.drawable.ic_vlajka, "Nejistou otázku si označ praporkem a vrať se k ní.")
            Vlastnost(R.drawable.ic_hodiny, "Čas běží, i když aplikaci zavřeš. Po 30 minutách se test odevzdá sám.")
            Vlastnost(R.drawable.ic_spravne, "Co bylo správně, uvidíš až po odevzdání.")
        }
        SpodniLista { Tlacitko("Spustit test", onSpustit, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun Cislo(cislo: String, popis: String) {
    Column(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(cislo, style = Pisma.h1, color = barvy.naTop)
        Text(popis, style = Pisma.male, color = barvy.naTopMute)
    }
}
