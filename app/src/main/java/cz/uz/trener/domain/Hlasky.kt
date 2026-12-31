package cz.uz.trener.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Co sova říká. Texty jsou v hlasky.json a dají se tam dopisovat. */
@Serializable
data class Hlasky(
    val uvod: List<String> = emptyList(),
    val posta: List<String> = emptyList(),
    val resty: List<String> = emptyList(),
    val radost: List<String> = emptyList(),
    val povzbuzeni: List<String> = emptyList(),
) {
    companion object {
        fun nacti(json: String): Hlasky = Json.decodeFromString(json)
    }
}

/** Stejné [seminko] dá stejnou hlášku, takže se text nemění při každém překreslení. */
fun List<String>.vyberHlasku(seminko: Long): String? =
    if (isEmpty()) null else this[Math.floorMod(seminko, size)]
