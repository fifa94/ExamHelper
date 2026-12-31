package cz.uz.trener.domain

import cz.uz.trener.odpoved
import cz.uz.trener.otazka
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.ZoneId
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestyTest {
    private val zona = ZoneId.of("UTC")
    private val denMs = 24 * 60 * 60 * 1000L

    /** Dvojice den a jestli byla odpověď správně, správná možnost je 0. */
    private fun historie(vararg pokusy: Pair<Int, Boolean>) =
        pokusy.mapIndexed { i, (den, ok) -> odpoved("a", if (ok) 0 else 1, cas = den * denMs + i) }

    private fun resty(vararg pokusy: Pair<Int, Boolean>, dnes: Int = 30) =
        resty(StavUceni(listOf(otazka("a")), historie(*pokusy)), dnes * denMs, zona)

    @Test
    fun `rest vznikne az druhou chybou`() {
        assertTrue(resty(0 to false).otevrene.isEmpty())
        assertEquals(1, resty(0 to false, 1 to true, 2 to false).otevrene.size)
    }

    @Test
    fun `vyridi se spravnou odpovedi ve trech ruznych dnech`() {
        val dva = resty(0 to false, 0 to false, 1 to true, 2 to true)
        assertEquals(2, dva.otevrene.single().razitek)
        val tri = resty(0 to false, 0 to false, 1 to true, 2 to true, 3 to true)
        assertTrue(tri.otevrene.isEmpty())
        assertEquals(1, tri.vyrizenych)
    }

    @Test
    fun `opakovani tyz den ani hned po chybe razitko neprida`() {
        val r = resty(0 to false, 0 to false, 0 to true, 1 to true, 1 to true)
        assertEquals(1, r.otevrene.single().razitek)
    }

    @Test
    fun `nova chyba razitka vynuluje`() {
        val r = resty(0 to false, 0 to false, 1 to true, 2 to true, 3 to false)
        assertEquals(0, r.otevrene.single().razitek)
    }

    @Test
    fun `dnes jde orazitkovat jen kdyz dnes nebyla chyba ani razitko`() {
        assertTrue(resty(0 to false, 0 to false, dnes = 1).otevrene.single().dnesJde)
        assertFalse(resty(0 to false, 1 to false, dnes = 1).otevrene.single().dnesJde)
        assertFalse(resty(0 to false, 0 to false, 1 to true, dnes = 1).otevrene.single().dnesJde)
    }

    @Test
    fun `prazdna odpoved z testu rest nedela`() {
        val stav = StavUceni(listOf(otazka("a")), List(3) { odpoved("a", null, cas = it * denMs) })
        assertTrue(resty(stav, 9 * denMs, zona).otevrene.isEmpty())
    }

    @Test
    fun `oprava klice rest zrusi`() {
        val stav = StavUceni(listOf(otazka("a", spravna = 1)), historie(0 to false, 1 to false))
        assertTrue(resty(stav, 9 * denMs, zona).otevrene.isEmpty())
    }

    @Test
    fun `posta ma pet ruznych otazek a mix`() {
        val otazky = (1..30).map { otazka("o$it") }
        val historie = (1..10).map { odpoved("o$it", 1) } + (11..20).map { odpoved("o$it", 0) }
        val stav = StavUceni(otazky, historie)
        repeat(30) { seminko ->
            val posta = vyberPostu(stav, 0, Random(seminko))
            assertEquals(5, posta.map { it.id }.toSet().size)
            val stavy = posta.map { stavyOtazek(stav).getValue(it.id) }.groupingBy { it }.eachCount()
            assertEquals(mapOf(StavOtazky.CHYBA to 2, StavOtazky.NEVIDENA to 2, StavOtazky.UMIM to 1), stavy)
        }
        assertEquals(5, vyberPostu(StavUceni(otazky, emptyList()), 0, Random(1)).size)
        assertEquals(3, vyberPostu(StavUceni(otazky.take(3), emptyList()), 0, Random(1)).size)
    }

    @Test
    fun `znamky a vybaveni`() {
        assertEquals(1 + 2 + 3 * ZNAMEK_ZA_TEST, kancelar(1, 2, 3).znamek)
        assertEquals(setOf(Predmet.HRNEK), Kancelar(1).predmety)
        assertEquals(Predmet.LAMPA, Kancelar(1).dalsi)
        assertEquals(Predmet.entries.toSet(), Kancelar(40).predmety)
        assertEquals(null, Kancelar(40).dalsi)
    }

    @Test
    fun `hlasky jdou nacist a zadna skupina neni prazdna`() {
        val h = Hlasky.nacti(File("src/main/assets/hlasky.json").readText())
        listOf(h.uvod, h.posta, h.resty, h.radost, h.povzbuzeni).forEach { skupina ->
            assertTrue(skupina.isNotEmpty() && skupina.none { it.isBlank() })
        }
        assertEquals(h.uvod[1], h.uvod.vyberHlasku(1L + h.uvod.size))
    }

    @Test
    fun `zvuky jsou slysitelne, neprebuzene a bez lupnuti na krajich`() {
        Zvuk.entries.forEach { zvuk ->
            val v = vzorky(zvuk)
            val spicka = v.maxOf { abs(it.toInt()) }
            assertTrue("$zvuk špička $spicka", spicka in 5_000..32_000)
            assertTrue(zvuk.name, abs(v.first().toInt()) < 200 && abs(v.last().toInt()) < 200)
            val wav = ByteBuffer.wrap(doWav(v)).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(44 + v.size * 2, wav.capacity())
            assertEquals(v.size * 2, wav.getInt(40))
        }
    }

    @Test
    fun `cinknuti se serii stoupa nejvys o oktavu`() {
        val vysky = (1..10).map(::vyskaZaSerii)
        assertEquals(vysky.sorted(), vysky)
        assertEquals(1f, vysky.first())
        assertEquals(2f, vysky.last(), 0.001f)
    }
}
