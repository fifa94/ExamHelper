package cz.uz.trener.domain

import java.time.Instant
import java.time.ZoneId

data class UspesnostOkruhu(val okruh: Int, val spravne: Int, val celkem: Int)

/**
 * Počítá se jen první pokus dne a ostré testy.
 * Opakování po pár minutách by úspěšnost uměle zvedalo.
 */
fun uspesnostOkruhu(stav: StavUceni, zona: ZoneId): List<UspesnostOkruhu> {
    val otazky = stav.otazky.filter { it.spravna != null }.associateBy { it.id }
    val klic = otazky.mapValues { checkNotNull(it.value.spravna) }
    val videneDnes = mutableSetOf<Pair<String, Long>>()

    return stav.historie
        .filter { it.otazkaId in otazky }
        .sortedBy { it.cas }
        .filter {
            val den = Instant.ofEpochMilli(it.cas).atZone(zona).toLocalDate().toEpochDay()
            val prvni = videneDnes.add(it.otazkaId to den)
            prvni || it.rezim == Rezim.TEST
        }
        .groupBy { otazky.getValue(it.otazkaId).okruh }
        .map { (okruh, odpovedi) ->
            UspesnostOkruhu(okruh, odpovedi.count { it.jeSpravne(klic) }, odpovedi.size)
        }
        .sortedBy { it.okruh }
}
