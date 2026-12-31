package cz.uz.trener.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import cz.uz.trener.BuildConfig
import cz.uz.trener.R
import cz.uz.trener.domain.Navrh
import cz.uz.trener.domain.Otazka
import cz.uz.trener.domain.pismeno
import java.io.File

private const val ADRESA_CHATU = "https://chatgpt.com/"

/** Zkopíruje zadání pro ChatGPT a zapamatuje si, kterých otázek se týkalo. */
val LokalniKopirovani = staticCompositionLocalOf<(List<Otazka>) -> Unit> { {} }

/** Jen po vyhodnocení. V běžícím testu tlačítko být nesmí. */
@Composable
fun KopirovatProChat(otazka: Otazka) {
    val kopiruj = LokalniKopirovani.current
    var zkopirovano by rememberSaveable(otazka.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Tlacitko(
            if (zkopirovano) "Zkopírováno" else "Ověřit v ChatGPT",
            {
                kopiruj(listOf(otazka))
                zkopirovano = true
            },
            Modifier.fillMaxWidth(),
            Druh.VEDLEJSI,
        )
        if (zkopirovano) {
            Text(
                "Vlož to do ChatGPT a jeho odpověď zkopíruj. Pak ji vlož v Nastavení, Kontrola odpovědí.",
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = Pisma.male,
                color = barvy.mute,
            )
        }
    }
}

class AkceNavrhu(
    val vloz: () -> Unit = {},
    val otevriChat: () -> Unit = {},
    val odkaz: (String) -> Unit = {},
    val smaz: (String) -> Unit = {},
    val sdilej: () -> Unit = {},
)

@Composable
fun NavrhyObrazovka(stav: StavNavrhu?, zprava: ZpravaVlozeni?, akce: AkceNavrhu, onZpet: () -> Unit) {
    Column(Modifier.fillMaxSize().background(barvy.bg)) {
        HorniLista("Kontrola odpovědí", onZpet)
        if (stav == null) return@Column
        LazyColumn(contentPadding = odsazeni(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Postup(stav, akce) }
            if (zprava != null) item { Zprava(zprava) }
            if (stav.polozky.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Co ChatGPT odpověděl", Modifier.semantics { heading() }, style = Pisma.h2, color = barvy.ink)
                        Text(
                            "Klíč v aplikaci se tím nemění. Odpovědi pošli Filipovi, ten je ověří v předpisu.",
                            style = Pisma.telo,
                            color = barvy.ink,
                        )
                        Tlacitko("Poslat Filipovi", akce.sdilej, Modifier.fillMaxWidth())
                    }
                }
            }
            items(stav.polozky, key = { it.otazka.id }) { KartaNavrhu(it, akce) }
        }
    }
}

