package cz.uz.trener.ui

import cz.uz.trener.data.Repozitar
import cz.uz.trener.data.Sezeni
import cz.uz.trener.domain.DokoncenyTest
import cz.uz.trener.domain.Kariera
import cz.uz.trener.domain.Odpoved
import cz.uz.trener.domain.Odmena
import cz.uz.trener.domain.Sada
import cz.uz.trener.domain.StavUceni
import cz.uz.trener.domain.VysledekTestu
import cz.uz.trener.domain.kariera
import cz.uz.trener.domain.odmena
import cz.uz.trener.domain.vyhodnotTest
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Výsledek se vždy počítá z aktuálního klíče, uložený slouží jen k poznání změny. */
data class HotovyTest(
    val sezeniId: Long,
    val zacatek: Long,
    val konec: Long,
    val vysledek: VysledekTestu,
    val upraveny: Boolean,
)

fun Sezeni.hotovy(odpovedi: List<Odpoved>, sada: Sada): HotovyTest {
    val vysledek = vyhodnotTest(odpovedi, sada.klic)
    return HotovyTest(id, zacatek, konec ?: zacatek, vysledek, upraveny = vysledek.spravne != spravne)
}

/** Všechno, co ségra zatím udělala. Testy jsou od nejnovějšího. */
data class Prubeh(val sada: Sada, val testy: List<HotovyTest>, val historie: List<Odpoved>) {
    val stavUceni get() = StavUceni(sada.otazky, historie)

    fun kariera(): Kariera = kariera(
        stavUceni,
        testy.map { DokoncenyTest(it.zacatek, it.vysledek) },
        sada.okruhy,
        ZoneId.systemDefault(),
    )

    /** Odznaky a povýšení získané právě tímto sezením. Vyjde stejně i při pozdějším otevření výsledku. */
    fun odmenaZaSezeni(id: Long): Odmena {
        val konec = testy.find { it.sezeniId == id }?.konec
            ?: historie.filter { it.sezeniId == id }.maxOfOrNull { it.cas }
            ?: return Odmena()
        val po = copy(
            testy = testy.filter { it.konec <= konec },
            historie = historie.filter { it.cas <= konec },
        )
        val pred = po.copy(
            testy = po.testy.filter { it.sezeniId != id },
            historie = po.historie.filter { it.sezeniId != id },
        )
        return odmena(pred.kariera(), po.kariera())
    }
}

val Repozitar.prubeh: Flow<Prubeh>
    get() = combine(hotoveTesty, historie) { testy, historie ->
        val sada = banka.sada()
        val podleSezeni = historie.groupBy { it.sezeniId }
        Prubeh(
            sada = sada,
            // Oba dotazy se obnovují zvlášť, test bez odpovědí se proto na okamžik vynechá.
            testy = testy.mapNotNull { test -> podleSezeni[test.id]?.let { test.hotovy(it, sada) } },
            historie = historie,
        )
    }
