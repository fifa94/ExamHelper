package cz.uz.trener.domain

import kotlin.random.Random

const val VYCHOZI_DAVKA = 20

/** Za kolik dalších otázek se chyba v sezení vrátí. */
val ODSTUP_CHYBY = 5..10

/** Pořadí hodnot je zároveň pořadí, ve kterém se otázky vybírají k učení. */
enum class StavOtazky { CHYBA, NEJISTA, NEVIDENA, UMIM }

/** Stav otázky určuje poslední odpověď, správnost se počítá z aktuálního klíče. */
fun stavyOtazek(stav: StavUceni): Map<String, StavOtazky> {
    val klic = stav.otazky.mapNotNull { o -> o.spravna?.let { o.id to it } }.toMap()
    val posledni = stav.historie.sortedBy { it.cas }.associateBy { it.otazkaId }
    return stav.otazky.filter { it.spravna != null }.associate { otazka ->
        val odpoved = posledni[otazka.id]
        otazka.id to when {
            odpoved == null -> StavOtazky.NEVIDENA
            !odpoved.jeSpravne(klic) -> StavOtazky.CHYBA
            odpoved.jistota == Jistota.NEJISTA -> StavOtazky.NEJISTA
            else -> StavOtazky.UMIM
        }
    }
}

/**
 * Jednoduché pravidlo první verze: chyby, nejisté, neviděné a nakonec to, co už umí.
 * Uvnitř skupiny rozhoduje náhoda. [ted] využije až plánování FSRS v etapě 3.
 */
fun vyberOtazky(stav: StavUceni, pocet: Int, ted: Long, random: Random): List<Otazka> {
    val stavy = stavyOtazek(stav)
    return stav.otazky
        .filter { it.id in stavy }
        .distinctBy { it.id }
        .shuffled(random)
        .sortedBy { stavy.getValue(it.id) }
        .take(pocet)
}

/** Na co se cvičný test zaměří. */
enum class Zamereni(val stavy: Set<StavOtazky>) {
    SMISENE(StavOtazky.entries.toSet()),
    CHYBY(setOf(StavOtazky.CHYBA, StavOtazky.NEJISTA)),
    NOVE(setOf(StavOtazky.NEVIDENA)),
}

/** Cvičný test z vybraných okruhů. Když otázek není dost, vrátí jich méně. */
fun vyberCvicny(
    stav: StavUceni,
    okruhy: Set<Int>,
    zamereni: Zamereni,
    pocet: Int,
    ted: Long,
    random: Random,
): List<Otazka> {
    val stavy = stavyOtazek(stav)
    return vyberOtazky(stav, Int.MAX_VALUE, ted, random)
        .filter { it.okruh in okruhy && stavy[it.id] in zamereni.stavy }
        .take(pocet)
}

/**
 * Zařadí chybnou otázku z místa [pozice] znovu do fronty tak, aby před ní bylo
 * ještě 5 až 10 dalších. Když jich tolik nezbývá, přijde na konec.
 */
fun vratChybu(fronta: List<String>, pozice: Int, random: Random): List<String> {
    val misto = (pozice + 1 + ODSTUP_CHYBY.random(random)).coerceAtMost(fronta.size)
    return fronta.take(misto) + fronta[pozice] + fronta.drop(misto)
}

/**
 * V jakém pořadí se možnosti ukážou na obrazovce. Hodnoty jsou původní pořadí ze sady.
 * Stejné sezení a místo dá vždy stejné zamíchání, takže přežije otočení i ukončení aplikace.
 */
fun poradiMoznosti(sezeniId: Long, misto: Int): List<Int> =
    (0 until POCET_MOZNOSTI).shuffled(Random(sezeniId * 1_000 + misto))
