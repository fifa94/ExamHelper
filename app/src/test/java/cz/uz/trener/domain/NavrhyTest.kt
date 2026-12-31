package cz.uz.trener.domain

import cz.uz.trener.otazka
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavrhyTest {
    private val prvni = otazka("ob-001").copy(
        predpis = "zákon č. 1/2000 Sb.", text = "Kdo podepisuje?", odpovedi = listOf("Předseda vlády.", "Prezident.", "Nikdo."),
        spravna = 1, duvod = "tajný důvod",
    )
    private val druha = otazka("ob-002").copy(odpovedi = listOf("Do 5 dnů.", "Do 15 dnů.", "Do 30 dnů."), spravna = 0)
    private val otazky = listOf(prvni, druha)
    private val sada = (zkontrolujSadu(File("../Questions/questions.json").readText(), 0) as VysledekKontroly.Uspech).sada

    private fun precti(text: String, kopirovane: Set<String> = emptySet()) = prectiNavrhy(text, otazky, kopirovane)

    private fun odpoved(o: Otazka, moznost: Int) = """
        ID: ${o.id}
        SPRÁVNĚ: ${pismeno(moznost)}
        ZNĚNÍ: ${o.odpovedi[moznost]}
        ZDROJ: zákon č. 1/2000 Sb., § 5 odst. 1
        ODKAZ: https://www.zakonyprolidi.cz/cs/2000-1#p5
        DŮVOD: Plyne to z § 5.
        JISTOTA: vysoká
        KONEC
    """.trimIndent()

    @Test
    fun `zadani ma puvodni poradi moznosti a neprozradi klic`() {
        val text = textProChat(listOf(prvni))
        assertTrue(text.endsWith(
            """
            OTÁZKY (1)

            ID: ob-001
            Předpis: zákon č. 1/2000 Sb.
            Otázka: Kdo podepisuje?
            A) Předseda vlády.
            B) Prezident.
            C) Nikdo.
            """.trimIndent(),
        ))
        assertFalse("tajný důvod" in text)
        assertFalse(text.contains("klíč", ignoreCase = true))
        assertTrue(runCatching { textProChat(emptyList()) }.isFailure)
        assertTrue(runCatching { textProChat(sada.otazky.take(11)) }.isFailure)
    }

    @Test
    fun `presna odpoved projde u kazde moznosti vsech 300 otazek`() {
        sada.otazky.chunked(OTAZEK_V_DAVCE).forEachIndexed { i, davka ->
            val text = "```text\n" + davka.joinToString("\n\n") { odpoved(it, i % 3) } + "\n```"
            val vysledek = prectiNavrhy(text, sada.otazky, emptySet())
            assertEquals(emptyList<String>(), vysledek.chyby)
            assertEquals(davka.map { it.id to i % 3 }, vysledek.navrhy.map { it.otazkaId to it.nova })
        }
        sada.otazky.forEach { o ->
            (0..2).forEach { assertEquals(o.id, it, prectiNavrhy(odpoved(o, it), sada.otazky, emptySet()).navrhy.single().nova) }
        }
    }

    @Test
    fun `snese tucne pismo, mala pismena, citace a text okolo`() {
        val navrh = precti(
            """
            Jasně, ověřil jsem to:

            - **id:** OB-001

            - **Správně:** b) Prezident.
            - **Znění:** B) prezident
            - **Zdroj:** zákon č. 1/2000 Sb.,
              § 5 odst. 1 【12†source】
            - **Odkaz:** [zakonyprolidi.cz](https://www.zakonyprolidi.cz/cs/2000-1)
            - **Důvod:** Plyne to z § 5. :contentReference[oaicite:0]{index=0}
            - **Jistota:** Nízká.

            Chceš ověřit další?
            """.trimIndent(),
        ).navrhy.single()
        assertEquals(
            Navrh("ob-001", 1, "zákon č. 1/2000 Sb., § 5 odst. 1", "Plyne to z § 5.", "https://www.zakonyprolidi.cz/cs/2000-1", false),
            navrh,
        )
    }

    @Test
    fun `prehozene pismeno nebo cizi zneni neprojde`() {
        val prehozene = precti(odpoved(prvni, 1).replace("SPRÁVNĚ: B", "SPRÁVNĚ: C"))
        assertTrue(prehozene.navrhy.isEmpty())
        assertTrue("nesedí" in prehozene.chyby.single())
        // Odpověď k první otázce pod ID druhé.
        assertTrue(precti(odpoved(prvni, 1).replace("ob-001", "ob-002")).navrhy.isEmpty())
    }

    @Test
    fun `dobre navrhy se ulozi i vedle vadnych`() {
        val bezZdroje = odpoved(druha, 0).lines().filterNot { it.startsWith("ZDROJ") }.joinToString("\n")
        val vysledek = precti(listOf(odpoved(prvni, 1), bezZdroje, odpoved(prvni.copy(id = "ob-999"), 1)).joinToString("\n"))
        assertEquals(listOf("ob-001"), vysledek.navrhy.map { it.otazkaId })
        assertEquals(listOf("Otázka ob-002: chybí řádek ZDROJ.", "Otázku ob-999 aplikace nezná."), vysledek.chyby)
    }

    @Test
    fun `nevyplnena sablona ani vic pismen neprojde`() {
        assertTrue(precti(odpoved(prvni, 1).replace("SPRÁVNĚ: B", "SPRÁVNĚ: A/B/C")).navrhy.isEmpty())
        assertTrue(precti(odpoved(prvni, 1).replace("SPRÁVNĚ: B", "SPRÁVNĚ: A nebo B")).navrhy.isEmpty())
        // Celá konverzace: zadání i s odpovědí.
        val konverzace = precti(textProChat(otazky) + "\n\n" + odpoved(prvni, 1) + "\n" + odpoved(druha, 2))
        assertEquals(listOf(1, 2), konverzace.navrhy.map { it.nova })
        assertEquals(emptyList<String>(), konverzace.chyby)
    }

    @Test
    fun `nelze, poznamka a zapomenute kopirovani`() {
        val nelze = precti("ID: ob-001\nSPRÁVNĚ: NELZE\nZNĚNÍ: -\nZDROJ: -\nDŮVOD: Znění jsem nenašel.\nJISTOTA: nízká\nKONEC").navrhy.single()
        assertNull(nelze.nova)
        assertEquals("Znění jsem nenašel.", nelze.duvod)

        val volnyText = "Podle mě je to prezident."
        assertEquals(volnyText, precti(volnyText, setOf("ob-001")).navrhy.single().poznamka)
        assertTrue(precti(volnyText, setOf("ob-001", "ob-002")).navrhy.isEmpty())
        assertTrue("pořád otázka" in precti(textProChat(listOf(prvni)), setOf("ob-001")).chyby.single())
        assertEquals(1, precti(" ").chyby.size)
        // Do odkazu nesmí nic jiného než https.
        assertNull(precti(odpoved(prvni, 1).replace("https:", "javascript:")).navrhy.single().odkaz)
    }

    @Test
    fun `export ma verzi sady a hodnoty pro questions json`() {
        val o = sada.otazky.first()
        val export = Json.decodeFromString<ExportNavrhu>(exportNavrhu(sada, prectiNavrhy(odpoved(o, 2), sada.otazky, emptySet()).navrhy, 0))
        assertEquals(sada.verze, export.verzeSady)
        assertEquals("1970-01-01", export.vytvoreno)
        assertEquals(listOf(o.id, o.spravna, 2, o.odpovedi[2]), export.navrhy.single().let { listOf(it.id, it.soucasna, it.spravna, it.zneni) })
    }
}
