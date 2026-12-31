package cz.uz.trener.domain

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

const val POCET_MOZNOSTI = 3

private val formatSady = Json { ignoreUnknownKeys = true }

/**
 * Přečte a zkontroluje sadu otázek. Stejná verze projde, starší ne.
 * Při první instalaci je [soucasnaVerze] 0.
 */
fun zkontrolujSadu(json: String, soucasnaVerze: Int): VysledekKontroly {
    val sada = try {
        formatSady.decodeFromString<Sada>(json.removePrefix("\uFEFF"))
    } catch (e: SerializationException) {
        return VysledekKontroly.Neuspech(
            listOf("Soubor je poškozený, nebo to není sada otázek. (${e.message?.lineSequence()?.firstOrNull()})"),
        )
    }

    val chyby = buildList {
        if (sada.verze < soucasnaVerze) {
            add("Soubor má verzi ${sada.verze}, ale v aplikaci už je novější verze $soucasnaVerze.")
        }
        if (sada.otazky.isEmpty()) add("V souboru není žádná otázka.")

        sada.otazky.groupingBy { it.id }.eachCount()
            .filterValues { it > 1 }
            .forEach { (id, pocet) -> add("Otázka $id je v souboru ${pocet}krát.") }

        sada.otazky.forEachIndexed { index, otazka ->
            val nazev = otazka.id.ifBlank { "číslo ${index + 1}" }
            if (otazka.id.isBlank()) add("Otázka $nazev nemá ID.")
            if (otazka.text.isBlank()) add("Otázka $nazev nemá text.")
            if (otazka.odpovedi.size != POCET_MOZNOSTI) {
                add("Otázka $nazev má mít $POCET_MOZNOSTI možnosti, ale má jich ${otazka.odpovedi.size}.")
            } else if (otazka.odpovedi.any { it.isBlank() }) {
                add("Otázka $nazev má prázdnou možnost.")
            }
            val spravna = otazka.spravna
            if (spravna != null && spravna !in 0 until POCET_MOZNOSTI) {
                add("Otázka $nazev má neplatný klíč $spravna. Povolené je 0, 1, 2 nebo null.")
            }
        }
    }
    return if (chyby.isEmpty()) VysledekKontroly.Uspech(sada) else VysledekKontroly.Neuspech(chyby)
}
