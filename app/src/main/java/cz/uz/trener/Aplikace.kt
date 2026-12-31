package cz.uz.trener

import android.app.Application
import cz.uz.trener.data.Banka
import cz.uz.trener.data.Databaze
import cz.uz.trener.data.Denik
import cz.uz.trener.data.Nastaveni
import cz.uz.trener.data.Repozitar
import cz.uz.trener.data.StavBanky
import cz.uz.trener.data.Zvuky
import cz.uz.trener.domain.Hlasky
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Všechno, co aplikace potřebuje k běhu. */
class Sluzby(aplikace: Application, denik: Denik) {
    // Jedno vlákno, aby se zápisy spouštěly přesně v pořadí, v jakém vznikly.
    private val rozsah = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    val nastaveni = Nastaveni(aplikace)
    val repozitar = Repozitar(
        db = Databaze.otevri(aplikace),
        banka = Banka(rozsah) { aplikace.precti("questions.json") },
        rozsah = rozsah,
        hodiny = System::currentTimeMillis,
        random = Random.Default,
    )
    val zvuky = Zvuky(aplikace, rozsah)
    val hlasky: Hlasky by lazy { Hlasky.nacti(aplikace.precti("hlasky.json")) }

    init {
        rozsah.launch {
            val stav = repozitar.banka.stav.first { it != StavBanky.Nacita }
            if (stav is StavBanky.Chyba) denik.zapis("CHYBA otázky: ${stav.duvody.joinToString(" ")}")
        }
    }

    private fun Application.precti(soubor: String): String =
        assets.open(soubor).bufferedReader().use { it.readText() }
}

class Aplikace : Application() {
    lateinit var denik: Denik
        private set

    /** null = aplikace minule spadla hned po startu, běží jen obrazovka s hlášením. */
    var sluzby: Sluzby? = null
        private set

    override fun onCreate() {
        super.onCreate()
        // Deník první, ať zachytí i pád při spouštění zbytku.
        denik = Denik(File(filesDir, "denik"), System::currentTimeMillis)
        denik.hlidejPady()
        denik.zapis("Start ${BuildConfig.VERSION_NAME}${if (denik.padaPriStartu) ", nouzový režim" else ""}")
        if (!denik.padaPriStartu) sluzby = Sluzby(this, denik)
    }

    fun zkusitZnovu() {
        denik.zkusitZnovu()
        if (sluzby == null) sluzby = Sluzby(this, denik)
    }
}
