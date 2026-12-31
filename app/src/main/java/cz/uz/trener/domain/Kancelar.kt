package cz.uz.trener.domain

const val ZNAMEK_ZA_TEST = 2

/** Kolik odpovědí musí test mít, aby se počítal do odznaků a známek. Prázdné odevzdání nic nedá. */
const val ODPOVEDI_NA_ODMENU = 15

/** Vybavení sovy. Pořadí je pořadí odemykání. */
enum class Predmet(val nazev: String, val odZnamek: Int) {
    HRNEK("Hrnek na kávu", 1),
    LAMPA("Stolní lampa", 3),
    KYTKA("Kytka", 6),
    DIPLOM("Diplom na zeď", 10),
    POLICKA("Polička se šanony", 15),
    KRESLO("Pořádné křeslo", 22),
    OKNO("Okno s výhledem", 30),
    ZLATE_RAZITKO("Zlaté razítko", 40),
}

/** Známky jsou za dokončenou poštu, vyřízený rest a poctivě vyplněný ostrý test. */
data class Kancelar(val znamek: Int) {
    val predmety: Set<Predmet> = Predmet.entries.filter { znamek >= it.odZnamek }.toSet()
    val dalsi: Predmet? = Predmet.entries.firstOrNull { znamek < it.odZnamek }
}

fun kancelar(post: Int, vyrizenychRestu: Int, poctivychTestu: Int) =
    Kancelar(post + vyrizenychRestu + poctivychTestu * ZNAMEK_ZA_TEST)

/** Všechno, co se u ségry posouvá dopředu. */
data class Postup(val kariera: Kariera, val resty: Resty, val kancelar: Kancelar)

/** Co přibylo za jedno sezení. [povyseni] je nová hodnost, null = zůstala stejná. */
data class Odmena(
    val odznaky: List<Odznak> = emptyList(),
    val povyseni: Hodnost? = null,
    val znamek: Int = 0,
    val predmety: List<Predmet> = emptyList(),
    val vyrizenychRestu: Int = 0,
    val razitek: Int = 0,
) {
    val prazdna: Boolean get() = this == Odmena()
}

fun odmena(pred: Postup, po: Postup): Odmena {
    val drive = pred.kariera.odznaky.filter { it.ziskany }.map { it.id }.toSet()
    val razitkaPred = pred.resty.otevrene.associate { it.otazka.id to it.razitek }
    return Odmena(
        odznaky = po.kariera.odznaky.filter { it.ziskany && it.id !in drive },
        povyseni = po.kariera.hodnost.takeIf { it.odOdznaku > pred.kariera.hodnost.odOdznaku },
        znamek = po.kancelar.znamek - pred.kancelar.znamek,
        predmety = (po.kancelar.predmety - pred.kancelar.predmety).sorted(),
        vyrizenychRestu = po.resty.vyrizenych - pred.resty.vyrizenych,
        razitek = po.resty.otevrene.count { it.razitek > (razitkaPred[it.otazka.id] ?: 0) },
    )
}
