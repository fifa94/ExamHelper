package cz.uz.trener.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cz.uz.trener.R
import cz.uz.trener.domain.poradiMoznosti

/** Do odevzdání tu nesmí být nic, z čeho by šlo poznat správnou odpověď. */
@Composable
fun TestObrazovka(
    stav: StavTestu,
    onVyber: (Int) -> Unit,
    onJdiNa: (Int) -> Unit,
    onOznac: () -> Unit,
    onOdevzdej: () -> Unit,
    onZpet: () -> Unit,
) {
    var prehled by rememberSaveable { mutableStateOf(false) }
    var potvrzeni by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        val bezi = stav as? StavTestu.Bezi
        HorniLista("Ostrý test", onZpet) {
            if (bezi != null) {
                val cas = casNaText(bezi.zbyvaMs)
                Text(
                    cas,
                    Modifier.padding(end = 12.dp).semantics { contentDescription = "Zbývá $cas" },
                    style = Pisma.cas,
                    color = barvy.naTop,
                )
            }
        }
        if (bezi == null) return@Column

        if (prehled) {
            PrehledOtazek(
                bezi,
                Modifier.weight(1f),
                onOtazka = {
                    onJdiNa(it)
                    prehled = false
                },
            )
            SpodniLista {
                Tlacitko("Odevzdat test", { potvrzeni = true }, Modifier.fillMaxWidth())
                Tlacitko("Zpět k otázce", { prehled = false }, Modifier.fillMaxWidth(), Druh.VEDLEJSI)
            }
        } else {
            OtazkaTestu(bezi, Modifier.weight(1f), onVyber, onOznac)
            SpodniLista {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tlacitko(
                        "Předchozí",
                        { onJdiNa(bezi.pozice - 1) },
                        Modifier.weight(1f),
                        Druh.VEDLEJSI,
                        zapnute = bezi.pozice > 0,
                    )
                    if (bezi.pozice < bezi.otazky.lastIndex) {
                        Tlacitko("Další", { onJdiNa(bezi.pozice + 1) }, Modifier.weight(1f))
                    } else {
                        Tlacitko("Dokončit", { prehled = true }, Modifier.weight(1f))
                    }
                }
                Tlacitko(
                    "Přehled otázek (${bezi.odpovedi.size} z ${bezi.otazky.size})",
                    { prehled = true },
                    Modifier.fillMaxWidth(),
                    Druh.VEDLEJSI,
                )
            }
        }

        if (potvrzeni) {
            PotvrzeniOdevzdani(
                stav = bezi,
                onAno = {
                    potvrzeni = false
                    onOdevzdej()
                },
                onNe = { potvrzeni = false },
            )
        }
    }
}

@Composable
private fun OtazkaTestu(
    stav: StavTestu.Bezi,
    modifier: Modifier,
    onVyber: (Int) -> Unit,
    onOznac: () -> Unit,
) = key(stav.pozice) {
    val otazka = stav.otazka
    val oznacena = otazka.id in stav.oznacene
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Otázka ${stav.pozice + 1} z ${stav.otazky.size}", style = Pisma.teloSilne, color = barvy.mute)
        ZneniOtazky(otazka)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            poradiMoznosti(stav.sezeniId, stav.pozice).forEach { moznost ->
                Moznost(
                    text = otazka.odpovedi[moznost],
                    stav = if (stav.odpovedi[otazka.id] == moznost) StavMoznosti.VYBRANA else StavMoznosti.VOLNA,
                    onClick = { onVyber(moznost) },
                )
            }
        }
        Row(
            Modifier
                .clip(Tvary.tlacitko)
                .clickable(role = Role.Checkbox, onClick = onOznac)
                .padding(horizontal = 4.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Ikona(if (oznacena) R.drawable.ic_vlajka_plna else R.drawable.ic_vlajka, barvy.red)
            Text(
                if (oznacena) "Označeno k pozdější kontrole" else "Označit k pozdější kontrole",
                style = Pisma.telo,
                color = barvy.ink,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrehledOtazek(stav: StavTestu.Bezi, modifier: Modifier, onOtazka: (Int) -> Unit) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Přehled otázek", style = Pisma.h2, color = barvy.ink)
        Text(
            "Vyplněné políčko má odpověď, praporek znamená označenou otázku.",
            style = Pisma.telo,
            color = barvy.mute,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            stav.otazky.forEachIndexed { index, otazka ->
                Policko(
                    cislo = index + 1,
                    zodpovezena = otazka.id in stav.odpovedi,
                    oznacena = otazka.id in stav.oznacene,
                    onClick = { onOtazka(index) },
                )
            }
        }
    }
}

@Composable
private fun Policko(cislo: Int, zodpovezena: Boolean, oznacena: Boolean, onClick: () -> Unit) {
    val popis = buildString {
        append("Otázka $cislo, ")
        append(if (zodpovezena) "zodpovězená" else "bez odpovědi")
        if (oznacena) append(", označená")
    }
    Box(
        Modifier
            .size(56.dp)
            .clip(Tvary.tlacitko)
            .background(if (zodpovezena) barvy.top else barvy.bg)
            .border(2.dp, if (zodpovezena) barvy.top else barvy.line, Tvary.tlacitko)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = popis
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("$cislo", style = Pisma.teloSilne, color = if (zodpovezena) barvy.naTop else barvy.ink)
        if (oznacena) {
            Icon(
                painterResource(R.drawable.ic_vlajka_plna),
                null,
                Modifier.align(Alignment.TopEnd).padding(3.dp).size(16.dp),
                tint = if (zodpovezena) barvy.merunka else barvy.red,
            )
        }
    }
}

@Composable
private fun PotvrzeniOdevzdani(stav: StavTestu.Bezi, onAno: () -> Unit, onNe: () -> Unit) {
    val chybi = stav.otazky.size - stav.odpovedi.size
    AlertDialog(
        onDismissRequest = onNe,
        title = { Text("Odevzdat test?") },
        text = {
            Text(
                buildString {
                    if (chybi > 0) append("Bez odpovědi: ${otazek(chybi)}. Budou se počítat jako chyba. ")
                    if (stav.oznacene.isNotEmpty()) append("K pozdější kontrole máš označeno: ${otazek(stav.oznacene.size)}. ")
                    append("Po odevzdání už odpovědi nezměníš.")
                },
            )
        },
        confirmButton = { TextButton(onAno) { Text("Odevzdat") } },
        dismissButton = { TextButton(onNe) { Text("Ještě ne") } },
    )
}

@Preview
@Composable
private fun UkazkaTestu() = TemaTrener(tmavy = false) {
    TestObrazovka(
        StavTestu.Bezi(1, List(30) { ukazkovaOtazka.copy(id = "$it") }, 4, mapOf("4" to 0), setOf("4"), 754_000),
        {}, {}, {}, {}, {},
    )
}
