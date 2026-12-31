package cz.uz.trener.data

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import cz.uz.trener.BuildConfig
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val POSLEDNICH = 10
private const val NEJDELSI_ZAMRZNUTI = 12_000

/**
 * Sestaví text hlášení. Oslovení ani jméno sovy v něm nejsou.
 * Každá část se čte zvlášť, takže rozbitá databáze nezabrání odeslání zbytku.
 * V nouzovém režimu je [repozitar] i [nastaveni] null.
 */
suspend fun sestavHlaseni(
    context: Context,
    denik: Denik,
    repozitar: Repozitar?,
    nastaveni: Predvolby?,
): String = withContext(Dispatchers.IO) {
    buildString {
        cast("Aplikace") {
            "Verze ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}), ${BuildConfig.BUILD_TYPE}\n" +
                "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                "Jazyk ${Locale.getDefault()}, písmo ${context.resources.configuration.fontScale}×, " +
                "šířka ${context.resources.configuration.screenWidthDp} dp\n" +
                "Volné místo ${context.filesDir.usableSpace / 1_000_000} MB"
        }
        if (nastaveni != null) {
            cast("Nastavení") {
                "Vzhled ${nastaveni.vzhled}, efekty ${nastaveni.efekty}, zvuky ${nastaveni.zvuky}, " +
                    "datum zkoušky ${if (nastaveni.denZkousky == null) "ne" else "ano"}"
            }
        }
        if (repozitar != null) {
            cast("Otázky") {
                when (val stav = repozitar.banka.stav.value) {
                    StavBanky.Nacita -> "Ještě se načítají"
                    is StavBanky.Chyba -> stav.duvody.joinToString("\n")
                    is StavBanky.Pripravena ->
                        "Sada ${stav.sada.verze}, ${stav.sada.otazky.size} otázek, klíč má ${stav.sada.pouzitelne.size}"
                }
            }
            cast("Pokrok") {
                val historie = repozitar.historie.first()
                val testy = repozitar.hotoveTesty.first()
                val rozdelane = repozitar.rozdelanaUceni.first() + listOfNotNull(repozitar.rozdelanyTest.first())
                buildString {
                    appendLine("Odpovědí ${historie.size}, hotových testů ${testy.size}")
                    rozdelane.forEach {
                        appendLine("Rozdělané: ${it.rezim} ${it.druh} č. ${it.id}, otázek ${it.otazky.size}, pozice ${it.pozice}")
                    }
                    historie.takeLast(POSLEDNICH).forEach {
                        appendLine("${Instant.ofEpochMilli(it.cas)} ${it.otazkaId} volba ${it.zvolena} ${it.rezim} č. ${it.sezeniId}")
                    }
                }
            }
        }
        cast("Pády") { denik.vypisPadu().ifBlank { "Žádné" } }
        cast("Jak systém aplikaci ukončil") { ukonceni(context) }
        cast("Události") { denik.vypisUdalosti().ifBlank { "Žádné" } }
    }
}

private suspend fun StringBuilder.cast(nazev: String, obsah: suspend () -> String) {
    val text = try {
        withTimeout(3_000) { obsah() }
    } catch (e: Exception) {
        // Vypršení limitu i zavřená databáze hlásí zrušení. Skončit se má, jen když zrušili nás.
        currentCoroutineContext().ensureActive()
        "Nejde zjistit: $e"
    }
    append("== $nazev ==\n").append(text.trimEnd()).append("\n\n")
}

/** Zamrznutí a ukončení systémem se do deníku samy nezapíšou, Android 11+ si je ale pamatuje. */
private fun ukonceni(context: Context): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "Umí až Android 11"
    val zaznamy = context.getSystemService(ActivityManager::class.java)
        .getHistoricalProcessExitReasons(context.packageName, 0, 5)
    return zaznamy.joinToString("\n") { z ->
        val duvod = when (z.reason) {
            ApplicationExitInfo.REASON_ANR -> "zamrznutí"
            ApplicationExitInfo.REASON_CRASH -> "pád"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "pád nativního kódu"
            ApplicationExitInfo.REASON_LOW_MEMORY -> "málo paměti"
            ApplicationExitInfo.REASON_USER_REQUESTED -> "zavřela uživatelka"
            else -> "důvod ${z.reason}"
        }
        val vypis = if (z.reason == ApplicationExitInfo.REASON_ANR) {
            z.traceInputStream?.bufferedReader()?.use { it.readText().take(NEJDELSI_ZAMRZNUTI) }.orEmpty()
        } else {
            ""
        }
        "${Instant.ofEpochMilli(z.timestamp)} $duvod ${z.description.orEmpty()}\n$vypis".trimEnd()
    }.ifBlank { "Žádný záznam" }
}
