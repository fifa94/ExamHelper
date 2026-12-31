package cz.uz.trener.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.uz.trener.data.DruhUceni
import cz.uz.trener.data.Repozitar
import cz.uz.trener.domain.Jistota
import cz.uz.trener.domain.Kancelar
import cz.uz.trener.domain.Odpoved
import cz.uz.trener.domain.Odmena
import cz.uz.trener.domain.Otazka
import cz.uz.trener.domain.Rezim
import cz.uz.trener.domain.jeSpravne
import cz.uz.trener.domain.poradiMoznosti
import cz.uz.trener.domain.vratChybu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface StavObrazovkyUceni {
    data object Nacita : StavObrazovkyUceni

    data class Dotaz(
        val otazka: Otazka,
        /** Pořadí možností na obrazovce, hodnoty jsou původní čísla možností. */
        val poradi: List<Int>,
        val cislo: Int,
        val celkem: Int,
        /** Původní číslo vybrané možnosti. */
        val vybrana: Int? = null,
        val vyhodnoceno: Boolean = false,
        /** Kolik odpovědí v řadě včetně této bylo správně. Plní se až po vyhodnocení. */
        val serie: Int = 0,
        val druh: DruhUceni = DruhUceni.BEZNE,
    ) : StavObrazovkyUceni {
        val spravne: Boolean get() = vybrana == otazka.spravna
    }

    data class Souhrn(
        val napoprve: Int,
        val celkem: Int,
        val chyby: List<Otazka>,
        /** true = učení právě skončilo, slaví se jen tehdy. */
        val prave: Boolean,
        val odmena: Odmena = Odmena(),
        val druh: DruhUceni = DruhUceni.BEZNE,
        val kancelar: Kancelar = Kancelar(0),
    ) : StavObrazovkyUceni
}

class UceniViewModel(
    private val sezeniId: Long,
    private val repozitar: Repozitar,
) : ViewModel() {
    private val _stav = MutableStateFlow<StavObrazovkyUceni>(StavObrazovkyUceni.Nacita)
    val stav: StateFlow<StavObrazovkyUceni> = _stav.asStateFlow()

    private var otazky: Map<String, Otazka> = emptyMap()
    private var klic: Map<String, Int> = emptyMap()
    private var fronta: List<String> = emptyList()
    private val odpovedi = mutableListOf<Odpoved>()
    private var zobrazeno = 0L
    private var zaklada = false
    private var druh = DruhUceni.BEZNE

    init {
        viewModelScope.launch {
            val sada = repozitar.banka.sada()
            otazky = sada.pouzitelne.associateBy { it.id }
            klic = sada.klic
            repozitar.pockejNaZapisy()
            val sezeni = repozitar.sezeni(sezeniId)
            sezeni?.let { druh = it.druh }
            odpovedi += repozitar.odpovediSezeni(sezeniId)
            // Otázka mohla mezitím ze sady zmizet, zbytek fronty proto projde filtrem.
            val ulozena = sezeni?.otazky.orEmpty()
            fronta = ulozena.take(odpovedi.size) + ulozena.drop(odpovedi.size).filter { it in otazky }
            if (sezeni == null || sezeni.konec != null) ukazSouhrn(prave = false) else ukazDalsi()
        }
    }

    fun vyber(moznost: Int) {
        val dotaz = _stav.value as? StavObrazovkyUceni.Dotaz ?: return
        if (!dotaz.vyhodnoceno) _stav.value = dotaz.copy(vybrana = moznost)
    }

    fun potvrd(jistota: Jistota) {
        val dotaz = _stav.value as? StavObrazovkyUceni.Dotaz ?: return
        val vybrana = dotaz.vybrana ?: return
        if (dotaz.vyhodnoceno) return

        val ted = repozitar.hodiny()
        val odpoved = Odpoved(
            otazkaId = dotaz.otazka.id,
            zvolena = vybrana,
            cas = ted,
            trvaniMs = (ted - zobrazeno).coerceAtLeast(0),
            jistota = jistota,
            rezim = Rezim.UCENI,
            sezeniId = sezeniId,
        )
        if (!odpoved.jeSpravne(klic)) fronta = vratChybu(fronta, odpovedi.size, repozitar.random)
        odpovedi += odpoved
        val novaFronta = fronta
        repozitar.zapis { ulozOdpovedUceni(odpoved, novaFronta) }
        _stav.value = dotaz.copy(
            vyhodnoceno = true,
            celkem = novaFronta.size,
            serie = odpovedi.takeLastWhile { it.jeSpravne(klic) }.size,
        )
    }

    fun dalsi() {
        val dotaz = _stav.value as? StavObrazovkyUceni.Dotaz ?: return
        if (dotaz.vyhodnoceno) ukazDalsi()
    }

    fun procvicChyby(hotovo: (Long) -> Unit) {
        val souhrn = _stav.value as? StavObrazovkyUceni.Souhrn ?: return
        if (zaklada) return
        zaklada = true
        viewModelScope.launch {
            repozitar.zacniUceni(souhrn.chyby.map { it.id })?.let(hotovo)
            zaklada = false
        }
    }

    private fun ukazDalsi() {
        val misto = odpovedi.size
        val otazka = fronta.getOrNull(misto)?.let { otazky[it] }
        if (otazka == null) {
            repozitar.zapis { dokonciUceni(sezeniId) }
            ukazSouhrn(prave = odpovedi.isNotEmpty())
            return
        }
        zobrazeno = repozitar.hodiny()
        _stav.value = StavObrazovkyUceni.Dotaz(
            otazka = otazka,
            poradi = poradiMoznosti(sezeniId, misto),
            cislo = misto + 1,
            celkem = fronta.size,
            druh = druh,
        )
    }

    private fun ukazSouhrn(prave: Boolean) {
        val prvni = odpovedi.distinctBy { it.otazkaId }
        val chyby = prvni.filter { !it.jeSpravne(klic) }
        val souhrn = StavObrazovkyUceni.Souhrn(
            napoprve = prvni.size - chyby.size,
            celkem = prvni.size,
            chyby = chyby.mapNotNull { otazky[it.otazkaId] },
            prave = prave,
            druh = druh,
        )
        _stav.value = souhrn
        // Souhrn se ukáže hned, odznaky se doplní, až se uloží poslední odpověď.
        viewModelScope.launch {
            repozitar.pockejNaZapisy()
            val prubeh = repozitar.prubeh.first()
            _stav.value = withContext(Dispatchers.Default) {
                souhrn.copy(
                    odmena = prubeh.odmenaZaSezeni(sezeniId),
                    kancelar = prubeh.postup(repozitar.hodiny()).kancelar,
                )
            }
        }
    }
}
