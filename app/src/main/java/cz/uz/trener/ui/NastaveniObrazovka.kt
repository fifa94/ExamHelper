package cz.uz.trener.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cz.uz.trener.BuildConfig
import cz.uz.trener.data.Predvolby
import cz.uz.trener.data.Vzhled
import cz.uz.trener.domain.Sada

private enum class Dialog { OSLOVENI, DATUM, JMENO_SOVY }

const val NAPOVEDA_OSLOVENI = "Tak, jak na tebe volají, třeba Jano nebo Kačko."

@Composable
fun NastaveniObrazovka(
    predvolby: Predvolby,
    sada: Sada?,
    dnes: Long,
    onUprav: ((Predvolby) -> Predvolby) -> Unit,
    onKontrola: () -> Unit,
    onHlaseni: () -> Unit,
    onLicence: () -> Unit,
) {
    var dialog by rememberSaveable { mutableStateOf<Dialog?>(null) }
    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        NadpisZalozky("Nastavení")
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Skupina("O tobě") {
                Radek("Oslovení", predvolby.osloveni.ifBlank { "Zatím žádné" }) { dialog = Dialog.OSLOVENI }
                Predel()
                Radek("Datum zkoušky", predvolby.denZkousky?.let(::denNaText) ?: "Zatím nevím") {
                    dialog = Dialog.DATUM
                }
            }
            Skupina("Sova") {
                Radek("Jméno", predvolby.jmenoSovy.ifBlank { "Zatím bezejmenná" }) { dialog = Dialog.JMENO_SOVY }
                Predel()
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Barva", style = Pisma.moznost, color = barvy.ink)
                    VyberSovy(predvolby.barvaSovy) { nova -> onUprav { it.copy(barvaSovy = nova) } }
                }
            }
            Skupina("Vzhled") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Volba(Vzhled.SYSTEM.nazev, predvolby.vzhled == Vzhled.SYSTEM, Modifier.fillMaxWidth()) {
                        onUprav { it.copy(vzhled = Vzhled.SYSTEM) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(Vzhled.SVETLY, Vzhled.TMAVY).forEach { vzhled ->
                            Volba(vzhled.nazev, predvolby.vzhled == vzhled, Modifier.weight(1f)) {
                                onUprav { it.copy(vzhled = vzhled) }
                            }
                        }
                    }
                }
            }
            Skupina("Oslavy") {
                Prepinac("Ohňostroje a vibrace", "Jiskry, razítka a poskakování", predvolby.efekty) { nove ->
                    onUprav { it.copy(efekty = nove) }
                }
                Predel()
                Prepinac("Zvuky", "Při ztlumeném telefonu mlčí vždy", predvolby.zvuky) { nove ->
                    onUprav { it.copy(zvuky = nove) }
                }
            }
            Skupina("Pomoc") {
                Radek("Kontrola odpovědí", "Ověření klíče přes ChatGPT", onClick = onKontrola)
                Predel()
                Radek("Nahlásit problém", "Když něco nefunguje", onClick = onHlaseni)
            }
            Skupina("O aplikaci") {
                if (sada != null) {
                    Radek(
                        "Sada otázek ${sada.verze}",
                        "${otazek(sada.otazky.size)}, klíč má ${sada.pouzitelne.size}, " +
                            "ověřeno ${sada.pouzitelne.count { it.overeno }}",
                    )
                    Predel()
                }
                Radek("Soukromí", "Všechno zůstává v telefonu, aplikace nemá přístup k internetu.")
                Predel()
                Radek("Písma a licence", "Alegreya a Alegreya Sans", onClick = onLicence)
                Predel()
                Radek("Verze", BuildConfig.VERSION_NAME)
            }
        }
    }
    val zavri = { dialog = null }
    when (dialog) {
        Dialog.OSLOVENI -> DialogJmena(
            "Jak ti mám říkat?",
            "Oslovení",
            predvolby.osloveni,
            NAPOVEDA_OSLOVENI,
            { nove -> onUprav { it.copy(osloveni = nove) } },
            zavri,
        )
        Dialog.JMENO_SOVY -> DialogJmena(
            "Jak se sova jmenuje?",
            "Jméno sovy",
            predvolby.jmenoSovy,
            onUloz = { nove -> onUprav { it.copy(jmenoSovy = nove) } },
            onZavri = zavri,
        )
        Dialog.DATUM -> DialogData(
            predvolby.denZkousky,
            dnes,
            { novy -> onUprav { it.copy(denZkousky = novy) } },
            zavri,
        )
        null -> Unit
    }
}

@Composable
fun LicenceObrazovka(onZpet: () -> Unit) {
    val assets = LocalContext.current.assets
    val texty = remember {
        listOf("Alegreya", "AlegreyaSans").map { pismo ->
            assets.open("$pismo-OFL.txt").bufferedReader().use { it.readText() }
        }
    }
    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        HorniLista("Písma a licence", onZpet)
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) { texty.forEach { Text(it, style = Pisma.male, color = barvy.ink) } }
    }
}

@Preview(heightDp = 1300)
@Composable
private fun UkazkaNastaveni() = TemaTrener(tmavy = false) {
    NastaveniObrazovka(Predvolby(osloveni = "Jano", denZkousky = 20_900), null, 20_800, {}, {}, {}, {})
}
