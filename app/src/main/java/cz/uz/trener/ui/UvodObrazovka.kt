package cz.uz.trener.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cz.uz.trener.BuildConfig
import cz.uz.trener.R
import cz.uz.trener.data.DruhUceni
import cz.uz.trener.data.Predvolby
import cz.uz.trener.domain.HRANICE_SLOZENI
import cz.uz.trener.domain.Kancelar
import cz.uz.trener.domain.Kariera
import cz.uz.trener.domain.OTAZEK_V_POSTE
import cz.uz.trener.domain.POCET_V_TESTU
import cz.uz.trener.domain.Postup
import cz.uz.trener.domain.RAZITEK_NA_VYRIZENI
import cz.uz.trener.domain.Rest
import cz.uz.trener.domain.Resty
import cz.uz.trener.domain.StavOtazky
import cz.uz.trener.domain.vyberHlasku

class AkceUvodu(
    val uceni: () -> Unit = {},
    val posta: () -> Unit = {},
    val resty: () -> Unit = {},
    val test: () -> Unit = {},
    val pokracujUceni: (Long) -> Unit = {},
    val pokracujTest: (Long) -> Unit = {},
    val prehled: () -> Unit = {},
    val odznaky: () -> Unit = {},
    val kancelar: () -> Unit = {},
    val predvolby: (Predvolby) -> Unit = {},
)

@Composable
fun UvodObrazovka(stav: StavUvodu, predvolby: Predvolby, akce: AkceUvodu) {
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
            if (pripraveno != null) {
                val kancelar = pripraveno.postup.kancelar
                SovaVKancelari(
                    kancelar.predmety,
                    Nalada.KLID,
                    popisSceny(kancelar) + ". Otevřít kancelář",
                    Modifier.clip(Tvary.karta).clickable(role = Role.Button, onClick = akce.kancelar),
                )
            }
            Tlacitko(
                "Učit se",
                akce.uceni,
                Modifier.fillMaxWidth(),
                Druh.NA_TOP_HLAVNI,
                zapnute = pripraveno?.jdeUcit == true,
            )
            Tlacitko(
                "Ostrý test",
                akce.test,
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
                is StavUvodu.Pripraveno -> Obsah(stav, akce)
            }
            Tlacitko("Výsledky testů a okruhů", akce.prehled, Modifier.fillMaxWidth(), Druh.VEDLEJSI)
            Prepinac("Ohňostroje a vibrace", predvolby.efekty) { akce.predvolby(predvolby.copy(efekty = it)) }
            Prepinac("Zvuky", predvolby.zvuky) { akce.predvolby(predvolby.copy(zvuky = it)) }
        }
    }
}

@Composable
private fun Prepinac(nazev: String, zapnuto: Boolean, onZmena: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(zapnuto, role = Role.Switch, onValueChange = onZmena)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(nazev, Modifier.weight(1f), style = Pisma.telo, color = barvy.ink)
        Switch(checked = zapnuto, onCheckedChange = null)
    }
}

@Composable
private fun uvodniText(stav: StavUvodu): String = when (stav) {
    StavUvodu.Nacita -> "Načítám otázky…"
    is StavUvodu.Chyba -> "Teď se učit nedá."
    is StavUvodu.Pripraveno -> when {
        !stav.jdeUcit -> "Otázky jsou připravené, chybí k nim správné odpovědi."
        else -> {
            val hlasky = LokalniHlasky.current
            val vhodne = when {
                stav.posta != StavPosty.HOTOVA -> hlasky.posta
                stav.postup.resty.naDnes.isNotEmpty() -> hlasky.resty
                else -> hlasky.uvod
            }
            vhodne.vyberHlasku(stav.seminko)
                ?: "V testu je $POCET_V_TESTU otázek na 30 minut. Složeno je od $HRANICE_SLOZENI správných."
        }
    }
}

