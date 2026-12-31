package cz.uz.trener.domain

import java.time.Instant
import java.time.ZoneId

/** Od kolika chyb se z otázky stane rest. */
const val CHYB_NA_REST = 2

/** V kolika různých dnech musí odpovědět správně, aby byl rest vyřízený. */
const val RAZITEK_NA_VYRIZENI = 3

/**
 * Otázka, která opakovaně nejde.
 * [dnesJde] = správná odpověď dnes přidá razítko.
 */
data class Rest(val otazka: Otazka, val razitek: Int, val dnesJde: Boolean)

data class Resty(val otevrene: List<Rest>, val vyrizenych: Int) {
    val naDnes: List<Rest> get() = otevrene.filter { it.dnesJde }
}

fun den(cas: Long, zona: ZoneId): Long =
    Instant.ofEpochMilli(cas).atZone(zona).toLocalDate().toEpochDay()

/**
 * Razítko je za den, kdy otázku dala správně, nejdřív den po poslední chybě.
 * Odpověď pár minut po chybě totiž ještě nic neříká. Nová chyba razítka vynuluje.
 * Prázdná odpověď z testu, na kterou nedošel čas, se za chybu nepočítá.
 */
fun resty(stav: StavUceni, ted: Long, zona: ZoneId): Resty {
    val dnes = den(ted, zona)
    val podleOtazky = stav.historie.filter { it.zvolena != null }.sortedBy { it.cas }.groupBy { it.otazkaId }
    var vyrizenych = 0
    val otevrene = stav.otazky.mapNotNull { otazka ->
        val spravna = otazka.spravna ?: return@mapNotNull null
        var chyb = 0
        var denChyby = 0L
        val razitka = mutableSetOf<Long>()
        podleOtazky[otazka.id].orEmpty().forEach { odpoved ->
            val kdy = den(odpoved.cas, zona)
            if (odpoved.zvolena != spravna) {
                chyb++
                denChyby = kdy
                razitka.clear()
            } else if (chyb >= CHYB_NA_REST && kdy > denChyby) {
                razitka += kdy
                if (razitka.size == RAZITEK_NA_VYRIZENI) {
                    vyrizenych++
                    chyb = 0
                    razitka.clear()
                }
            }
        }
        if (chyb < CHYB_NA_REST) null else Rest(otazka, razitka.size, dnes > denChyby && dnes !in razitka)
    }
    return Resty(otevrene.sortedWith(compareBy({ !it.dnesJde }, { -it.razitek })), vyrizenych)
}
