package cz.uz.trener.domain

import java.text.Normalizer
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Víc otázek najednou už chat odbývá. */
const val OTAZEK_V_DAVCE = 10

private const val NEJDELSI_HODNOTA = 600
private const val ZACATEK_ZADANI = "Ověř správné odpovědi na otázky k české úřednické zkoušce."

/**
 * Zadání pro ChatGPT. Současný klíč v něm schválně není: chat by ho měl sklon jen potvrdit.
 * Shodu s klíčem porovná až aplikace.
 */
fun textProChat(otazky: List<Otazka>): String {
    require(otazky.size in 1..OTAZEK_V_DAVCE) { "Najednou jde zkopírovat 1 až $OTAZEK_V_DAVCE otázek." }
    val pokyny = """
        $ZACATEK_ZADANI

        POSTUP
        1. U každé otázky vyhledej na webu dnes účinné znění uvedeného předpisu (e-Sbírka nebo zakonyprolidi.cz, u práva EU EUR-Lex). Neodpovídej zpaměti.
        2. Správná je vždy právě jedna možnost. Když se otázka ptá na nesprávné tvrzení, vyber to nesprávné.
        3. Paragraf ani odkaz si nevymýšlej. Když ustanovení nenajdeš nebo z něj odpověď neplyne, napiš SPRÁVNĚ: NELZE a do DŮVOD proč.
        4. JISTOTA je vysoká, jen když jsi ustanovení opravdu našel a přečetl. Jinak je nízká.

        FORMÁT
        Odpověď čte program. Vrať jeden blok kódu a nic před ním ani za ním. Pro každou otázku, ve stejném pořadí, napiš přesně těchto 8 řádků:

        ID: [ID otázky beze změny]
        SPRÁVNĚ: [jedno písmeno A, B nebo C, případně NELZE]
        ZNĚNÍ: [doslova opsaný text vybrané možnosti]
        ZDROJ: [předpis, paragraf nebo článek, odstavec, písmeno]
        ODKAZ: [celá adresa stránky, kde jsi ustanovení četl]
        DŮVOD: [nejvýš 2 věty]
        JISTOTA: [vysoká nebo nízká]
        KONEC

        Hranaté závorky nahraď hodnotou. Každá hodnota je na jednom řádku. Nepoužívej tučné písmo, odrážky ani značky citací. Žádnou otázku nevynech.

        OTÁZKY (${otazky.size})
    """.trimIndent()
    return otazky.joinToString("\n\n", prefix = "$pokyny\n\n") { otazka ->
        buildList {
            add("ID: ${otazka.id}")
            otazka.predpis?.let { add("Předpis: $it") }
            add("Otázka: ${otazka.text}")
            otazka.odpovedi.forEachIndexed { i, moznost -> add("${pismeno(i)}) $moznost") }
        }.joinToString("\n")
    }
}

fun pismeno(moznost: Int): Char = 'A' + moznost

/** Klíč řádku bez diakritiky. */
private val KLICE = setOf("ID", "SPRAVNE", "ZNENI", "ZDROJ", "ODKAZ", "DUVOD", "JISTOTA")
private val RADEK = Regex("""^(?:\d+[.)]\s*)?(\p{L}+)\s*:\s*(.*)$""")
private val ZNACKY_CITACI = Regex("""【[^】]*】|:?contentReference\[oaicite[^]]*](?:\{[^}]*\})?""")
private val PISMENO = Regex("""^([A-Ca-c])(?:[).:].*)?$""")
private val ID_OTAZKY = Regex("""^[\p{L}\d_-]*\d$""")
private val ADRESA = Regex("""https://[^\s)\]>"]+""")

private fun bezDiakritiky(text: String) =
    Normalizer.normalize(text, Normalizer.Form.NFKD).replace(Regex("""\p{M}+"""), "")

private fun kPorovnani(text: String) =
    bezDiakritiky(text).lowercase().replace(Regex("""[^a-z0-9]+"""), " ").trim()

/**
 * Přečte odpověď z chatu. Snese tučné písmo, odrážky, malá písmena, prázdné řádky a text okolo.
 * Dobré návrhy vrátí, i když jsou mezi nimi vadné.
 */
fun prectiNavrhy(text: String, otazky: List<Otazka>, kopirovane: Set<String>): VysledekCteni {
    val podleId = otazky.associateBy { it.id.lowercase() }
    val navrhy = LinkedHashMap<String, Navrh>()
    val chyby = LinkedHashMap<String, String>()
    val bloky = bloky(text)
    bloky.forEach { blok ->
        val id = blok.getValue("ID")
        val otazka = podleId[id.lowercase()]
        if (otazka == null) {
            chyby[id] = "Otázku $id aplikace nezná."
            return@forEach
        }
        precti(blok, otazka).fold(
            onSuccess = { navrhy[otazka.id] = it },
            onFailure = { chyby[otazka.id] = "Otázka ${otazka.id}: ${it.message}" },
        )
    }
    // Kdo vloží celou konverzaci, má v ní otázku dvakrát. Platí ta s odpovědí.
    val zbyleChyby = chyby.filterKeys { it !in navrhy }.values.toList()
    return when {
        navrhy.isNotEmpty() -> VysledekCteni(navrhy.values.toList(), zbyleChyby)
        text.isBlank() -> VysledekCteni(chyby = listOf("Ve schránce nic není."))
        text.trimStart().startsWith(ZACATEK_ZADANI) ->
            VysledekCteni(chyby = listOf("Ve schránce je pořád otázka. Zkopíruj odpověď z ChatGPT."))
        bloky.isNotEmpty() -> VysledekCteni(chyby = zbyleChyby)
        kopirovane.size == 1 && kopirovane.single().lowercase() in podleId -> VysledekCteni(
            listOf(Navrh(kopirovane.single(), nova = null, poznamka = text.trim().take(NEJDELSI_HODNOTA))),
        )
        else -> VysledekCteni(chyby = listOf("Text není v domluveném formátu. Zkopíruj celou odpověď z ChatGPT."))
    }
}

