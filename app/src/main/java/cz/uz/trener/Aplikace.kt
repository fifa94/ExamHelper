package cz.uz.trener

import android.app.Application
import cz.uz.trener.data.Banka
import cz.uz.trener.data.Databaze
import cz.uz.trener.data.Nastaveni
import cz.uz.trener.data.Repozitar
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class Aplikace : Application() {
    lateinit var repozitar: Repozitar
        private set

    lateinit var nastaveni: Nastaveni
        private set

    override fun onCreate() {
        super.onCreate()
        nastaveni = Nastaveni(this)
        // Jedno vlákno, aby se zápisy spouštěly přesně v pořadí, v jakém vznikly.
        val rozsah = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
        repozitar = Repozitar(
            db = Databaze.otevri(this),
            banka = Banka(rozsah) { assets.open("questions.json").bufferedReader().use { it.readText() } },
            rozsah = rozsah,
            hodiny = System::currentTimeMillis,
            random = Random.Default,
        )
    }
}
