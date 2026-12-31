package cz.uz.trener.domain

import kotlinx.serialization.Serializable

@Serializable
data class Otazka(
    val id: String,
    val okruh: Int,
    val predpis: String? = null,
    val stitky: List<String> = emptyList(),
    val text: String,
    val odpovedi: List<String>,
    /** Pořadí správné možnosti od nuly, null = klíč zatím chybí. */
    val spravna: Int? = null,
    val zdroj: String? = null,
    val duvod: String? = null,
    val overeno: Boolean = false,
)

@Serializable
data class Okruh(val id: Int, val nazev: String)

/** Obsah souboru questions.json. */
@Serializable
data class Sada(
    val verze: Int,
    val platnost: String? = null,
    val okruhy: List<Okruh> = emptyList(),
    val otazky: List<Otazka>,
) {
    /** Do učení ani do testu nesmí otázka bez klíče. */
    val pouzitelne: List<Otazka> by lazy { otazky.filter { it.spravna != null } }

    val klic: Map<String, Int> by lazy {
        pouzitelne.associate { it.id to checkNotNull(it.spravna) }
    }

    fun nazevOkruhu(id: Int): String = okruhy.find { it.id == id }?.nazev ?: "Okruh $id"
}

enum class Rezim { UCENI, TEST }

enum class Jistota { VIM, NEJISTA }

data class Odpoved(
    val otazkaId: String,
    /** Možnost v původním pořadí ze sady, null = bez odpovědi. */
    val zvolena: Int?,
    val cas: Long,
    val trvaniMs: Long,
    /** V ostrém testu se na jistotu neptáme, proto null. */
    val jistota: Jistota?,
    val rezim: Rezim,
    val sezeniId: Long,
)

data class VysledekTestu(val spravne: Int, val celkem: Int, val slozeno: Boolean)

sealed interface VysledekKontroly {
    data class Uspech(val sada: Sada) : VysledekKontroly
    data class Neuspech(val chyby: List<String>) : VysledekKontroly
}

/** Odpověď z ChatGPT k jedné otázce. Klíč sama nikdy nemění. */
data class Navrh(
    val otazkaId: String,
    /** null = chat odpověď nenašel, nebo přišla v jiném formátu a je v [poznamka]. */
    val nova: Int?,
    val zdroj: String? = null,
    val duvod: String? = null,
    val odkaz: String? = null,
    val jistotaVysoka: Boolean = false,
    val poznamka: String? = null,
)

data class VysledekCteni(val navrhy: List<Navrh> = emptyList(), val chyby: List<String> = emptyList())

/** Všechno, z čeho se vybírají otázky k učení. */
data class StavUceni(val otazky: List<Otazka>, val historie: List<Odpoved>)
