package cz.uz.trener.domain

import kotlin.random.Random

// Smluvené rozhraní, které se naplní v dalších etapách. Zatím ho nic nevolá.

fun textProChat(otazky: List<Otazka>): String = TODO("Úkol 2.1")

fun prectiNavrhy(text: String, kopirovana: Set<String>): VysledekCteni = TODO("Úkol 2.2")

fun sanceNaSlozeni(uspesnost: List<Double>, pokusu: Int = 10_000, random: Random): Double =
    TODO("Úkol 4.1")