@Composable
private fun Obsah(stav: StavUvodu.Pripraveno, akce: AkceUvodu) {
    stav.bezici?.let { test ->
        Karta(barva = barvy.soft) {
            Text("Ostrý test běží", style = Pisma.h3, color = barvy.ink)
            Text("Zbývá ${casNaText(test.zbyvaMs)}", style = Pisma.cas, color = barvy.ink)
            Tlacitko("Pokračovat v testu", { akce.pokracujTest(test.sezeniId) }, Modifier.fillMaxWidth())
        }
    }
    stav.rozdelana[DruhUceni.BEZNE]?.let { id ->
        Karta {
            Text("Máš rozdělané učení", style = Pisma.h3, color = barvy.ink)
            Tlacitko("Pokračovat v učení", { akce.pokracujUceni(id) }, Modifier.fillMaxWidth())
        }
    }
    if (stav.jdeUcit) {
        KartaPosty(stav, akce)
        KartaRestu(stav, akce)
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
        KartaKariery(stav.postup.kariera, akce.odznaky)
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
private fun KartaPosty(stav: StavUvodu.Pripraveno, akce: AkceUvodu) {
    val hotova = stav.posta == StavPosty.HOTOVA
    Karta(barva = if (hotova) barvy.panel else barvy.soft) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (hotova) Ikona(R.drawable.ic_spravne, barvy.ok) else Ikona(R.drawable.ic_obalka, barvy.red)
            Text("Ranní pošta", Modifier.semantics { heading() }, style = Pisma.h3, color = barvy.ink)
        }
        if (hotova) {
            Text("Dnešní pošta je vyřízená. Další přijde zítra.", style = Pisma.telo, color = barvy.ink)
        } else {
            Text("$OTAZEK_V_POSTE otázek, asi 2 minuty, 1 známka.", style = Pisma.telo, color = barvy.ink)
            val rozdelana = stav.rozdelana[DruhUceni.POSTA]
            Tlacitko(
                if (rozdelana == null) "Otevřít poštu" else "Dokončit poštu",
                { if (rozdelana == null) akce.posta() else akce.pokracujUceni(rozdelana) },
                Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun KartaRestu(stav: StavUvodu.Pripraveno, akce: AkceUvodu) {
    val resty = stav.postup.resty
    if (resty.otevrene.isEmpty() && resty.vyrizenych == 0) return
    val rozdelane = stav.rozdelana[DruhUceni.RESTY]
    val naDnes = resty.naDnes.size
    Karta {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (resty.otevrene.isNotEmpty()) StohSpisu(resty.otevrene.size)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Resty", Modifier.semantics { heading() }, style = Pisma.h3, color = barvy.ink)
                Text(
                    if (resty.otevrene.isEmpty()) "Stůl je čistý."
                    else "Na stole: ${sklonuj(resty.otevrene.size, "spis", "spisy", "spisů")}",
                    style = Pisma.telo,
                    color = barvy.ink,
                )
                if (resty.vyrizenych > 0) {
                    Text("Vyřízeno celkem: ${resty.vyrizenych}", style = Pisma.male, color = barvy.mute)
                }
            }
        }
        if (resty.otevrene.isNotEmpty()) {
            Text(
                "Otázky, které opakovaně nejdou. Po $RAZITEK_NA_VYRIZENI dnech se správnou odpovědí jdou do skartovačky.",
                style = Pisma.male,
                color = barvy.mute,
            )
            when {
                rozdelane != null ->
                    Tlacitko("Dokončit resty", { akce.pokracujUceni(rozdelane) }, Modifier.fillMaxWidth())
                naDnes > 0 -> Tlacitko("Vyřizovat resty ($naDnes)", akce.resty, Modifier.fillMaxWidth())
                else -> Text("Dnes už víc razítek nepřidáš, další zítra.", style = Pisma.telo, color = barvy.ink)
            }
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

private fun ukazka(pocty: Map<StavOtazky, Int>, bezici: BeziciTest? = null) = StavUvodu.Pripraveno(
    otazekVSade = 300,
    pocty = pocty,
    postup = Postup(
        Kariera(emptyList()),
        Resty(List(7) { Rest(ukazkovaOtazka, 1, it < 4) }, 2),
        Kancelar(7),
    ),
    bezici = bezici,
)

@Preview(heightDp = 1500)
@Composable
private fun UkazkaUvodu() = TemaTrener(tmavy = false) {
    val pocty = mapOf(StavOtazky.UMIM to 120, StavOtazky.CHYBA to 14, StavOtazky.NEVIDENA to 166)
    UvodObrazovka(ukazka(pocty, BeziciTest(2, 754_000)), Predvolby(), AkceUvodu())
}

@Preview
@Composable
private fun UkazkaUvoduBezKlice() = TemaTrener(tmavy = true) {
    UvodObrazovka(ukazka(emptyMap()), Predvolby(), AkceUvodu())
}
