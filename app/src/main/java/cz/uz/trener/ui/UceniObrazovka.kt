package cz.uz.trener.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cz.uz.trener.R
import cz.uz.trener.data.DruhUceni
import cz.uz.trener.domain.HRANICE_SLOZENI
import cz.uz.trener.domain.Jistota
import cz.uz.trener.domain.Otazka
import cz.uz.trener.domain.POCET_V_TESTU

@Composable
fun UceniObrazovka(
    stav: StavObrazovkyUceni,
    onVyber: (Int) -> Unit,
    onPotvrd: (Jistota) -> Unit,
    onDalsi: () -> Unit,
    onProcvicChyby: () -> Unit,
    onZpet: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        HorniLista(
            nazev = when (stav) {
                is StavObrazovkyUceni.Dotaz -> "${nazev(stav.druh)}, ${stav.cislo} z ${stav.celkem}"
                is StavObrazovkyUceni.Souhrn -> nazev(stav.druh)
                StavObrazovkyUceni.Nacita -> ""
            },
            onZpet = onZpet,
        )
        when (stav) {
            StavObrazovkyUceni.Nacita -> Unit
            is StavObrazovkyUceni.Dotaz -> Box {
                Dotaz(stav, onVyber, onPotvrd, onDalsi)
                if (stav.vyhodnoceno) PochvalaZaSerii(stav.serie)
            }
            // Bez chyby je ohňostroj delší.
            is StavObrazovkyUceni.Souhrn -> Ohnostroj(stav.prave, if (stav.chyby.isEmpty()) 8 else 4) {
                Souhrn(stav, onProcvicChyby, onZpet)
            }
        }
    }
}

private fun nazev(druh: DruhUceni) = when (druh) {
    DruhUceni.BEZNE -> "Učení"
    DruhUceni.POSTA -> "Ranní pošta"
    DruhUceni.RESTY -> "Resty"
}

@Composable
private fun Dotaz(
    stav: StavObrazovkyUceni.Dotaz,
    onVyber: (Int) -> Unit,
    onPotvrd: (Jistota) -> Unit,
    onDalsi: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        // Nová otázka začíná vždy nahoře, i když byla předchozí odrolovaná.
        key(stav.cislo) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PruhPokroku((stav.cislo - 1f) / stav.celkem)
                ZneniOtazky(stav.otazka)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    stav.poradi.forEach { moznost ->
                        val stavMoznosti = when {
                            !stav.vyhodnoceno && moznost == stav.vybrana -> StavMoznosti.VYBRANA
                            !stav.vyhodnoceno -> StavMoznosti.VOLNA
                            moznost == stav.otazka.spravna -> StavMoznosti.SPRAVNA
                            moznost == stav.vybrana -> StavMoznosti.CHYBNA
                            else -> StavMoznosti.NEAKTIVNI
                        }
                        OdezvaMoznosti(stavMoznosti, slavit = stav.spravne, serie = stav.serie) {
                            Moznost(
                                text = stav.otazka.odpovedi[moznost],
                                stav = stavMoznosti,
                                onClick = if (stav.vyhodnoceno) null else ({ onVyber(moznost) }),
                            )
                        }
                    }
                }
                if (stav.vyhodnoceno) {
                    Vysvetleni(stav.otazka)
                    KopirovatProChat(stav.otazka)
                }
            }
        }
        SpodniLista {
            if (stav.vyhodnoceno) {
                val barva = if (stav.spravne) barvy.ok else barvy.red
                Row(
                    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Ikona(if (stav.spravne) R.drawable.ic_spravne else R.drawable.ic_chyba, barva)
                    Text(
                        if (stav.spravne) spravne(stav.serie) else "Tentokrát ne, otázka se ti ještě vrátí",
                        style = Pisma.teloSilne,
                        color = barva,
                    )
                }
                Tlacitko("Další", onDalsi, Modifier.fillMaxWidth())
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val vybrano = stav.vybrana != null
                    Tlacitko(
                        "Nejsem si jistá",
                        { onPotvrd(Jistota.NEJISTA) },
                        Modifier.weight(1f),
                        Druh.VEDLEJSI,
                        vybrano,
                    )
                    Tlacitko("Vím", { onPotvrd(Jistota.VIM) }, Modifier.weight(1f), zapnute = vybrano)
                }
            }
        }
    }
}

private fun spravne(serie: Int) = if (serie >= 2) "Správně, $serie v řadě" else "Správně"

@Composable
fun ZneniOtazky(otazka: Otazka) {
    Karta {
        otazka.predpis?.let { Text(it, style = Pisma.male, color = barvy.mute) }
        Text(
            otazka.text,
            Modifier.semantics { heading() },
            style = if (otazka.text.length > 220) Pisma.h3 else Pisma.h2,
            color = barvy.ink,
        )
    }
}

