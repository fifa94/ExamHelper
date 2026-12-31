package cz.uz.trener.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.uz.trener.R
import cz.uz.trener.data.BarvaSovy

private const val NEJDELSI_JMENO = 20
private const val DEN_MS = 24 * 60 * 60 * 1_000L

/** Petrolejový nadpis hlavních záložek, bez šipky zpět. */
@Composable
fun NadpisZalozky(nazev: String) {
    Text(
        nazev,
        Modifier
            .fillMaxWidth()
            .background(barvy.top)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .semantics { heading() },
        style = Pisma.h1,
        color = barvy.naTop,
    )
}

/** Skupina řádků pod jedním nadpisem. */
@Composable
fun Skupina(nazev: String, obsah: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            nazev,
            Modifier.padding(horizontal = 4.dp).semantics { heading() },
            style = Pisma.h3,
            color = barvy.ink,
        )
        Column(Modifier.fillMaxWidth().clip(Tvary.karta).background(barvy.panel), content = obsah)
    }
}

@Composable
fun Predel() = HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = barvy.line)

/** Řádek, který někam vede nebo otevře dialog. */
@Composable
fun Radek(
    nazev: String,
    hodnota: String? = null,
    @DrawableRes ikona: Int? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ikona != null) Ikona(ikona, barvy.zvyrazneni)
        Column(Modifier.weight(1f)) {
            Text(nazev, style = Pisma.moznost, color = barvy.ink)
            if (hodnota != null) Text(hodnota, style = Pisma.male, color = barvy.mute)
        }
        if (onClick != null) Ikona(R.drawable.ic_dal, barvy.mute)
    }
}

@Composable
fun Prepinac(nazev: String, popis: String, zapnuto: Boolean, onZmena: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(zapnuto, role = Role.Switch, onValueChange = onZmena)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(nazev, style = Pisma.moznost, color = barvy.ink)
            Text(popis, style = Pisma.male, color = barvy.mute)
        }
        Switch(checked = zapnuto, onCheckedChange = null)
    }
}

/** Volba v řadě vedle sebe, vždy je vybraná právě jedna. */
@Composable
fun Volba(text: String, vybrana: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(Tvary.tlacitko)
            .background(if (vybrana) barvy.top else barvy.bg)
            .border(2.dp, if (vybrana) barvy.zvyrazneni else barvy.line, Tvary.tlacitko)
            .selectable(vybrana, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Pisma.teloSilne, color = if (vybrana) barvy.naTop else barvy.ink)
    }
}

/** Zaškrtávací řádek, zaškrtnutí je poznat i bez barvy. */
@Composable
fun Zaskrtavaci(text: String, popis: String, zaskrtnuto: Boolean, onZmena: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(zaskrtnuto, role = Role.Checkbox, onValueChange = onZmena)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(Tvary.tlacitko)
                .background(if (zaskrtnuto) barvy.ok else barvy.bg)
                .border(2.dp, if (zaskrtnuto) barvy.ok else barvy.mute, Tvary.tlacitko),
            contentAlignment = Alignment.Center,
        ) { if (zaskrtnuto) Ikona(R.drawable.ic_spravne, barvy.bg) }
        Column(Modifier.weight(1f)) {
            Text(text, style = Pisma.moznost, color = barvy.ink)
            Text(popis, style = Pisma.male, color = barvy.mute)
        }
    }
}

@Composable
fun PoleJmena(text: String, popisek: String, napoveda: String?, onZmena: (String) -> Unit) {
    OutlinedTextField(
        text,
        { onZmena(it.take(NEJDELSI_JMENO)) },
        Modifier.fillMaxWidth(),
        textStyle = Pisma.telo,
        label = { Text(popisek, style = Pisma.male) },
        supportingText = napoveda?.let { { Text(it, style = Pisma.male) } },
        singleLine = true,
    )
}

@Composable
fun DialogJmena(
    nadpis: String,
    popisek: String,
    vychozi: String,
    napoveda: String? = null,
    onUloz: (String) -> Unit,
    onZavri: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(vychozi) }
    AlertDialog(
        onDismissRequest = onZavri,
        title = { Text(nadpis) },
        text = { PoleJmena(text, popisek, napoveda) { text = it } },
        confirmButton = {
            TextButton({
                onUloz(text.trim())
                onZavri()
            }) { Text("Uložit") }
        },
        dismissButton = { TextButton(onZavri) { Text("Zrušit") } },
    )
}

/** Minulé dny nejdou vybrat. Kalendář počítá v UTC, proto se pracuje jen s celými dny. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogData(den: Long?, dnes: Long, onUloz: (Long?) -> Unit, onZavri: () -> Unit) {
    val stav = rememberDatePickerState(
        initialSelectedDateMillis = den?.let { it * DEN_MS },
        initialDisplayedMonthMillis = (den ?: dnes) * DEN_MS,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / DEN_MS >= dnes
        },
    )
    DatePickerDialog(
        onDismissRequest = onZavri,
        confirmButton = {
            TextButton(
                {
                    onUloz(stav.selectedDateMillis?.div(DEN_MS))
                    onZavri()
                },
                enabled = stav.selectedDateMillis != null,
            ) { Text("Uložit") }
        },
        dismissButton = {
            if (den == null) {
                TextButton(onZavri) { Text("Zrušit") }
            } else {
                TextButton({
                    onUloz(null)
                    onZavri()
                }) { Text("Smazat datum") }
            }
        },
    ) { DatePicker(stav, showModeToggle = false, title = null) }
}

/** Čtyři sovy k výběru. */
@Composable
fun VyberSovy(vybrana: BarvaSovy, onZmena: (BarvaSovy) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BarvaSovy.entries.forEach { barva ->
            val je = barva == vybrana
            Column(
                Modifier
                    .weight(1f)
                    .clip(Tvary.karta)
                    .background(barvy.top)
                    .border(3.dp, if (je) barvy.merunka else barvy.top, Tvary.karta)
                    .selectable(je, role = Role.RadioButton) { onZmena(barva) }
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box {
                    HlavaSovy(barva)
                    if (je) {
                        Box(Modifier.align(Alignment.TopEnd).clip(CircleShape).background(barvy.merunka)) {
                            Ikona(R.drawable.ic_spravne, barvy.naMerunce)
                        }
                    }
                }
                Text(barva.nazev, style = Pisma.male, color = barvy.naTop, maxLines = 1)
            }
        }
    }
}