/** Rozdělí text podle řádků ID. Hodnota smí pokračovat na dalším řádku, prázdný řádek ji ukončí. */
private fun bloky(text: String): List<Map<String, String>> {
    val bloky = mutableListOf<MutableMap<String, String>>()
    var klic: String? = null
    text.replace(ZNACKY_CITACI, "").lineSequence().forEach { puvodni ->
        val radek = puvodni.replace("*", "").replace("`", "").trimStart(' ', '\t', '>', '#', '-', '•').trim()
        val shoda = RADEK.find(radek)
        val novy = shoda?.let { bezDiakritiky(it.groupValues[1]).uppercase() }?.takeIf { it in KLICE }
        when {
            novy == "ID" -> {
                val id = shoda.groupValues[2].trim()
                klic = null
                if (ID_OTAZKY.matches(id)) bloky += mutableMapOf("ID" to id)
            }
            novy != null -> {
                klic = novy
                bloky.lastOrNull()?.put(novy, shoda.groupValues[2].trim())
            }
            radek.isEmpty() || radek.uppercase() == "KONEC" -> klic = null
            else -> klic?.let { k -> bloky.lastOrNull()?.merge(k, radek) { a, b -> "$a $b".trim() } }
        }
    }
    return bloky
}

private fun precti(blok: Map<String, String>, otazka: Otazka): Result<Navrh> = runCatching {
    fun hodnota(klic: String, nazev: String): String {
        val hodnota = blok[klic]?.trim().orEmpty()
        require(hodnota.isNotEmpty()) { "chybí řádek $nazev." }
        return hodnota.take(NEJDELSI_HODNOTA)
    }
    val spravne = hodnota("SPRAVNE", "SPRÁVNĚ")
    val duvod = hodnota("DUVOD", "DŮVOD")
    val odkaz = blok["ODKAZ"]?.let { ADRESA.find(it)?.value }
    if (bezDiakritiky(spravne).uppercase().startsWith("NELZE")) {
        return@runCatching Navrh(otazka.id, nova = null, duvod = duvod, odkaz = odkaz, jistotaVysoka = false)
    }
    val pismeno = requireNotNull(PISMENO.find(spravne)) { "za SPRÁVNĚ má být A, B, C nebo NELZE." }
    val nova = pismeno.groupValues[1].uppercase().single() - 'A'

    // Pojistka proti přehozenému písmenu nebo ID: opsaný text musí patřit k vybrané možnosti.
    val zneni = kPorovnani(hodnota("ZNENI", "ZNĚNÍ").replace(Regex("""^[A-Ca-c]\)\s*"""), ""))
    val moznosti = otazka.odpovedi.map(::kPorovnani)
    val presne = moznosti.indices.filter { moznosti[it] == zneni }
    val shodne = presne.ifEmpty {
        moznosti.indices.filter { zneni.isNotEmpty() && (moznosti[it].startsWith(zneni) || zneni.startsWith(moznosti[it])) }
    }
    require(nova in shodne) { "písmeno ${pismeno(nova)} nesedí k opsanému znění možnosti." }

    val jistota = bezDiakritiky(hodnota("JISTOTA", "JISTOTA")).lowercase()
    require(jistota.startsWith("vysok") || jistota.startsWith("nizk")) { "JISTOTA má být vysoká, nebo nízká." }
    Navrh(
        otazkaId = otazka.id,
        nova = nova,
        zdroj = hodnota("ZDROJ", "ZDROJ"),
        duvod = duvod,
        odkaz = odkaz,
        jistotaVysoka = jistota.startsWith("vysok"),
    )
}

/** Soubor pro Filipa. Pole `spravna`, `zdroj` a `duvod` jdou přenést rovnou do questions.json. */
@Serializable
data class ExportNavrhu(val verzeSady: Int, val vytvoreno: String, val navrhy: List<ExportNavrh>)

@Serializable
data class ExportNavrh(
    val id: String,
    val text: String,
    val soucasna: Int?,
    val spravna: Int?,
    val zneni: String?,
    val zdroj: String?,
    val duvod: String?,
    val odkaz: String?,
    val jistotaVysoka: Boolean,
    val poznamka: String?,
)

private val formatExportu = Json { prettyPrint = true }

fun exportNavrhu(sada: Sada, navrhy: List<Navrh>, ted: Long): String {
    val podleId = sada.otazky.associateBy { it.id }
    return formatExportu.encodeToString(
        ExportNavrhu(
            verzeSady = sada.verze,
            vytvoreno = Instant.ofEpochMilli(ted).atOffset(ZoneOffset.UTC).toLocalDate().toString(),
            navrhy = navrhy.mapNotNull { n ->
                podleId[n.otazkaId]?.let { o ->
                    ExportNavrh(
                        o.id, o.text, o.spravna, n.nova, n.nova?.let { o.odpovedi[it] },
                        n.zdroj, n.duvod, n.odkaz, n.jistotaVysoka, n.poznamka,
                    )
                }
            },
        ),
    )
}
