package cz.uz.trener.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cz.uz.trener.R

private const val NEJDELSI_POPIS = 2_000
private const val NEJDELSI_UKAZKA = 5_000

/** Popis od uživatelky patří na začátek, ať se nehledá pod výpisy. */
fun hlaseniSPopisem(popis: String, udaje: String) =
    "== Co se stalo ==\n${popis.trim().ifEmpty { "Bez popisu" }}\n\n$udaje"

/** Celý výpis může mít přes sto tisíc znaků, na ten je obrazovka zbytečně pomalá. */
private fun ukazka(udaje: String) =
    if (udaje.length <= NEJDELSI_UKAZKA) udaje else udaje.take(NEJDELSI_UKAZKA) + "\n… a další výpisy stejného druhu."

/** [onZnovu] je jen v nouzovém režimu, kdy aplikace padá hned po spuštění. */
@Composable
fun HlaseniObrazovka(
    sestav: suspend () -> String,
    onPoslat: (String) -> Unit,
    onZpet: (() -> Unit)? = null,
    onZnovu: (() -> Unit)? = null,
) {
    val udaje by produceState<String?>(null) { value = sestav() }
    var popis by rememberSaveable { mutableStateOf("") }
    var ukazat by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(barvy.bg).imePadding()) {
        if (onZpet != null) HorniLista("Nahlásit problém", onZpet) else NadpisZalozky("Něco se rozbilo")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                if (onZnovu != null) {
                    "Aplikace minule spadla hned po spuštění. Pošli Filipovi hlášení a zkus ji pustit znovu. " +
                        "Aplikaci neodinstalovávej, zmizel by tvůj pokrok."
                } else {
                    "Napiš, co jsi dělala a co se stalo. Technické údaje přiloží aplikace sama."
                },
                style = Pisma.telo,
                color = barvy.ink,
            )
            OutlinedTextField(
                popis,
                { popis = it.take(NEJDELSI_POPIS) },
                Modifier.fillMaxWidth(),
                textStyle = Pisma.telo,
                label = { Text("Co se stalo?", style = Pisma.male) },
                minLines = 4,
            )
            Text(
                "Pomůže i snímek obrazovky, přidej ho ke zprávě. Nic se neposílá samo, příjemce vybereš v dalším kroku.",
                style = Pisma.male,
                color = barvy.mute,
            )
            Tlacitko(
                if (ukazat) "Skrýt technické údaje" else "Ukázat, co se pošle",
                { ukazat = !ukazat },
                Modifier.fillMaxWidth(),
                Druh.VEDLEJSI,
            )
            if (ukazat) Karta { Text(udaje?.let(::ukazka) ?: "Sbírám údaje…", style = Pisma.male, color = barvy.ink) }
        }
        SpodniLista {
            Tlacitko(
                "Poslat Filipovi",
                { udaje?.let { onPoslat(hlaseniSPopisem(popis, it)) } },
                Modifier.fillMaxWidth(),
                zapnute = udaje != null,
            )
            if (onZnovu != null) Tlacitko("Zkusit spustit znovu", onZnovu, Modifier.fillMaxWidth(), Druh.VEDLEJSI)
        }
    }
}

@Composable
fun KartaPadu(onNahlasit: () -> Unit, onZahodit: () -> Unit) {
    Karta(barva = barvy.soft) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Ikona(R.drawable.ic_vlajka, barvy.red)
            Text("Aplikace minule spadla", Modifier.semantics { heading() }, style = Pisma.h3, color = barvy.ink)
        }
        Text("Pošli Filipovi hlášení, ať to může opravit.", style = Pisma.telo, color = barvy.ink)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tlacitko("Zahodit", onZahodit, Modifier.weight(1f), Druh.VEDLEJSI)
            Tlacitko("Nahlásit", onNahlasit, Modifier.weight(1f))
        }
    }
}

@Preview
@Composable
private fun UkazkaHlaseni() = TemaTrener(tmavy = false) { HlaseniObrazovka({ "" }, {}, {}) }

@Preview
@Composable
private fun UkazkaNouze() = TemaTrener(tmavy = true) { HlaseniObrazovka({ "" }, {}, onZnovu = {}) }
