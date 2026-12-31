package cz.uz.trener.domain

import cz.uz.trener.odpoved
import cz.uz.trener.otazka
import java.time.ZoneId
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VyberOtazekTest {
    private val otazky = listOf("umim", "nevidena", "nejista", "chyba").map { otazka(it) }
    private val historie = listOf(
        odpoved("umim", 0),
        odpoved("nejista", 0, jistota = Jistota.NEJISTA),
        odpoved("chyba", 2),
    )

    private fun vyber(stav: StavUceni, pocet: Int = 20, seminko: Int = 1) =
        vyberOtazky(stav, pocet, ted = 0, random = Random(seminko)).map { it.id }

    @Test
    fun `poradi je chyby, nejiste, nevidene, umim`() {
        repeat(20) {
            assertEquals(
                listOf("chyba", "nejista", "nevidena", "umim"),
                vyber(StavUceni(otazky, historie), seminko = it),
            )
        }
        assertEquals(listOf("chyba", "nejista"), vyber(StavUceni(otazky, historie), pocet = 2))
    }

    @Test
    fun `rozhoduje posledni odpoved podle casu`() {
        val stav = StavUceni(listOf(otazka("a")), listOf(odpoved("a", 0, cas = 20), odpoved("a", 1, cas = 10)))
        assertEquals(StavOtazky.UMIM, stavyOtazek(stav)["a"])
    }

    @Test
    fun `po oprave klice se stav prepocita`() {
        val opravena = otazky.map { if (it.id == "chyba") it.copy(spravna = 2) else it }
        assertEquals(StavOtazky.UMIM, stavyOtazek(StavUceni(opravena, historie))["chyba"])
    }

    @Test
    fun `otazka bez klice a cizi historie se vynechaji`() {
        val stav = StavUceni(listOf(otazka("a"), otazka("b", spravna = null)), listOf(odpoved("zrusena", 1)))
        assertEquals(listOf("a"), vyber(stav))
    }

    @Test
    fun `cvicny test hlida okruh, zamereni i pocet`() {
        val stav = StavUceni(otazky + otazka("jiny", okruh = 2), historie)
        fun cvicny(okruhy: Set<Int>, zamereni: Zamereni, pocet: Int = 10) =
            vyberCvicny(stav, okruhy, zamereni, pocet, ted = 0, random = Random(1)).map { it.id }.toSet()
        assertEquals(setOf("umim", "nevidena", "nejista", "chyba"), cvicny(setOf(1), Zamereni.SMISENE))
        assertEquals(setOf("chyba", "nejista"), cvicny(setOf(1, 2), Zamereni.CHYBY))
        assertEquals(setOf("nevidena", "jiny"), cvicny(setOf(1, 2), Zamereni.NOVE))
        assertEquals(setOf("chyba"), cvicny(setOf(1), Zamereni.SMISENE, pocet = 1))
        assertEquals(emptySet<String>(), cvicny(emptySet(), Zamereni.SMISENE))
    }

    @Test
    fun `chyba se vrati po 5 az 10 dalsich`() {
        val fronta = (1..20).map { "o$it" }
        val odstupy = (1..500).map { seminko ->
            val nova = vratChybu(fronta, pozice = 3, random = Random(seminko))
            assertEquals(21, nova.size)
            assertEquals(fronta.take(4), nova.take(4))
            nova.lastIndexOf("o4") - 3 - 1
        }
        assertEquals((5..10).toSet(), odstupy.toSet())
    }

    @Test
    fun `chyba na konci sezeni se vrati na konec`() {
        assertEquals(listOf("a", "b", "c", "b"), vratChybu(listOf("a", "b", "c"), 1, Random(1)))
        assertEquals(listOf("a", "a"), vratChybu(listOf("a"), 0, Random(1)))
    }

    @Test
    fun `zamichani je stale, uplne a rozmanite`() {
        assertEquals(poradiMoznosti(5, 3), poradiMoznosti(5, 3))
        val vsechna = (0 until 300).map { poradiMoznosti(1, it) }
        assertTrue(vsechna.all { it.sorted() == listOf(0, 1, 2) })
        assertEquals(6, vsechna.toSet().size)
        // Žádná možnost nesmí být na obrazovce výrazně častěji první.
        (0..2).forEach { m -> assertTrue(vsechna.count { it.first() == m } in 70..130) }
    }

    @Test
    fun `uspesnost pocita prvni pokus dne a kazdy ostry test`() {
        val den = 24 * 60 * 60 * 1000L
        val stav = StavUceni(
            listOf(otazka("a", okruh = 1), otazka("b", okruh = 2)),
            listOf(
                odpoved("a", 1, cas = 0), // počítá se, chyba
                odpoved("a", 0, cas = 1), // opakování téhož dne se nepočítá
                odpoved("a", 0, cas = 2, rezim = Rezim.TEST, jistota = null), // test se počítá vždy
                odpoved("a", 0, cas = den), // nový den
                odpoved("zrusena", 0, cas = den),
            ),
        )
        assertEquals(listOf(UspesnostOkruhu(1, 2, 3)), uspesnostOkruhu(stav, ZoneId.of("UTC")))
    }

    @Test
    fun `domena neimportuje Android`() {
        val soubory = java.io.File("src/main/java/cz/uz/trener/domain").listFiles().orEmpty()
        assertTrue(soubory.isNotEmpty())
        soubory.forEach { assertFalse(it.name, Regex("import androidx?\\.").containsMatchIn(it.readText())) }
    }
}
