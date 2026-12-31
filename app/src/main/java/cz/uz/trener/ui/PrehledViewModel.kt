package cz.uz.trener.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.uz.trener.data.Repozitar
import cz.uz.trener.domain.Kancelar
import cz.uz.trener.domain.Odmena
import cz.uz.trener.domain.Otazka
import cz.uz.trener.domain.Postup
import cz.uz.trener.domain.StavOtazky
import cz.uz.trener.domain.UspesnostOkruhu
import cz.uz.trener.domain.jeSpravne
import cz.uz.trener.domain.stavyOtazek
import cz.uz.trener.domain.uspesnostOkruhu
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RadekOkruhu(val nazev: String, val uspesnost: UspesnostOkruhu)

data class StavPrehledu(
    val testy: List<HotovyTest>,
    val okruhy: List<RadekOkruhu>,
    val pocty: Map<StavOtazky, Int>,
    val postup: Postup,
)

class PrehledViewModel(repozitar: Repozitar) : ViewModel() {
    val stav: StateFlow<StavPrehledu?> = repozitar.prubeh.map { prubeh ->
        StavPrehledu(
            testy = prubeh.testy,
            okruhy = uspesnostOkruhu(prubeh.stavUceni, ZoneId.systemDefault())
                .map { RadekOkruhu(prubeh.sada.nazevOkruhu(it.okruh), it) },
            pocty = stavyOtazek(prubeh.stavUceni).values.groupingBy { it }.eachCount(),
            postup = prubeh.postup(repozitar.hodiny()),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** Pro obrazovky Odznaky a Kancelář. */
class PostupViewModel(repozitar: Repozitar) : ViewModel() {
    val stav: StateFlow<Postup?> = repozitar.prubeh.map { it.postup(repozitar.hodiny()) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

data class ChybaVTestu(val otazka: Otazka, val zvolena: Int?)

data class StavVysledku(
    val test: HotovyTest,
    val okruhy: List<RadekOkruhu>,
    val chyby: List<ChybaVTestu>,
    val odmena: Odmena = Odmena(),
    val kancelar: Kancelar = Kancelar(0),
)

class VysledekViewModel(private val sezeniId: Long, private val repozitar: Repozitar) : ViewModel() {
    val stav: StateFlow<StavVysledku?> = repozitar.prubeh.map(::sestav)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var zaklada = false

    private fun sestav(prubeh: Prubeh): StavVysledku? {
        val test = prubeh.testy.find { it.sezeniId == sezeniId } ?: return null
        val sada = prubeh.sada
        val podleId = sada.otazky.associateBy { it.id }
        val odpovedi = prubeh.historie.filter { it.sezeniId == sezeniId && it.otazkaId in podleId }
        return StavVysledku(
            test = test,
            okruhy = odpovedi
                .groupBy { podleId.getValue(it.otazkaId).okruh }
                .toSortedMap()
                .map { (okruh, seznam) ->
                    RadekOkruhu(
                        sada.nazevOkruhu(okruh),
                        UspesnostOkruhu(okruh, seznam.count { it.jeSpravne(sada.klic) }, seznam.size),
                    )
                },
            chyby = odpovedi
                .filter { !it.jeSpravne(sada.klic) }
                .map { ChybaVTestu(podleId.getValue(it.otazkaId), it.zvolena) },
            odmena = prubeh.odmenaZaSezeni(sezeniId),
            kancelar = prubeh.postup(repozitar.hodiny()).kancelar,
        )
    }

    fun procvicChyby(hotovo: (Long) -> Unit) {
        val chyby = stav.value?.chyby?.filter { it.otazka.spravna != null }.orEmpty()
        if (zaklada || chyby.isEmpty()) return
        zaklada = true
        viewModelScope.launch {
            repozitar.zacniUceni(chyby.map { it.otazka.id })?.let(hotovo)
            zaklada = false
        }
    }
}