/** Důvod a zdroj, pokud jsou vyplněné. Neověřený klíč se přizná. */
@Composable
fun Vysvetleni(otazka: Otazka) {
    if (otazka.duvod == null && otazka.zdroj == null && otazka.overeno) return
    Karta(barva = barvy.soft) {
        otazka.duvod?.let { Text(it, style = Pisma.telo, color = barvy.ink) }
        otazka.zdroj?.let { Text("Zdroj: $it", style = Pisma.male, color = barvy.ink) }
        if (!otazka.overeno) {
            Text("Klíč u této otázky zatím nikdo neověřil v předpisu.", style = Pisma.male, color = barvy.ink)
        }
    }
}

@Composable
fun SpodniLista(obsah: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(barvy.bg)) {
        HorizontalDivider(color = barvy.line)
        Column(
            Modifier.navigationBarsPadding().padding(16.dp, 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) { obsah() }
    }
}

@Composable
private fun Souhrn(stav: StavObrazovkyUceni.Souhrn, onProcvicChyby: () -> Unit, onZpet: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Karta {
                Text(
                    if (stav.druh == DruhUceni.POSTA) "Pošta vyřízená" else "Máš to za sebou",
                    Modifier.semantics { heading() },
                    style = Pisma.h2,
                    color = barvy.ink,
                )
                NaskakujiciSkore(stav.napoprve, stav.celkem, stav.prave)
                Text(
                    if (stav.chyby.isEmpty()) "Napoprvé správně, bez jediné chyby." else "Napoprvé správně.",
                    style = Pisma.telo,
                    color = barvy.ink,
                )
            }
            NovaOdmena(stav.odmena, stav.prave)
            // Slabší výsledek sova povzbudí, hranice je stejná jako u zkoušky.
            val dobre = stav.napoprve * POCET_V_TESTU >= stav.celkem * HRANICE_SLOZENI
            SovaRekla(
                stav.kancelar,
                if (dobre) Nalada.RADOST else Nalada.POVZBUZENI,
                seminko = stav.kancelar.znamek + stav.napoprve.toLong(),
            )
            if (stav.chyby.isNotEmpty()) {
                Text("Co nešlo", Modifier.semantics { heading() }, style = Pisma.h2, color = barvy.ink)
                stav.chyby.forEach { SpravnaOdpoved(it) }
            }
        }
        SpodniLista {
            if (stav.chyby.isNotEmpty()) {
                Tlacitko("Procvičit chyby (${stav.chyby.size})", onProcvicChyby, Modifier.fillMaxWidth())
            }
            Tlacitko("Hotovo", onZpet, Modifier.fillMaxWidth(), Druh.VEDLEJSI)
        }
    }
}

/** Otázka se správnou odpovědí a případně s chybnou, kterou ségra zvolila. */
@Composable
fun SpravnaOdpoved(otazka: Otazka, zvolena: Int? = null, bezOdpovedi: Boolean = false) {
    Karta {
        Text(otazka.text, style = Pisma.teloSilne, color = barvy.ink)
        if (zvolena != null) Moznost(otazka.odpovedi[zvolena], StavMoznosti.CHYBNA)
        if (bezOdpovedi) Text("Bez odpovědi", style = Pisma.male, color = barvy.red)
        otazka.spravna?.let { Moznost(otazka.odpovedi[it], StavMoznosti.SPRAVNA) }
        Vysvetleni(otazka)
        KopirovatProChat(otazka)
    }
}

internal val ukazkovaOtazka = Otazka(
    id = "ukazka",
    okruh = 1,
    predpis = "Smyšlený předpis č. 1/2000 Sb.",
    text = "Do kolika dnů se ukázka zobrazí?",
    odpovedi = listOf("Do 5 dnů.", "Do 15 dnů od doručení.", "Do 30 dnů."),
    spravna = 1,
    zdroj = "smyšlený předpis, § 1",
    duvod = "Ukázka nečeká.",
)

@Preview
@Composable
private fun UkazkaOtazky() = TemaTrener(tmavy = false) {
    UceniObrazovka(StavObrazovkyUceni.Dotaz(ukazkovaOtazka, listOf(2, 0, 1), 3, 20, 0), {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun UkazkaVyhodnoceni() = TemaTrener(tmavy = true) {
    UceniObrazovka(StavObrazovkyUceni.Dotaz(ukazkovaOtazka, listOf(2, 0, 1), 3, 21, 0, true), {}, {}, {}, {}, {})
}
