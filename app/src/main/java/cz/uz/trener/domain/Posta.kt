package cz.uz.trener.domain

import kotlin.random.Random

const val OTAZEK_V_POSTE = 5

/**
 * Lehký start dne: dvě, co zlobí, dvě nové a jedna, kterou už umí.
 * Když některá skupina chybí, doplní se podle běžného výběru.
 */
fun vyberPostu(stav: StavUceni, ted: Long, random: Random): List<Otazka> {
    val stavy = stavyOtazek(stav)
    val serazene = vyberOtazky(stav, Int.MAX_VALUE, ted, random)
    fun skupina(vararg hledane: StavOtazky) = serazene.filter { stavy[it.id] in hledane }
    val zaklad = skupina(StavOtazky.CHYBA, StavOtazky.NEJISTA).take(2) +
        skupina(StavOtazky.NEVIDENA).take(2) +
        skupina(StavOtazky.UMIM).take(1)
    return (zaklad + serazene).distinctBy { it.id }.take(OTAZEK_V_POSTE).shuffled(random)
}
