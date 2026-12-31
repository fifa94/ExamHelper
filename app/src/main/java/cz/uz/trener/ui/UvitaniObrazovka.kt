package cz.uz.trener.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cz.uz.trener.data.BarvaSovy
import cz.uz.trener.data.Predvolby

private const val KROKU = 3

/** První spuštění. Všechno jde přeskočit a později změnit v nastavení. */
@Composable
fun UvitaniObrazovka(dnes: Long, onHotovo: ((Predvolby) -> Predvolby) -> Unit) {
    var krok by rememberSaveable { mutableIntStateOf(0) }
    var osloveni by rememberSaveable { mutableStateOf("") }
    var jmenoSovy by rememberSaveable { mutableStateOf("") }
    var barva by rememberSaveable { mutableStateOf(BarvaSovy.HNEDA) }
    var den by rememberSaveable { mutableStateOf<Long?>(null) }
    var kalendar by rememberSaveable { mutableStateOf(false) }
    BackHandler(krok > 0) { krok-- }

    Column(Modifier.fillMaxSize().background(barvy.bg).imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().background(barvy.top).statusBarsPadding().padding(20.dp)) {
                CompositionLocalProvider(LokalniBarvaSovy provides barva) {
                    SovaVKancelari(
                        emptySet(),
                        if (krok == KROKU - 1) Nalada.RADOST else Nalada.KLID,
                        "Sova úřednice s razítkem",
                    )
                }
            }
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    listOf("Ahoj, tady sova", "Pojmenuj si mě", "Kdy to vypukne?")[krok],
                    Modifier.semantics { heading() },
                    style = Pisma.h1,
                    color = barvy.ink,
                )
                when (krok) {
                    0 -> {
                        Text(
                            "Připravím tě na úřednickou zkoušku. Stačí pár minut denně a já ohlídám, co ti ještě nejde.",
                            style = Pisma.telo,
                            color = barvy.ink,
                        )
                        PoleJmena(osloveni, "Jak ti mám říkat?", NAPOVEDA_OSLOVENI) { osloveni = it }
                    }
                    1 -> {
                        PoleJmena(jmenoSovy, "Jméno sovy", null) { jmenoSovy = it }
                        VyberSovy(barva) { barva = it }
                    }
                    else -> {
                        Text(
                            "Když znáš datum zkoušky, budu ti odpočítávat dny.",
                            style = Pisma.telo,
                            color = barvy.ink,
                        )
                        Skupina("Zkouška") {
                            Radek("Datum", den?.let(::denNaText) ?: "Zatím nevím") { kalendar = true }
                        }
                    }
                }
            }
        }
        SpodniLista {
            Kroky(krok)
            Tlacitko(
                if (krok < KROKU - 1) "Pokračovat" else "Jdeme na to",
                {
                    if (krok < KROKU - 1) {
                        krok++
                    } else {
                        onHotovo {
                            it.copy(
                                uvitana = true,
                                osloveni = osloveni.trim(),
                                jmenoSovy = jmenoSovy.trim(),
                                barvaSovy = barva,
                                denZkousky = den,
                            )
                        }
                    }
                },
                Modifier.fillMaxWidth(),
            )
        }
    }
    if (kalendar) DialogData(den, dnes, { den = it }, { kalendar = false })
}

@Composable
private fun Kroky(krok: Int) {
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Krok ${krok + 1} z $KROKU" },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        repeat(KROKU) {
            Box(
                Modifier.size(if (it == krok) 24.dp else 8.dp, 8.dp).clip(CircleShape)
                    .background(if (it == krok) barvy.zvyrazneni else barvy.line),
            )
        }
    }
}

@Preview
@Composable
private fun UkazkaUvitani() = TemaTrener(tmavy = false) { UvitaniObrazovka(20_800) {} }
