package cz.uz.trener.data

import cz.uz.trener.domain.Sada
import cz.uz.trener.domain.VysledekKontroly
import cz.uz.trener.domain.zkontrolujSadu
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface StavBanky {
    data object Nacita : StavBanky
    data class Pripravena(val sada: Sada) : StavBanky
    data class Chyba(val duvody: List<String>) : StavBanky
}

/** Drží otázky v paměti. Načtou se jednou při startu. */
class Banka(rozsah: CoroutineScope, precti: () -> String) {
    private val _stav = MutableStateFlow<StavBanky>(StavBanky.Nacita)
    val stav: StateFlow<StavBanky> = _stav.asStateFlow()

    init {
        rozsah.launch {
            _stav.value = try {
                when (val vysledek = zkontrolujSadu(precti(), soucasnaVerze = 0)) {
                    is VysledekKontroly.Uspech -> StavBanky.Pripravena(vysledek.sada)
                    is VysledekKontroly.Neuspech -> StavBanky.Chyba(vysledek.chyby)
                }
            } catch (e: IOException) {
                StavBanky.Chyba(listOf("Soubor s otázkami se nepodařilo přečíst: ${e.message}"))
            }
        }
    }

    /** Počká, až budou otázky načtené. */
    suspend fun sada(): Sada = stav.filterIsInstance<StavBanky.Pripravena>().first().sada
}
