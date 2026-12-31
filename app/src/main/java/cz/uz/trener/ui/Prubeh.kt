package cz.uz.trener.ui

import cz.uz.trener.data.Repozitar
import cz.uz.trener.data.Sezeni
import cz.uz.trener.domain.DokoncenyTest
import cz.uz.trener.domain.ODPOVEDI_NA_ODMENU
import cz.uz.trener.domain.Odmena
import cz.uz.trener.domain.Odpoved
import cz.uz.trener.domain.Postup
import cz.uz.trener.domain.Sada
import cz.uz.trener.domain.StavUceni
import cz.uz.trener.domain.VysledekTestu
import cz.uz.trener.domain.den
import cz.uz.trener.domain.kancelar
import cz.uz.trener.domain.kariera
import cz.uz.trener.domain.odmena
import cz.uz.trener.domain.resty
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
    val zodpovezeno: Int = vysledek.celkem,
)

private fun Sezeni.hotovy(odpovedi: List<Odpoved>, sada: Sada): HotovyTest {
    val vysledek = vyhodnotTest(odpovedi, sada.klic)
    return HotovyTest(
        sezeniId = id,
        zacatek = zacatek,
        konec = konec ?: zacatek,
        vysledek = vysledek,
        upraveny = vysledek.spravne != spravne,
        zodpovezeno = odpovedi.count { it.zvolena != null },
    )
}

data class DokoncenaPosta(val sezeniId: Long, val dokonceno: Long)

/** Všechno, co ségra zatím udělala. Testy jsou od nejnovějšího. */
data class Prubeh(
    val sada: Sada,
    val testy: List<HotovyTest>,
    val historie: List<Odpoved>,
    val posty: List<DokoncenaPosta>,
) {
    private val zona get() = ZoneId.systemDefault()

    val stavUceni get() = StavUceni(sada.otazky, historie)

    fun postaHotova(ted: Long): Boolean = posty.any { den(it.dokonceno, zona) == den(ted, zona) }

    fun postup(ted: Long): Postup {
        val resty = resty(stavUceni, ted, zona)
        // Prázdně odevzdaný test se počítá do statistik, ale nic se za něj nezíská.
        val poctive = testy.filter { it.zodpovezeno >= ODPOVEDI_NA_ODMENU }
        return Postup(
            kariera = kariera(
                stavUceni,
                poctive.map { DokoncenyTest(it.zacatek, it.vysledek) },
                sada.okruhy,
                zona,
                post = posty.size,
                vyrizenychRestu = resty.vyrizenych,
            ),
            resty = resty,
            kancelar = kancelar(posty.size, resty.vyrizenych, poctive.size),
        )
    }

    private fun doOkamziku(konec: Long, bez: Long? = null) = copy(
        testy = testy.filter { it.konec <= konec && it.sezeniId != bez },
        historie = historie.filter { it.cas <= konec && it.sezeniId != bez },
        posty = posty.filter { it.dokonceno <= konec && it.sezeniId != bez },
    )

    /** Co přineslo právě tohle sezení. Vyjde stejně i při pozdějším otevření výsledku. */
    fun odmenaZaSezeni(id: Long): Odmena {
        val konec = testy.find { it.sezeniId == id }?.konec
            ?: historie.filter { it.sezeniId == id }.maxOfOrNull { it.cas }
            ?: return Odmena()
        return odmena(pred = doOkamziku(konec, bez = id).postup(konec), po = doOkamziku(konec).postup(konec))
    }
}

val Repozitar.prubeh: Flow<Prubeh>
    get() = combine(hotoveTesty, historie, posty) { testy, historie, posty ->
        val sada = banka.sada()
        val podleSezeni = historie.groupBy { it.sezeniId }
        Prubeh(
            sada = sada,
            // Dotazy se obnovují zvlášť, test bez odpovědí se proto na okamžik vynechá.
            testy = testy.mapNotNull { test -> podleSezeni[test.id]?.let { test.hotovy(it, sada) } },
            historie = historie,
            // Pošta je hotová, až když je zodpovězená celá fronta včetně vrácených chyb.
            posty = posty.mapNotNull { posta ->
                podleSezeni[posta.id]
                    ?.takeIf { it.size >= posta.otazky.size }
                    ?.let { odpovedi -> DokoncenaPosta(posta.id, odpovedi.maxOf { it.cas }) }
            },
        )
    }
