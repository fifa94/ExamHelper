package cz.uz.trener.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.uz.trener.data.Repozitar
import cz.uz.trener.data.Sezeni
import cz.uz.trener.data.StavBanky
import cz.uz.trener.domain.Kariera
import cz.uz.trener.domain.POCET_V_TESTU
import cz.uz.trener.domain.StavOtazky
import cz.uz.trener.domain.VYCHOZI_DAVKA
import cz.uz.trener.domain.stavyOtazek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BeziciTest(val sezeniId: Long, val zbyvaMs: Long)

sealed interface StavUvodu {
    data object Nacita : StavUvodu

    data class Chyba(val duvody: List<String>) : StavUvodu

    data class Pripraveno(
        val otazekVSade: Int,
        val pocty: Map<StavOtazky, Int>,
        val kariera: Kariera,
        val rozdelaneUceni: Long? = null,
        val bezici: BeziciTest? = null,
    ) : StavUvodu {
        val sKlicem: Int get() = pocty.values.sum()
        val jdeUcit: Boolean get() = sKlicem > 0
        val jdeTest: Boolean get() = sKlicem >= POCET_V_TESTU
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class UvodViewModel(private val repozitar: Repozitar) : ViewModel() {
    val stav: StateFlow<StavUvodu> = repozitar.banka.stav.flatMapLatest { banka ->
        when (banka) {
            StavBanky.Nacita -> flowOf(StavUvodu.Nacita)
            is StavBanky.Chyba -> flowOf(StavUvodu.Chyba(banka.duvody))
            is StavBanky.Pripravena -> pripraveno()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StavUvodu.Nacita)

    private var zaklada = false

    private fun pripraveno(): Flow<StavUvodu> {
        // Odpočet tiká každou sekundu, statistiky se proto počítají zvlášť jen po změně historie.
        val zaklad = repozitar.prubeh.map { prubeh ->
            StavUvodu.Pripraveno(
                otazekVSade = prubeh.sada.otazky.size,
                pocty = stavyOtazek(prubeh.stavUceni).values.groupingBy { it }.eachCount(),
                kariera = prubeh.kariera(),
            )
        }.flowOn(Dispatchers.Default)
        return combine(
            zaklad,
            repozitar.rozdelaneUceni,
            repozitar.rozdelanyTest.flatMapLatest(::odpocet),
        ) { stav, rozdelane, bezici -> stav.copy(rozdelaneUceni = rozdelane?.id, bezici = bezici) }
    }

    /** Test, kterému mezitím vypršel čas, se odevzdá i bez otevření jeho obrazovky. */
    private fun odpocet(test: Sezeni?): Flow<BeziciTest?> = flow {
        val limit = test?.limitDo
        if (limit == null) {
            emit(null)
            return@flow
        }
        while (true) {
            val zbyva = limit - repozitar.hodiny()
            if (zbyva <= 0) break
            emit(BeziciTest(test.id, zbyva))
            delay((zbyva % 1_000).coerceAtLeast(100))
        }
        repozitar.zapis { odevzdejTest(test.id) }.join()
        emit(null)
    }

    fun zacniUceni(hotovo: (Long) -> Unit) = zaloz(hotovo) {
        repozitar.zacniUceni(repozitar.stavUceni.first(), VYCHOZI_DAVKA)
    }

    fun zacniTest(hotovo: (Long) -> Unit) = zaloz(hotovo) { repozitar.zacniTest() }

    /** Dvojité klepnutí nesmí založit dvě sezení. */
    private fun zaloz(hotovo: (Long) -> Unit, vytvor: suspend () -> Long?) {
        if (zaklada) return
        zaklada = true
        viewModelScope.launch {
            try {
                vytvor()?.let(hotovo)
            } finally {
                zaklada = false
            }
        }
    }
}
