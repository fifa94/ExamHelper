package cz.uz.trener.domain

import kotlin.random.Random

const val POCET_V_TESTU = 30
const val HRANICE_SLOZENI = 23
const val LIMIT_TESTU_MS = 30 * 60 * 1000L

/** Vylosuje různé otázky. Losuje se jen z těch, které mají klíč. */
fun losujTest(otazky: List<Otazka>, pocet: Int = POCET_V_TESTU, random: Random): List<Otazka> {
    val sKlicem = otazky.filter { it.spravna != null }.distinctBy { it.id }
    require(sKlicem.size >= pocet) {
        "Na test je potřeba $pocet otázek s klíčem, k dispozici je ${sKlicem.size}."
    }
    return sKlicem.shuffled(random).take(pocet)
}

/** Nezodpovězená otázka i otázka, která už v klíči není, se počítá jako chybná. */
fun vyhodnotTest(odpovedi: List<Odpoved>, klic: Map<String, Int>): VysledekTestu {
    val spravne = odpovedi.count { it.jeSpravne(klic) }
    return VysledekTestu(spravne, odpovedi.size, spravne >= HRANICE_SLOZENI)
}

fun Odpoved.jeSpravne(klic: Map<String, Int>): Boolean =
    zvolena != null && zvolena == klic[otazkaId]
