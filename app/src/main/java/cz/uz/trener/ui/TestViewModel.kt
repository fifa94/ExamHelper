package cz.uz.trener.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.uz.trener.data.Repozitar
import cz.uz.trener.domain.Odpoved
import cz.uz.trener.domain.Otazka
import cz.uz.trener.domain.Rezim
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Stav schválně nenese nic o správnosti kromě samotných otázek, obrazovka ji nesmí ukázat. */
sealed interface StavTestu {
    data object Nacita : StavTestu

    data class Bezi(
        val sezeniId: Long,
        val otazky: List<Otazka>,
        val pozice: Int,
        /** ID otázky a původní číslo zvolené možnosti. */
        val odpovedi: Map<String, Int>,
        val oznacene: Set<String>,
        val zbyvaMs: Long,
    ) : StavTestu {
        val otazka: Otazka get() = otazky[pozice]
    }

    data object Odevzdano : StavTestu
}

/**
 * Ostrý test. V databázi je čas konce, ne zbývající sekundy, a každá odpověď se ukládá hned.
 * Po ukončení aplikace systémem se proto test obnoví se správným časem.
 */
class TestViewModel(
    private val sezeniId: Long,
    private val repozitar: Repozitar,
) : ViewModel() {
    private val _stav = MutableStateFlow<StavTestu>(StavTestu.Nacita)
    val stav: StateFlow<StavTestu> = _stav.asStateFlow()

    private var limitDo = 0L
    private var zobrazeno = 0L
    private val trvani = mutableMapOf<String, Long>()
    private var odevzdava = false

    init {
        viewModelScope.launch {
            nacti()
            odpocitavej()
        }
    }

    private suspend fun nacti() {
        val podleId = repozitar.banka.sada().otazky.associateBy { it.id }
        repozitar.pockejNaZapisy()
        val sezeni = repozitar.sezeni(sezeniId)
        val limit = sezeni?.limitDo
        if (sezeni == null || limit == null || sezeni.konec != null) {
            _stav.value = StavTestu.Odevzdano
            return
        }
        val otazky = sezeni.otazky.mapNotNull { podleId[it] }
        if (otazky.isEmpty()) {
            odevzdej()
            return
        }
        val ulozene = repozitar.odpovediSezeni(sezeniId)
        ulozene.forEach { trvani[it.otazkaId] = it.trvaniMs }
        limitDo = limit
        zobrazeno = repozitar.hodiny()
        _stav.value = StavTestu.Bezi(
            sezeniId = sezeniId,
            otazky = otazky,
            pozice = sezeni.pozice.coerceIn(otazky.indices),
            odpovedi = ulozene.mapNotNull { o -> o.zvolena?.let { o.otazkaId to it } }.toMap(),
            oznacene = sezeni.oznacene.toSet(),
            zbyvaMs = limit - zobrazeno,
        )
    }

    /** Zbývající čas se vždy počítá z hodin, takže nevadí pauza na pozadí ani uspání telefonu. */
    private suspend fun odpocitavej() {
        while (_stav.value is StavTestu.Bezi) {
            val zbyva = limitDo - repozitar.hodiny()
            if (zbyva <= 0) {
                odevzdej()
                return
            }
            zmen { it.copy(zbyvaMs = zbyva) }
            delay((zbyva % 1_000).coerceAtLeast(100))
        }
    }

    fun vyber(moznost: Int) {
        val bezi = _stav.value as? StavTestu.Bezi ?: return
        val ted = repozitar.hodiny()
        if (ted >= limitDo || odevzdava) return odevzdej()

        val id = bezi.otazka.id
        pripoctiCas(id, ted)
        val odpoved = Odpoved(
            otazkaId = id,
            zvolena = moznost,
            cas = ted,
            trvaniMs = trvani.getValue(id),
            jistota = null,
            rezim = Rezim.TEST,
            sezeniId = sezeniId,
        )
        repozitar.zapis { ulozOdpovedTestu(odpoved) }
        zmen { it.copy(odpovedi = it.odpovedi + (id to moznost)) }
    }

    fun jdiNa(pozice: Int) {
        val bezi = _stav.value as? StavTestu.Bezi ?: return
        if (pozice !in bezi.otazky.indices || pozice == bezi.pozice) return
        pripoctiCas(bezi.otazka.id, repozitar.hodiny())
        zmen { it.copy(pozice = pozice) }
        ulozMisto()
    }

    fun prepniOznaceni() {
        zmen {
            val id = it.otazka.id
            it.copy(oznacene = if (id in it.oznacene) it.oznacene - id else it.oznacene + id)
        }
        ulozMisto()
    }

    fun odevzdej() {
        if (odevzdava) return
        odevzdava = true
        viewModelScope.launch {
            // Zápisy jdou po řadě, takže před odevzdáním doběhnou všechny odpovědi.
            repozitar.zapis { odevzdejTest(sezeniId) }.join()
            _stav.value = StavTestu.Odevzdano
        }
    }

    private fun pripoctiCas(id: String, ted: Long) {
        trvani[id] = (trvani[id] ?: 0) + (ted - zobrazeno).coerceAtLeast(0)
        zobrazeno = ted
    }

    private fun ulozMisto() {
        val bezi = _stav.value as? StavTestu.Bezi ?: return
        repozitar.zapis { ulozMistoTestu(sezeniId, bezi.pozice, bezi.oznacene) }
    }

    private fun zmen(uprav: (StavTestu.Bezi) -> StavTestu.Bezi) {
        _stav.update { if (it is StavTestu.Bezi) uprav(it) else it }
    }
}