@Composable
private fun Postup(stav: StavNavrhu, akce: AkceNavrhu) {
    val kopiruj = LokalniKopirovani.current
    Karta {
        Text("Zkontrolováno ${stav.polozky.size} z ${stav.celkem}", style = Pisma.h3, color = barvy.ink)
        PruhPokroku(stav.polozky.size.toFloat() / stav.celkem)
        Text(
            "Zkopíruj otázky, vlož je do ChatGPT a jeho celou odpověď zkopíruj zpátky.",
            style = Pisma.telo,
            color = barvy.ink,
        )
        if (stav.davka.isNotEmpty()) {
            var zkopirovano by rememberSaveable(stav.davka.first().id) { mutableStateOf(false) }
            Tlacitko(
                if (zkopirovano) "Zkopírováno" else "1. Zkopírovat ${otazek(stav.davka.size)}",
                {
                    kopiruj(stav.davka)
                    zkopirovano = true
                },
                Modifier.fillMaxWidth(),
            )
        }
        Tlacitko("2. Otevřít ChatGPT", akce.otevriChat, Modifier.fillMaxWidth(), Druh.VEDLEJSI)
        Tlacitko("3. Vložit odpověď", akce.vloz, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Zprava(zprava: ZpravaVlozeni) {
    val ulozeno = zprava.pocty.values.sum()
    Karta(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, barva = barvy.soft) {
        Text(
            if (ulozeno == 0) "Nic se neuložilo" else "Uloženo: ${sklonuj(ulozeno, "odpověď", "odpovědi", "odpovědí")}",
            style = Pisma.h3,
            color = barvy.ink,
        )
        Shoda.entries.forEach { shoda ->
            zprava.pocty[shoda]?.let { Text("${nazev(shoda)}: $it", style = Pisma.telo, color = barvy.ink) }
        }
        zprava.chyby.forEach { Text(it, style = Pisma.telo, color = barvy.red) }
    }
}

private fun nazev(shoda: Shoda) = when (shoda) {
    Shoda.JINAK -> "Jinak než klíč"
    Shoda.NEROZHODL -> "Bez jasné odpovědi"
    Shoda.SOUHLASI -> "Souhlasí s klíčem"
}

@Composable
private fun KartaNavrhu(polozka: PolozkaNavrhu, akce: AkceNavrhu) {
    val (otazka, navrh) = polozka
    val barva = if (polozka.shoda == Shoda.SOUHLASI) barvy.ok else barvy.red
    Karta {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Ikona(if (polozka.shoda == Shoda.SOUHLASI) R.drawable.ic_spravne else R.drawable.ic_vlajka, barva)
            Text(nazev(polozka.shoda), Modifier.weight(1f), style = Pisma.teloSilne, color = barva)
            Text(otazka.id, style = Pisma.male, color = barvy.mute)
        }
        Text(otazka.text, style = Pisma.teloSilne, color = barvy.ink)
        if (polozka.shoda != Shoda.SOUHLASI) {
            otazka.spravna?.let { Volba("Klíč", otazka, it) }
        }
        navrh.nova?.let { Volba("ChatGPT", otazka, it) }
        navrh.duvod?.let { Text(it, style = Pisma.telo, color = barvy.ink) }
        navrh.poznamka?.let { Text(it, style = Pisma.telo, color = barvy.ink) }
        navrh.zdroj?.let { Text("Zdroj: $it", style = Pisma.male, color = barvy.ink) }
        if (navrh.nova != null && !navrh.jistotaVysoka) {
            Text("ChatGPT si není jistý.", style = Pisma.male, color = barvy.red)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            navrh.odkaz?.let { adresa ->
                Tlacitko("Otevřít zdroj", { akce.odkaz(adresa) }, Modifier.weight(1f), Druh.VEDLEJSI)
            }
            Tlacitko("Smazat", { akce.smaz(otazka.id) }, Modifier.weight(1f), Druh.VEDLEJSI)
        }
    }
}

@Composable
private fun Volba(kdo: String, otazka: Otazka, moznost: Int) =
    Text("$kdo: ${pismeno(moznost)}) ${otazka.odpovedi[moznost]}", style = Pisma.telo, color = barvy.ink)

fun Context.zkopiruj(text: String) =
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Otázky pro ChatGPT", text))

fun Context.zeSchranky(): String =
    getSystemService(ClipboardManager::class.java).primaryClip
        ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()

/** Otevře prohlížeč nebo aplikaci. Trenér sám k internetu přístup nemá. */
fun Context.otevriAdresu(adresa: String) = spust(Intent(Intent.ACTION_VIEW, adresa.toUri()))

fun Context.otevriChat() = otevriAdresu(ADRESA_CHATU)

fun Context.sdilejNavrhy(json: String) {
    val soubor = File(cacheDir, "navrhy/navrhy-oprav.json").apply { parentFile?.mkdirs() }
    soubor.writeText(json)
    val adresa = FileProvider.getUriForFile(this, "${BuildConfig.APPLICATION_ID}.soubory", soubor)
    val poslat = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, adresa)
        putExtra(Intent.EXTRA_SUBJECT, "Návrhy oprav k otázkám")
        clipData = ClipData.newRawUri(null, adresa)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    spust(Intent.createChooser(poslat, "Poslat návrhy"))
}

private fun Context.spust(zamer: Intent) {
    try {
        startActivity(zamer)
    } catch (_: ActivityNotFoundException) {
        android.widget.Toast.makeText(this, "V telefonu na to není aplikace.", android.widget.Toast.LENGTH_LONG).show()
    }
}

@Preview(heightDp = 1200)
@Composable
private fun UkazkaNavrhu() = TemaTrener(tmavy = false) {
    val navrh = Navrh("ukazka", 2, "smyšlený předpis, § 2", "Lhůta je delší.", "https://example.com/", false)
    NavrhyObrazovka(
        StavNavrhu(listOf(PolozkaNavrhu(ukazkovaOtazka, navrh)), 300, listOf(ukazkovaOtazka)),
        ZpravaVlozeni(mapOf(Shoda.JINAK to 1), listOf("Otázka ob-002: chybí řádek ZDROJ.")),
        AkceNavrhu(),
        {},
    )
}
