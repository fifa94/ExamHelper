package cz.uz.trener.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.uz.trener.data.Repozitar
import cz.uz.trener.data.StavBanky
import cz.uz.trener.domain.Navrh
import cz.uz.trener.domain.OTAZEK_V_DAVCE
import cz.uz.trener.domain.Otazka
import cz.uz.trener.domain.exportNavrhu
import cz.uz.trener.domain.prectiNavrhy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Jak dopadlo srovnání s klíčem. Pořadí je i pořadí v seznamu. */
enum class Shoda { JINAK, NEROZHODL, SOUHLASI }

data class PolozkaNavrhu(val otazka: Otazka, val navrh: Navrh) {
    val shoda: Shoda
        get() = when (navrh.nova) {
            null -> Shoda.NEROZHODL
            otazka.spravna -> Shoda.SOUHLASI
            else -> Shoda.JINAK
        }
}

data class StavNavrhu(
    val polozky: List<PolozkaNavrhu>,
    val celkem: Int,
    /** Otázky do další dávky, tedy ty, ke kterým odpověď z chatu ještě není. */
    val davka: List<Otazka>,
)

data class ZpravaVlozeni(val pocty: Map<Shoda, Int>, val chyby: List<String>)

class NavrhyViewModel(private val repozitar: Repozitar) : ViewModel() {
    val stav: StateFlow<StavNavrhu?> =
        combine(repozitar.banka.stav.filterIsInstance<StavBanky.Pripravena>(), repozitar.navrhy) { banka, navrhy ->
            val podleId = navrhy.associateBy { it.otazkaId }
            val otazky = banka.sada.otazky
            StavNavrhu(
                polozky = otazky.mapNotNull { o -> podleId[o.id]?.let { PolozkaNavrhu(o, it) } }.sortedBy { it.shoda },
                celkem = otazky.size,
                davka = otazky.filter { it.id !in podleId }.take(OTAZEK_V_DAVCE),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _zprava = MutableStateFlow<ZpravaVlozeni?>(null)
    val zprava: StateFlow<ZpravaVlozeni?> = _zprava.asStateFlow()

    fun vloz(text: String, kopirovane: Set<String>) {
        viewModelScope.launch {
            val otazky = repozitar.banka.sada().otazky
            val vysledek = prectiNavrhy(text, otazky, kopirovane)
            repozitar.ulozNavrhy(vysledek.navrhy)
            val podleId = otazky.associateBy { it.id }
            _zprava.value = ZpravaVlozeni(
                vysledek.navrhy.groupingBy { PolozkaNavrhu(podleId.getValue(it.otazkaId), it).shoda }.eachCount(),
                vysledek.chyby,
            )
        }
    }

    fun smaz(otazkaId: String) {
        viewModelScope.launch { repozitar.smazNavrh(otazkaId) }
    }

    fun exportuj(hotovo: (String) -> Unit) {
        viewModelScope.launch {
            hotovo(exportNavrhu(repozitar.banka.sada(), repozitar.navrhy.first(), repozitar.hodiny()))
        }
    }
}
