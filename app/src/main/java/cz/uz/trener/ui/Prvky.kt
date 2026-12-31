package cz.uz.trener.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cz.uz.trener.R

/** Barevná varianta tlačítka. */
enum class Druh { HLAVNI, VEDLEJSI, NA_TOP_HLAVNI, NA_TOP_VEDLEJSI }

@Composable
fun Tlacitko(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    druh: Druh = Druh.HLAVNI,
    zapnute: Boolean = true,
) {
    val b = barvy
    val (plocha, pismo, okraj) = when (druh) {
        Druh.HLAVNI -> Triple(b.top, b.naTop, if (b.bg == Color.White) b.top else b.line)
        Druh.VEDLEJSI -> Triple(Color.Transparent, b.ink, b.line)
        Druh.NA_TOP_HLAVNI -> Triple(b.merunka, b.naMerunce, b.merunka)
        Druh.NA_TOP_VEDLEJSI -> Triple(Color.Transparent, b.naTop, Color(0xFF8FBDBC))
    }
    val pruhlednost = if (zapnute) 1f else 0.45f
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = zapnute,
        shape = Tvary.tlacitko,
        border = BorderStroke(2.dp, okraj.copy(alpha = okraj.alpha * pruhlednost)),
        colors = ButtonDefaults.buttonColors(
            containerColor = plocha,
            contentColor = pismo,
            disabledContainerColor = plocha.copy(alpha = plocha.alpha * pruhlednost),
            disabledContentColor = pismo.copy(alpha = 0.6f),
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text, style = Pisma.teloSilne, textAlign = TextAlign.Center)
    }
}

@Composable
fun Karta(
    modifier: Modifier = Modifier,
    barva: Color = barvy.panel,
    obsah: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(Tvary.karta)
            .background(barva)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = obsah,
    )
}

/** Pruh pokroku. Vždy je u něj i text, proto ho čtečka přeskočí. */
@Composable
fun PruhPokroku(podil: Float, modifier: Modifier = Modifier, barva: Color = barvy.ok, podklad: Color = barvy.line) {
    val plynule by animateFloatAsState(podil.coerceIn(0f, 1f), label = "pokrok")
    Box(
        modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(podklad),
    ) {
        Box(
            Modifier
                .fillMaxWidth(plynule)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(barva),
        )
    }
}

enum class StavMoznosti { VOLNA, VYBRANA, SPRAVNA, CHYBNA, NEAKTIVNI }

/** Jedna z možností u otázky. Správnost je vždy poznat i z ikony a textu. */
@Composable
fun Moznost(text: String, stav: StavMoznosti, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val b = barvy
    val plocha = if (stav == StavMoznosti.SPRAVNA) b.ok else b.bg
    val pismo = when (stav) {
        StavMoznosti.SPRAVNA -> b.bg
        StavMoznosti.CHYBNA -> b.red
        StavMoznosti.NEAKTIVNI -> b.mute
        else -> b.ink
    }
    val vyberova = if (b.bg == Color.White) b.top else b.ok
    val okraj = when (stav) {
        StavMoznosti.SPRAVNA -> b.ok
        StavMoznosti.CHYBNA -> b.red
        StavMoznosti.VYBRANA -> vyberova
        else -> b.line
    }
    val popis = when (stav) {
        StavMoznosti.SPRAVNA -> "Správná odpověď"
        StavMoznosti.CHYBNA -> "Tvoje chybná odpověď"
        else -> null
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(Tvary.tlacitko)
            .background(plocha)
            .border(2.dp, okraj, Tvary.tlacitko)
            .then(
                if (onClick != null) {
                    Modifier.selectable(stav == StavMoznosti.VYBRANA, role = Role.RadioButton, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) { popis?.let { stateDescription = it } }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (stav) {
            StavMoznosti.SPRAVNA -> Ikona(R.drawable.ic_spravne, pismo)
            StavMoznosti.CHYBNA -> Ikona(R.drawable.ic_chyba, pismo)
            else -> Box(
                Modifier.size(24.dp).padding(2.dp).border(2.dp, if (stav == StavMoznosti.VYBRANA) vyberova else b.mute, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (stav == StavMoznosti.VYBRANA) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(vyberova))
                }
            }
        }
        Text(text, style = Pisma.moznost, color = pismo)
    }
}

@Composable
fun Ikona(@DrawableRes obrazek: Int, barva: Color, popis: String? = null) {
    Icon(painterResource(obrazek), popis, Modifier.size(24.dp), tint = barva)
}

/** Tlačítko jen s ikonou, plocha pro prst je 48 dp. */
@Composable
fun IkonoveTlacitko(@DrawableRes obrazek: Int, popis: String, barva: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Ikona(obrazek, barva, popis) }
}

/** Petrolejová lišta s návratem. */
@Composable
fun HorniLista(nazev: String, onZpet: () -> Unit, vpravo: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(barvy.top)
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IkonoveTlacitko(R.drawable.ic_zpet, "Zpět na úvod", barvy.naTop, onZpet)
        Text(
            nazev,
            Modifier.weight(1f).semantics { heading() },
            style = Pisma.h3,
            color = barvy.naTop,
        )
        vpravo()
    }
}

@Composable
private fun Ukazka() {
    Column(
        Modifier.background(barvy.bg).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Tlacitko("Hlavní", {})
        Tlacitko("Vypnuté", {}, zapnute = false)
        Tlacitko("Vedlejší", {}, druh = Druh.VEDLEJSI)
        Karta {
            Text("Karta s otázkou", style = Pisma.h2, color = barvy.ink)
            StavMoznosti.entries.forEach { Moznost(it.name, it) }
        }
        PruhPokroku(0.4f)
    }
}

@Preview
@Composable
private fun UkazkaSvetla() = TemaTrener(tmavy = false) { Ukazka() }

@Preview
@Composable
private fun UkazkaTmava() = TemaTrener(tmavy = true) { Ukazka() }
