package cz.uz.trener.domain

import cz.uz.trener.odpoved
import cz.uz.trener.otazka
import cz.uz.trener.zkusebniSada
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class OstryTestTest {
    private val klic = (1..30).associate { "o$it" to 1 }

    private fun odpovedi(spravnych: Int, zbytek: Int?) =
        (1..30).map { odpoved("o$it", if (it <= spravnych) 1 else zbytek, jistota = null, rezim = Rezim.TEST) }

    @Test
    fun `vylosuje 30 ruznych otazek`() {
        repeat(100) { seminko ->
            val test = losujTest(zkusebniSada().otazky, random = Random(seminko))
            assertEquals(30, test.map { it.id }.toSet().size)
        }
    }

    @Test
    fun `losuje jen otazky s klicem`() {
        val otazky = (1..30).map { otazka("s$it") } + (1..30).map { otazka("bez$it", spravna = null) }
        assertTrue(losujTest(otazky, random = Random(1)).all { it.spravna != null })
    }

    @Test
    fun `s malo otazkami test nevznikne`() {
        assertThrows(IllegalArgumentException::class.java) {
            losujTest((1..29).map { otazka("o$it") }, random = Random(1))
        }
    }

    @Test
    fun `jina nahoda da jiny test`() {
        val otazky = zkusebniSada().otazky
        assertNotEquals(losujTest(otazky, random = Random(1)), losujTest(otazky, random = Random(2)))
    }

    @Test
    fun `22 spravnych je neslozeno, 23 slozeno`() {
        assertEquals(VysledekTestu(22, 30, false), vyhodnotTest(odpovedi(22, zbytek = 0), klic))
        assertEquals(VysledekTestu(23, 30, true), vyhodnotTest(odpovedi(23, zbytek = 0), klic))
    }

    @Test
    fun `prazdna odpoved je chyba`() {
        assertEquals(VysledekTestu(22, 30, false), vyhodnotTest(odpovedi(22, zbytek = null), klic))
    }

    @Test
    fun `prazdna odpoved neni spravna ani bez klice`() {
        assertFalse(odpoved("neznama", null).jeSpravne(klic))
    }
}
