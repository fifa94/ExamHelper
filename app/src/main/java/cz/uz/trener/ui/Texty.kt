package cz.uz.trener.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 1 otázka, 2 otázky, 5 otázek. */
fun sklonuj(pocet: Int, jedna: String, dve: String, pet: String): String = when (pocet) {
    1 -> "$pocet $jedna"
    in 2..4 -> "$pocet $dve"
    else -> "$pocet $pet"
}

fun otazek(pocet: Int) = sklonuj(pocet, "otázka", "otázky", "otázek")

/** Zaokrouhluje nahoru, aby se 0:00 ukázalo až ve chvíli odevzdání. */
fun casNaText(ms: Long): String {
    val sekundy = (ms.coerceAtLeast(0) + 999) / 1_000
    return "%d:%02d".format(Locale.ROOT, sekundy / 60, sekundy % 60)
}

private val datum = DateTimeFormatter.ofPattern("d. M. yyyy H:mm", Locale.forLanguageTag("cs"))

private val jenDen = DateTimeFormatter.ofPattern("EEEE d. MMMM yyyy", Locale.forLanguageTag("cs"))

/** [den] je počet dní od roku 1970. */
fun denNaText(den: Long): String = jenDen.format(LocalDate.ofEpochDay(den))

fun datumNaText(cas: Long): String = datum.format(Instant.ofEpochMilli(cas).atZone(ZoneId.systemDefault()))
