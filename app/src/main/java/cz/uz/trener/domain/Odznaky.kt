package cz.uz.trener.domain

import java.time.ZoneId

/** Dokončený ostrý test, výsledek je spočítaný z aktuálního klíče. */
data class DokoncenyTest(val zacatek: Long, val vysledek: VysledekTestu)

data class Odznak(
    val id: String,
    val nazev: String,
    val popis: String,
    val hotovo: Int,
    val cil: Int,
) {
    val ziskany: Boolean get() = hotovo >= cil
}

/** Stupeň úřednické kariéry podle počtu získaných odznaků. */
data class Hodnost(val nazev: String, val odOdznaku: Int)

val HODNOSTI = listOf(
    Hodnost("Čekatelka", 0),
    Hodnost("Referentka", 1),
    Hodnost("Odborná referentka", 4),
    Hodnost("Vrchní referentka", 7),
    Hodnost("Vedoucí oddělení", 10),
    Hodnost("Ředitelka odboru", 14),
    Hodnost("Státní tajemnice", 18),
)

data class Kariera(val odznaky: List<Odznak>) {
    val ziskanych: Int = odznaky.count { it.ziskany }
    val hodnost: Hodnost = HODNOSTI.last { ziskanych >= it.odOdznaku }

    /** null = nejvyšší stupeň. */
    val dalsiHodnost: Hodnost? = HODNOSTI.firstOrNull { ziskanych < it.odOdznaku }

    /** Nezískané odznaky, nejdřív ty, ke kterým chybí nejmenší část. */
    val nejblizsi: List<Odznak> =
        odznaky.filter { !it.ziskany }.sortedByDescending { it.hotovo.toFloat() / it.cil }
}

/**
 * Odznaky se neukládají, vždy se spočítají z historie. Změnit je může jen oprava klíče,
 * nepovedený test ani vynechaný den žádný nevezme.
 * Většina je za ostré testy a za otázky, které opravdu umí, ne za počet klepnutí.
 */
fun kariera(
    stav: StavUceni,
    testy: List<DokoncenyTest>,
    okruhy: List<Okruh>,
    zona: ZoneId,
    post: Int = 0,
    vyrizenychRestu: Int = 0,
): Kariera {
    val stavy = stavyOtazek(stav)
    val pouzitelne = stav.otazky.filter { it.id in stavy }
    val serazene = testy.sortedBy { it.zacatek }.map { it.vysledek }
    val slozenych = serazene.count { it.slozeno }
    val nejlepsi = serazene.maxOfOrNull { it.spravne } ?: 0
    val videnych = stavy.values.count { it != StavOtazky.NEVIDENA }
    val dny = nejdelsiRada(
        stav.historie.filter { it.zvolena != null }
            .map { den(it.cas, zona) }
            .toSet(),
    )

    val odznaky = buildList {
        fun pridej(id: String, nazev: String, popis: String, hotovo: Int, cil: Int) =
            add(Odznak(id, nazev, popis, hotovo.coerceAtMost(cil), cil))

        pridej("test-1", "První razítko", "Odevzdej ostrý test aspoň s $ODPOVEDI_NA_ODMENU odpověďmi, na výsledku nezáleží.", serazene.size, 1)
        pridej("test-5", "Pět spisů", "Dokonči 5 ostrých testů.", serazene.size, 5)
        pridej("test-15", "Plný šanon", "Dokonči 15 ostrých testů.", serazene.size, 15)
        pridej("test-30", "Celý archiv", "Dokonči 30 ostrých testů.", serazene.size, 30)
        pridej("slozeno-1", "Schváleno", "Slož ostrý test.", slozenych, 1)
        pridej("napravila", "Odvolání uspělo", "Slož test hned po nesloženém.", serazene.zipWithNext().count { (a, b) -> !a.slozeno && b.slozeno }, 1)
        pridej("rada-3", "Třikrát schváleno", "Slož 3 testy v řadě.", nejdelsiSerie(serazene), 3)
        pridej("rada-7", "Úřední jistota", "Slož 7 testů v řadě.", nejdelsiSerie(serazene), 7)
        pridej("bodu-27", "S rezervou", "Získej v testu aspoň 27 bodů.", nejlepsi, 27)
        pridej("bodu-30", "Bez připomínek", "Získej v testu všech 30 bodů.", nejlepsi, 30)

        pridej("dny-3", "Tři dny v kuse", "Uč se 3 dny po sobě.", dny, 3)
        pridej("dny-7", "Celý týden", "Uč se 7 dní po sobě.", dny, 7)
        pridej("dny-14", "Dva týdny v kuse", "Uč se 14 dní po sobě.", dny, 14)

        pridej("posta-7", "Spolehlivá podatelna", "Vyřiď 7 ranních pošt.", post, 7)
        pridej("posta-30", "Poštmistrová", "Vyřiď 30 ranních pošt.", post, 30)
        pridej("rest-1", "První spis z krku", "Vyřiď první rest.", vyrizenychRestu, 1)
        pridej("rest-10", "Čistý stůl", "Vyřiď 10 restů.", vyrizenychRestu, 10)

        if (pouzitelne.isNotEmpty()) {
            pridej("videla-vse", "Přečteno", "Odpověz aspoň jednou na každou otázku.", videnych, pouzitelne.size)
            pridej("umi-pul", "Polovina v hlavě", "Uměj polovinu všech otázek.", nejvicUmela(pouzitelne, stav.historie), (pouzitelne.size + 1) / 2)
        }
        // Celý okruh by jedna nešťastná odpověď pořád odebírala, proto stačí 90 %.
        okruhy.forEach { okruh ->
            val otazky = pouzitelne.filter { it.okruh == okruh.id }
            if (otazky.isNotEmpty()) {
                pridej(
                    "okruh-${okruh.id}",
                    "Okruh ${okruh.id} zvládnutý",
                    "${okruh.nazev}: uměj 90 % otázek.",
                    nejvicUmela(otazky, stav.historie),
                    (otazky.size * 9 + 9) / 10,
                )
            }
        }
    }
    return Kariera(odznaky)
}

/** Kolik z [otazky] uměla najednou ve své nejlepší chvíli. */
private fun nejvicUmela(otazky: List<Otazka>, historie: List<Odpoved>): Int {
    val klic = otazky.associate { it.id to checkNotNull(it.spravna) }
    val umi = mutableSetOf<String>()
    return historie.filter { it.otazkaId in klic }.sortedBy { it.cas }.maxOfOrNull {
        if (it.jeSpravne(klic) && it.jistota != Jistota.NEJISTA) umi += it.otazkaId else umi -= it.otazkaId
        umi.size
    } ?: 0
}

private fun nejdelsiSerie(testy: List<VysledekTestu>): Int {
    var rada = 0
    return testy.maxOfOrNull { test ->
        rada = if (test.slozeno) rada + 1 else 0
        rada
    } ?: 0
}

/** Počítá se nejdelší řada za celou dobu, takže vynechaný den nic nevezme. */
private fun nejdelsiRada(dny: Set<Long>): Int = dny
    .filter { it - 1 !in dny }
    .maxOfOrNull { zacatek -> generateSequence(zacatek) { it + 1 }.takeWhile { it in dny }.count() }
    ?: 0
