package cz.uz.trener.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import cz.uz.trener.BuildConfig
import java.io.File

private const val ADRESA_CHATU = "https://chatgpt.com/"

fun Context.zkopiruj(text: String) =
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Otázky pro ChatGPT", text))

fun Context.zeSchranky(): String =
    getSystemService(ClipboardManager::class.java).primaryClip
        ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()

/** Otevře prohlížeč nebo aplikaci. Trenér sám k internetu přístup nemá. */
fun Context.otevriAdresu(adresa: String) = spust(Intent(Intent.ACTION_VIEW, adresa.toUri()))

fun Context.otevriChat() = otevriAdresu(ADRESA_CHATU)

fun Context.sdilejNavrhy(json: String) =
    sdilejSoubor("navrhy-oprav.json", "application/json", json, "Návrhy oprav k otázkám")

fun Context.sdilejHlaseni(text: String) =
    sdilejSoubor("hlaseni.txt", "text/plain", text, "Trenér ${BuildConfig.VERSION_NAME}: hlášení")

private fun Context.sdilejSoubor(nazev: String, typ: String, obsah: String, predmet: String) {
    val soubor = File(cacheDir, "sdilene/$nazev").apply { parentFile?.mkdirs() }
    soubor.writeText(obsah)
    val adresa = FileProvider.getUriForFile(this, "${BuildConfig.APPLICATION_ID}.soubory", soubor)
    val poslat = Intent(Intent.ACTION_SEND).apply {
        type = typ
        putExtra(Intent.EXTRA_STREAM, adresa)
        putExtra(Intent.EXTRA_SUBJECT, predmet)
        clipData = ClipData.newRawUri(null, adresa)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    spust(Intent.createChooser(poslat, predmet))
}

private fun Context.spust(zamer: Intent) {
    try {
        startActivity(zamer)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "V telefonu na to není aplikace.", Toast.LENGTH_LONG).show()
    }
}
