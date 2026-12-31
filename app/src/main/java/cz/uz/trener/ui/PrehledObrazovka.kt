package cz.uz.trener.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import cz.uz.trener.R
import cz.uz.trener.domain.HRANICE_SLOZENI
import cz.uz.trener.domain.StavOtazky
import cz.uz.trener.domain.UspesnostOkruhu
import cz.uz.trener.domain.VysledekTestu

@Composable
internal fun odsazeni() = PaddingValues(
    start = 16.dp,
    top = 16.dp,
    end = 16.dp,
    bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
)

/** [prave] = test se právě odevzdal. Starší výsledek se otevře bez oslavy a neúspěch zůstává klidný. */
@Composable
fun VysledekObrazovka(
    stav: StavVysledku?,
    prave: Boolean,
    onProcvicChyby: () -> Unit,
    onZpet: () -> Unit,
) = Ohnostroj(prave && stav?.test?.vysledek?.slozeno == true, pocetRaket = 8) {
    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        HorniLista("Výsledek testu", onZpet)
        if (stav == null) return@Column
        LazyColumn(contentPadding = odsazeni(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Skore(stav.test, prave) }
            if (!stav.odmena.prazdna) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { NovaOdmena(stav.odmena, prave) }
                }
            }
            if (stav.chyby.isNotEmpty()) {
                item { Tlacitko("Procvičit chyby (${stav.chyby.size})", onProcvicChyby, Modifier.fillMaxWidth()) }
            }
            item {
                SovaRekla(
                    stav.kancelar,
                    if (stav.test.vysledek.slozeno) Nalada.RADOST else Nalada.POVZBUZENI,
                    seminko = stav.test.sezeniId,
                )
            }
            item {
                Karta {
                    Text("Podle okruhů", Modifier.semantics { heading() }, style = Pisma.h3, color = barvy.ink)
                    stav.okruhy.forEach { Okruh(it) }
                }
            }
            if (stav.chyby.isNotEmpty()) {
                item { Text("Chyby", Modifier.semantics { heading() }, style = Pisma.h2, color = barvy.ink) }
                items(stav.chyby, key = { it.otazka.id }) {
                    SpravnaOdpoved(it.otazka, it.zvolena, bezOdpovedi = it.zvolena == null)
                }
            }
        }
    }
}

@Composable
private fun Skore(test: HotovyTest, prave: Boolean) {
    val slozeno = test.vysledek.slozeno
    val barva = if (slozeno) barvy.ok else barvy.red
    Karta {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Ikona(if (slozeno) R.drawable.ic_spravne else R.drawable.ic_chyba, barva)
            Text(if (slozeno) "Složeno" else "Nesloženo", style = Pisma.h2, color = barva)
        }
        NaskakujiciSkore(test.vysledek.spravne, test.vysledek.celkem, prave)
        if (slozeno) RazitkoSchvaleno(prave)
        Text(
            if (slozeno) {
                "Hranice je $HRANICE_SLOZENI správných."
            } else {
                "Do složení ti chybělo ${HRANICE_SLOZENI - test.vysledek.spravne}. Hranice je $HRANICE_SLOZENI správných."
            },
            style = Pisma.telo,
            color = barvy.ink,
        )
        if (test.upraveny) Upraveno()
    }
}

@Composable
private fun Upraveno() {
    Text("Přepočteno po opravě klíče", style = Pisma.male, color = barvy.mute)
}

@Composable
private fun Okruh(radek: RadekOkruhu) {
    val u = radek.uspesnost
    Column(
        Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(radek.nazev, Modifier.weight(1f), style = Pisma.telo, color = barvy.ink)
            Text("${u.spravne} z ${u.celkem}", style = Pisma.teloSilne, color = barvy.ink)
        }
        PruhPokroku(u.spravne.toFloat() / u.celkem)
    }
}

