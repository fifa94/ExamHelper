package cz.uz.trener.data

import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val NEJDELSI_SOUBOR = 64_000
private const val NEJDELSI_VYPIS = 16_000

/** Pád do deseti sekund od spuštění: uživatelka by se k nahlášení nemusela vůbec dostat. */
private const val START_MS = 10_000L

/**
 * Deník událostí a pádů v souborech, bez databáze, aby fungoval, i když selže ona.
 * Chyba při zápisu se polyká: deník nesmí aplikaci nikdy shodit.
 */
class Denik(private val slozka: File, private val hodiny: () -> Long) {
    private val spusteno = hodiny()
    private val udalosti = File(slozka, "udalosti.txt")
    private val pady = File(slozka, "pady.txt")
    private val znackaNovy = File(slozka, "novy-pad")
    private val znackaStart = File(slozka, "pad-pri-startu")

    private val _novyPad = MutableStateFlow(znackaNovy.exists())

    /** Aplikace spadla a uživatelka to ještě neposlala ani nezahodila. */
    val novyPad: StateFlow<Boolean> = _novyPad.asStateFlow()

    val padaPriStartu: Boolean get() = znackaStart.exists()

    fun zapis(udalost: String) = pripis(udalosti, "${cas()} $udalost\n")

    fun chyba(kde: String, chyba: Throwable) =
        zapis("CHYBA $kde: ${chyba.stackTraceToString().take(NEJDELSI_VYPIS)}")

    /** Volá se těsně před koncem procesu, proto se zapisuje hned a na stejném vlákně. */
    fun pad(vlakno: String, chyba: Throwable) {
        pripis(pady, "${cas()} vlákno $vlakno\n${chyba.stackTraceToString().take(NEJDELSI_VYPIS)}\n")
        zapis("PÁD ${chyba.javaClass.name}")
        bezpecne { znackaNovy.createNewFile() }
        if (hodiny() - spusteno < START_MS) bezpecne { znackaStart.createNewFile() }
        _novyPad.value = true
    }

    /** Výpis pádu zůstane pro pozdější hlášení, jen se na něj přestane upozorňovat. */
    fun vyrizeno() {
        bezpecne { znackaNovy.delete() }
        _novyPad.value = false
    }

    fun zkusitZnovu() {
        bezpecne { znackaStart.delete() }
    }

    fun vypisUdalosti(): String = precti(udalosti)

    fun vypisPadu(): String = precti(pady)

    /** Pád zapíše a předá dál, takže ho systém ukončí jako obvykle. */
    fun hlidejPady() {
        val puvodni = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { vlakno, chyba ->
            pad(vlakno.name, chyba)
            puvodni?.uncaughtException(vlakno, chyba)
        }
    }

    private fun cas() = FORMAT.format(Instant.ofEpochMilli(hodiny()).atZone(ZoneId.systemDefault()))

    private fun precti(soubor: File): String = synchronized(this) {
        try {
            if (soubor.exists()) soubor.readText() else ""
        } catch (e: IOException) {
            "Nejde přečíst: ${e.message}"
        }
    }

    private fun pripis(soubor: File, text: String) = synchronized(this) {
        bezpecne {
            slozka.mkdirs()
            // Starší polovina se zahodí, soubor tak neroste donekonečna.
            if (soubor.length() > NEJDELSI_SOUBOR) soubor.writeText(soubor.readText().takeLast(NEJDELSI_SOUBOR / 2))
            soubor.appendText(text)
        }
    }

    private inline fun bezpecne(blok: () -> Unit) {
        try {
            blok()
        } catch (_: IOException) {
            // Plné úložiště a podobně. Není kam to nahlásit.
        }
    }

    private companion object {
        val FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
    }
}
