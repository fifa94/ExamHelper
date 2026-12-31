package cz.uz.trener.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cz.uz.trener.BuildConfig
import cz.uz.trener.domain.HRANICE_SLOZENI
import cz.uz.trener.domain.Kariera
import cz.uz.trener.domain.POCET_V_TESTU
import cz.uz.trener.domain.StavOtazky

@Composable
fun UvodObrazovka(
    stav: StavUvodu,
    onUceni: () -> Unit,
    onTest: () -> Unit,
    onPokracujUceni: (Long) -> Unit,
    onPokracujTest: (Long) -> Unit,
    onPrehled: () -> Unit,
    onOdznaky: () -> Unit,
    onEfekty: (Boolean) -> Unit,
) {
    val pripraveno = stav as? StavUvodu.Pripraveno
    Column(
        Modifier.fillMaxSize().background(barvy.bg).verticalScroll(rememberScrollState()).navigationBarsPadding(),
    ) {
        Column(
            Modifier.fillMaxWidth().background(barvy.top).statusBarsPadding().padding(20.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Úřednická zkouška", Modifier.semantics { heading() }, style = Pisma.h1, color = barvy.naTop)
            Text(uvodniText(stav), style = Pisma.telo, color = barvy.naTopMute)
            Tlacitko(
                "Učit se",
                onUceni,
                Modifier.fillMaxWidth(),
                Druh.NA_TOP_HLAVNI,
                zapnute = pripraveno?.jdeUcit == true,
            )
            Tlacitko(
                "Ostrý test",
                onTest,
                Modifier.fillMaxWidth(),
                Druh.NA_TOP_VEDLEJSI,
                // Běžící test má vlastní kartu, druhý vedle něj vzniknout nesmí.
                zapnute = pripraveno?.jdeTest == true && pripraveno.bezici == null,
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (BuildConfig.ZKUSEBNI_SADA) {
                Karta(barva = barvy.soft) {
                    Text("Zkušební verze se smyšlenými otázkami.", style = Pisma.telo, color = barvy.ink)
                }
            }
            when (stav) {
                StavUvodu.Nacita -> Unit
                is StavUvodu.Chyba -> Karta(barva = barvy.soft) {
                    Text("Otázky se nepodařilo načíst", style = Pisma.h3, color = barvy.red)
                    stav.duvody.take(5).forEach { Text(it, style = Pisma.telo, color = barvy.ink) }
                }
                is StavUvodu.Pripraveno -> Obsah(stav, onPokracujUceni, onPokracujTest, onOdznaky)
            }
            Tlacitko("Výsledky testů a okruhů", onPrehled, Modifier.fillMaxWidth(), Druh.VEDLEJSI)
            val efekty = LokalniEfekty.current
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(efekty, role = Role.Switch, onValueChange = onEfekty)
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Ohňostroje a vibrace", Modifier.weight(1f), style = Pisma.telo, color = barvy.ink)
                Switch(checked = efekty, onCheckedChange = null)
            }
        }
    }
}

private fun uvodniText(stav: StavUvodu): String = when (stav) {
    StavUvodu.Nacita -> "Načítám otázky…"
    is StavUvodu.Chyba -> "Teď se učit nedá."
    is StavUvodu.Pripraveno -> when {
        !stav.jdeUcit -> "Otázky jsou připravené, chybí k nim správné odpovědi."
        else -> "V testu je $POCET_V_TESTU otázek na 30 minut. Složeno je od $HRANICE_SLOZENI správných."
    }
}

@Composable
private fun Obsah(
    stav: StavUvodu.Pripraveno,
    onPokracujUceni: (Long) -> Unit,
    onPokracujTest: (Long) -> Unit,
    onOdznaky: () -> Unit,
) {
    stav.bezici?.let { test ->
        Karta(barva = barvy.soft) {
            Text("Ostrý test běží", style = Pisma.h3, color = barvy.ink)
            Text("Zbývá ${casNaText(test.zbyvaMs)}", style = Pisma.cas, color = barvy.ink)
            Tlacitko("Pokračovat v testu", { onPokracujTest(test.sezeniId) }, Modifier.fillMaxWidth())
        }
    }
    stav.rozdelaneUceni?.let { id ->
        Karta {
            Text("Máš rozdělané učení", style = Pisma.h3, color = barvy.ink)
            Tlacitko("Pokračovat v učení", { onPokracujUceni(id) }, Modifier.fillMaxWidth())
        }
    }
    val bezKlice = stav.otazekVSade - stav.sKlicem
    if (bezKlice > 0) {
        Karta(barva = barvy.soft) {
            Text("Klíč není úplný", style = Pisma.h3, color = barvy.ink)
            Text(
                "Správná odpověď je zatím u ${stav.sKlicem} z ${stav.otazekVSade} otázek. " +
                    "Ostatní se do učení ani do testu nezařadí." +
                    if (stav.jdeTest) "" else " Ostrý test jich potřebuje aspoň $POCET_V_TESTU.",
                style = Pisma.telo,
                color = barvy.ink,
            )
        }
    }
    if (stav.jdeUcit) {
        KartaKariery(stav.kariera, onOdznaky)
        Karta {
            Text("Jak na tom jsi", Modifier.semantics { heading() }, style = Pisma.h3, color = barvy.ink)
            PocetRadek("Umíš", stav.pocty[StavOtazky.UMIM])
            PocetRadek("Nejistých", stav.pocty[StavOtazky.NEJISTA])
            PocetRadek("Chybných", stav.pocty[StavOtazky.CHYBA])
            PocetRadek("Ještě neviděných", stav.pocty[StavOtazky.NEVIDENA])
        }
    }
}

@Composable
private fun PocetRadek(nazev: String, pocet: Int?) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(nazev, Modifier.weight(1f), style = Pisma.telo, color = barvy.ink)
        Text("${pocet ?: 0}", style = Pisma.cas, color = barvy.ink)
    }
}

@Preview
@Composable
private fun UkazkaUvodu() = TemaTrener(tmavy = false) {
    UvodObrazovka(
        StavUvodu.Pripraveno(300, mapOf(StavOtazky.UMIM to 120, StavOtazky.CHYBA to 14, StavOtazky.NEVIDENA to 166), Kariera(emptyList()), 1, BeziciTest(2, 754_000)),
        {}, {}, {}, {}, {}, {}, {},
    )
}

@Preview
@Composable
private fun UkazkaUvoduBezKlice() = TemaTrener(tmavy = true) {
    UvodObrazovka(StavUvodu.Pripraveno(300, emptyMap(), Kariera(emptyList())), {}, {}, {}, {}, {}, {}, {})
}
