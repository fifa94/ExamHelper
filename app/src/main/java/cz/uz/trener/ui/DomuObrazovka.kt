package cz.uz.trener.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import cz.uz.trener.domain.Kancelar
import cz.uz.trener.domain.Kariera
import cz.uz.trener.domain.OTAZEK_V_POSTE
import cz.uz.trener.domain.Postup
import cz.uz.trener.domain.RAZITEK_NA_VYRIZENI
import cz.uz.trener.domain.Rest
import cz.uz.trener.domain.Resty
import cz.uz.trener.domain.StavOtazky
import cz.uz.trener.domain.vyberHlasku

class AkceDomu(
    val uceni: () -> Unit = {},
    val posta: () -> Unit = {},
    val resty: () -> Unit = {},
    val pokracujUceni: (Long) -> Unit = {},
    val pokracujTest: (Long) -> Unit = {},
    val odznaky: () -> Unit = {},
    val kancelar: () -> Unit = {},
    val nahlasit: () -> Unit = {},
    val zahoditPad: () -> Unit = {},
)

@Composable
fun DomuObrazovka(stav: StavUvodu, predvolby: Predvolby, dnes: Long, akce: AkceDomu, spadla: Boolean = false) {
    val pripraveno = stav as? StavUvodu.Pripraveno
    Column(Modifier.fillMaxSize().background(barvy.bg).verticalScroll(rememberScrollState())) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(barvy.top, RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                .statusBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (predvolby.osloveni.isBlank()) "Ahoj!" else "Ahoj, ${predvolby.osloveni}!",
                Modifier.semantics { heading() },
                style = Pisma.h1,
                color = barvy.naTop,
            )
            doZkousky(predvolby.denZkousky, dnes)?.let { text ->
                Text(
                    text,
                    Modifier
                        .background(barvy.merunka, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    style = Pisma.male,
                    color = barvy.naMerunce,
                )
            }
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
            val rozdelane = pripraveno?.rozdelana?.get(DruhUceni.BEZNE)
            Tlacitko(
                if (rozdelane == null) "Učit se" else "Pokračovat v učení",
                { if (rozdelane == null) akce.uceni() else akce.pokracujUceni(rozdelane) },
                Modifier.fillMaxWidth(),
                Druh.NA_TOP_HLAVNI,
                zapnute = pripraveno?.jdeUcit == true,
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (spadla) KartaPadu(akce.nahlasit, akce.zahoditPad)
            when (stav) {
                StavUvodu.Nacita -> Unit
                is StavUvodu.Chyba -> Karta(barva = barvy.soft) {
                    Text("Otázky se nepodařilo načíst", style = Pisma.h3, color = barvy.red)
                    stav.duvody.take(5).forEach { Text(it, style = Pisma.telo, color = barvy.ink) }
                }
                is StavUvodu.Pripraveno -> {
                    stav.bezici?.let { KartaBezicihoTestu(it, akce.pokracujTest) }
                    KartaKlice(stav)
                    if (stav.jdeUcit) {
                        KartaPosty(stav, akce)
                        KartaRestu(stav, akce)
                        KartaKariery(stav.postup.kariera, akce.odznaky)
                    }
                }
            }
            if (BuildConfig.ZKUSEBNI_SADA) {
                Text("Zkušební verze se smyšlenými otázkami.", style = Pisma.male, color = barvy.mute)
            }
        }
    }
}

/** null = datum není zadané, nebo už zkouška byla. */
fun doZkousky(denZkousky: Long?, dnes: Long): String? {
    val zbyva = (denZkousky ?: return null) - dnes
    return when {
        zbyva < 0 -> null
        zbyva == 0L -> "Zkouška je dnes, držím ti pírka"
        zbyva == 1L -> "Zkouška je zítra"
        else -> "Zkouška za ${sklonuj(zbyva.toInt(), "den", "dny", "dní")}"
    }
}

@Composable
private fun uvodniText(stav: StavUvodu): String = when (stav) {
    StavUvodu.Nacita -> "Načítám otázky…"
    is StavUvodu.Chyba -> "Teď se učit nedá."
    is StavUvodu.Pripraveno -> {
        val hlasky = LokalniHlasky.current
        when {
            !stav.jdeUcit -> "Otázky jsou připravené, chybí k nim správné odpovědi."
            stav.posta != StavPosty.HOTOVA -> hlasky.posta.vyberHlasku(stav.seminko)
            stav.postup.resty.naDnes.isNotEmpty() -> hlasky.resty.vyberHlasku(stav.seminko)
            else -> hlasky.uvod.vyberHlasku(stav.seminko)
        } ?: "Můžeme začít."
    }
}

@Composable
private fun KartaPosty(stav: StavUvodu.Pripraveno, akce: AkceDomu) {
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
private fun KartaRestu(stav: StavUvodu.Pripraveno, akce: AkceDomu) {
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

private fun ukazka(pocty: Map<StavOtazky, Int>, bezici: BeziciTest? = null) = StavUvodu.Pripraveno(
    otazekVSade = 300,
    okruhy = listOf(NabidkaOkruhu(1, "Organizace a činnost veřejné správy", pocty)),
    postup = Postup(
        Kariera(emptyList()),
        Resty(List(7) { Rest(ukazkovaOtazka, 1, it < 4) }, 2),
        Kancelar(7),
    ),
    bezici = bezici,
)

@Preview(heightDp = 1500)
@Composable
private fun UkazkaDomu() = TemaTrener(tmavy = false) {
    val pocty = mapOf(StavOtazky.UMIM to 120, StavOtazky.CHYBA to 14, StavOtazky.NEVIDENA to 166)
    DomuObrazovka(
        ukazka(pocty, BeziciTest(2, 754_000)),
        Predvolby(osloveni = "Jano", denZkousky = 20_842),
        20_800,
        AkceDomu(),
    )
}

@Preview
@Composable
private fun UkazkaBezKlice() = TemaTrener(tmavy = true) {
    DomuObrazovka(ukazka(emptyMap()), Predvolby(), 20_800, AkceDomu())
}