@Composable
fun PokrokObrazovka(
    stav: StavPrehledu?,
    onTest: (Long) -> Unit,
    onOdznaky: () -> Unit,
    onKancelar: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        NadpisZalozky("Pokrok")
        if (stav == null) return@Column
        // Pod seznamem je spodní lišta, systémové odsazení už řeší ona.
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { CoUmis(stav.pocty) }
            item { KartaKariery(stav.postup.kariera) }
            item {
                Skupina("Sbírka") {
                    val kariera = stav.postup.kariera
                    Radek("Odznaky", "${kariera.ziskanych} z ${kariera.odznaky.size}", R.drawable.ic_spravne, onOdznaky)
                    Predel()
                    Radek("Kancelář", znamek(stav.postup.kancelar.znamek), R.drawable.ic_obalka, onKancelar)
                }
            }
            // Vývoj je vidět až ze dvou testů.
            if (stav.testy.size >= 2) item { GrafTestu(stav.testy) }
            item {
                Karta {
                    Text("Úspěšnost okruhů", Modifier.semantics { heading() }, style = Pisma.h3, color = barvy.ink)
                    if (stav.okruhy.isEmpty()) {
                        Text("Objeví se tu po prvních odpovědích.", style = Pisma.telo, color = barvy.ink)
                    } else {
                        Text(
                            "Počítá se první pokus dne a ostré testy.",
                            style = Pisma.male,
                            color = barvy.mute,
                        )
                        stav.okruhy.forEach { Okruh(it) }
                    }
                }
            }
            item { Text("Ostré testy", Modifier.semantics { heading() }, style = Pisma.h2, color = barvy.ink) }
            if (stav.testy.isEmpty()) {
                item { Text("Zatím žádný. Zkus si ho klidně hned, nic se tím nepokazí.", style = Pisma.telo, color = barvy.mute) }
            }
            items(stav.testy, key = { it.sezeniId }) { RadekTestu(it) { onTest(it.sezeniId) } }
        }
    }
}

/** Tmavší část pruhu umí, světlejší tuší, zbytek ještě čeká. Čísla jsou vždy i v textu. */
@Composable
private fun CoUmis(pocty: Map<StavOtazky, Int>) {
    val celkem = pocty.values.sum()
    fun n(stav: StavOtazky) = pocty[stav] ?: 0
    Karta {
        Text("Co už umíš", Modifier.semantics { heading() }, style = Pisma.h3, color = barvy.ink)
        Text("${n(StavOtazky.UMIM)} z $celkem", style = Pisma.h1, color = barvy.ink)
        Row(
            Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(barvy.line),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            listOf(StavOtazky.UMIM to 1f, StavOtazky.NEJISTA to 0.45f).forEach { (stav, sytost) ->
                if (n(stav) > 0) {
                    Box(Modifier.weight(n(stav).toFloat()).fillMaxHeight().background(barvy.ok.copy(alpha = sytost)))
                }
            }
            val zbytek = n(StavOtazky.CHYBA) + n(StavOtazky.NEVIDENA)
            if (zbytek > 0) Spacer(Modifier.weight(zbytek.toFloat()))
        }
        PocetRadek("Nejisté", n(StavOtazky.NEJISTA))
        PocetRadek("Chybné", n(StavOtazky.CHYBA))
        PocetRadek("Ještě neviděné", n(StavOtazky.NEVIDENA))
    }
}

@Composable
private fun PocetRadek(nazev: String, pocet: Int) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(nazev, Modifier.weight(1f), style = Pisma.telo, color = barvy.ink)
        Text("$pocet", style = Pisma.cas, color = barvy.ink)
    }
}

@Composable
private fun RadekTestu(test: HotovyTest, onClick: () -> Unit) {
    val slozeno = test.vysledek.slozeno
    val barva = if (slozeno) barvy.ok else barvy.red
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Tvary.karta)
            .background(barvy.panel)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ikona(if (slozeno) R.drawable.ic_spravne else R.drawable.ic_chyba, barva)
        Column(Modifier.weight(1f)) {
            Text(if (slozeno) "Složeno" else "Nesloženo", style = Pisma.teloSilne, color = barva)
            Text(datumNaText(test.zacatek), style = Pisma.male, color = barvy.mute)
            if (test.upraveny) Upraveno()
        }
        Text("${test.vysledek.spravne} z ${test.vysledek.celkem}", style = Pisma.h3, color = barvy.ink)
    }
}

@Preview
@Composable
private fun UkazkaVysledku() = TemaTrener(tmavy = false) {
    VysledekObrazovka(
        StavVysledku(
            HotovyTest(1, 0, 0, VysledekTestu(21, 30, false), upraveny = true),
            listOf(RadekOkruhu("Základy práva Evropské unie", UspesnostOkruhu(4, 1, 3))),
            listOf(ChybaVTestu(ukazkovaOtazka, 0)),
        ),
        prave = false, {}, {},
    )
}
