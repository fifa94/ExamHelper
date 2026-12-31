package cz.uz.trener.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.uz.trener.data.DruhUceni
import cz.uz.trener.data.Repozitar
import cz.uz.trener.data.Sezeni
import cz.uz.trener.data.StavBanky
import cz.uz.trener.domain.POCET_V_TESTU
import cz.uz.trener.domain.Postup
import cz.uz.trener.domain.StavOtazky
import cz.uz.trener.domain.VYCHOZI_DAVKA
import cz.uz.trener.domain.Zamereni
import cz.uz.trener.domain.den
import cz.uz.trener.domain.stavyOtazek
import cz.uz.trener.domain.vyberCvicny
import java.time.ZoneId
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StavPosty { CEKA, ROZDELANA, HOTOVA }

/** Kolik je v okruhu otázek v kterém stavu, jen ty s klíčem. */
data class NabidkaOkruhu(val id: Int, val nazev: String, val pocty: Map<StavOtazky, Int>)

fun Prubeh.nabidkaOkruhu(): List<NabidkaOkruhu> {
    val stavy = stavyOtazek(stavUceni)
    return sada.pouzitelne.groupBy { it.okruh }.toSortedMap().map { (id, otazky) ->
        NabidkaOkruhu(id, sada.nazevOkruhu(id), otazky.groupingBy { stavy.getValue(it.id) }.eachCount())
    }
}

data class BeziciTest(val sezeniId: Long, val zbyvaMs: Long)

sealed interface StavUvodu {
    data object Nacita : StavUvodu

    data class Chyba(val duvody: List<String>) : StavUvodu

    data class Pripraveno(
        val otazekVSade: Int,
        val okruhy: List<NabidkaOkruhu>,
        val postup: Postup,
        val posta: StavPosty = StavPosty.CEKA,
        /** Nedokončená učení podle druhu, hodnota je ID sezení. */
        val rozdelana: Map<DruhUceni, Long> = emptyMap(),
        /** Vybírá hlášku sovy, mění se jen s novou událostí. */
        val seminko: Long = 0,
        val bezici: BeziciTest? = null,
    ) : StavUvodu {
        val sKlicem: Int get() = okruhy.sumOf { it.pocty.values.sum() }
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
        val zaklad = combine(repozitar.prubeh, repozitar.rozdelanaUceni) { prubeh, rozdelana ->
            val ted = repozitar.hodiny()
            val zona = ZoneId.systemDefault()
            // Včerejší nedokončenou poštu nahradí dnešní.
            val platna = rozdelana.filter {
                it.druh != DruhUceni.POSTA || den(it.zacatek, zona) == den(ted, zona)
            }
            StavUvodu.Pripraveno(
                otazekVSade = prubeh.sada.otazky.size,
                okruhy = prubeh.nabidkaOkruhu(),
                postup = prubeh.postup(ted),
                posta = when {
                    prubeh.postaHotova(ted) -> StavPosty.HOTOVA
                    platna.any { it.druh == DruhUceni.POSTA } -> StavPosty.ROZDELANA
                    else -> StavPosty.CEKA
                },
                rozdelana = platna.associate { it.druh to it.id },
                seminko = den(ted, zona) + prubeh.testy.size + prubeh.posty.size,
            )
        }.flowOn(Dispatchers.Default)
        return combine(zaklad, repozitar.rozdelanyTest.flatMapLatest(::odpocet)) { stav, bezici ->
            stav.copy(bezici = bezici)
        }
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

    fun zacniCvicny(okruhy: Set<Int>, zamereni: Zamereni, pocet: Int, hotovo: (Long) -> Unit) = zaloz(hotovo) {
        val stav = repozitar.stavUceni.first()
        val otazky = vyberCvicny(stav, okruhy, zamereni, pocet, repozitar.hodiny(), repozitar.random)
        repozitar.zacniUceni(otazky.map { it.id })
    }

    fun zacniPostu(hotovo: (Long) -> Unit) = zaloz(hotovo) {
        repozitar.zacniPostu(repozitar.stavUceni.first())
    }

    /** Jen resty, které dnes můžou dostat razítko. */
    fun zacniResty(hotovo: (Long) -> Unit) = zaloz(hotovo) {
        val resty = (stav.value as? StavUvodu.Pripraveno)?.postup?.resty?.naDnes.orEmpty()
        repozitar.zacniUceni(resty.take(VYCHOZI_DAVKA).map { it.otazka.id }, DruhUceni.RESTY)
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
