package cz.uz.trener.domain

import cz.uz.trener.odpoved
import cz.uz.trener.otazka
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OdznakyTest {
    private val den = 24 * 60 * 60 * 1000L
    private val otazky = (1..20).map { otazka("o$it") }
    private val okruhy = listOf(Okruh(1, "První"))

    private fun testy(vararg bodu: Int) =
        bodu.mapIndexed { i, b -> DokoncenyTest(i.toLong(), VysledekTestu(b, 30, b >= HRANICE_SLOZENI)) }

    private fun kariera(historie: List<Odpoved> = emptyList(), testy: List<DokoncenyTest> = emptyList()) =
        kariera(StavUceni(otazky, historie), testy, okruhy, ZoneId.of("UTC"))

    private fun Kariera.ma(id: String) = odznaky.single { it.id == id }.ziskany

    @Test
    fun `na zacatku nema nic a je cekatelka`() {
        val k = kariera()
        assertEquals(0, k.ziskanych)
        assertEquals("Čekatelka", k.hodnost.nazev)
        assertEquals("Referentka", k.dalsiHodnost?.nazev)
    }

    @Test
    fun `i neslozeny test da prvni razitko a povyseni`() {
        val k = kariera(testy = testy(5))
        assertTrue(k.ma("test-1"))
        assertFalse(k.ma("slozeno-1"))
        assertEquals("Referentka", k.hodnost.nazev)
    }

    @Test
    fun `rada slozenych se neslozenym prerusi`() {
        assertFalse(kariera(testy = testy(23, 23, 22, 23)).ma("rada-3"))
        assertTrue(kariera(testy = testy(22, 23, 24, 25)).ma("rada-3"))
        // Jednou získaná řada pozdějším neúspěchem nezmizí.
        assertTrue(kariera(testy = testy(23, 23, 23, 10)).ma("rada-3"))
    }

    @Test
    fun `slozeni po neslozenem`() {
        assertFalse(kariera(testy = testy(23, 22)).ma("napravila"))
        assertTrue(kariera(testy = testy(22, 23)).ma("napravila"))
    }

    @Test
    fun `bodove hranice`() {
        assertFalse(kariera(testy = testy(26)).ma("bodu-27"))
        assertTrue(kariera(testy = testy(27)).ma("bodu-27"))
        assertTrue(kariera(testy = testy(30)).ma("bodu-30"))
    }

    @Test
    fun `rada dni se pocita nejdelsi a prazdna odpoved se nepocita`() {
        fun dny(vararg d: Int) = d.map { odpoved("o1", 0, cas = it * den) }
        assertFalse(kariera(dny(0, 1, 3, 4)).ma("dny-3"))
        assertTrue(kariera(dny(0, 1, 2, 9)).ma("dny-3"))
        assertFalse(kariera(dny(0, 1) + odpoved("o1", null, cas = 2 * den)).ma("dny-3"))
    }

    @Test
    fun `okruh je zvladnuty od 90 procent`() {
        fun umi(n: Int) = (1..n).map { odpoved("o$it", 0) }
        assertFalse(kariera(umi(17)).ma("okruh-1"))
        assertTrue(kariera(umi(18)).ma("okruh-1"))
        assertTrue(kariera(umi(10)).ma("umi-pul"))
        assertFalse(kariera(umi(19)).ma("videla-vse"))
    }

    @Test
    fun `nepovedeny test odznaky nevezme`() {
        val umi = otazky.mapIndexed { i, o -> odpoved(o.id, 0, cas = i.toLong()) }
        val zkazene = otazky.map { odpoved(it.id, 1, cas = 100, jistota = null, rezim = Rezim.TEST) }
        val k = kariera(umi + zkazene)
        assertTrue(k.ma("umi-pul"))
        assertTrue(k.ma("okruh-1"))
        assertFalse(kariera(zkazene).ma("umi-pul"))
    }

    @Test
    fun `nove odznaky jsou jen ty, ktere pribyly`() {
        fun postup(k: Kariera, znamek: Int = 0) = Postup(k, Resty(emptyList(), 0), Kancelar(znamek))
        val o = odmena(postup(kariera(testy = testy(22)), 1), postup(kariera(testy = testy(22, 23)), 3))
        assertEquals(2, o.znamek)
        assertEquals(listOf(Predmet.LAMPA), o.predmety)
        assertEquals(setOf("slozeno-1", "napravila"), o.odznaky.map { it.id }.toSet())
        assertNull(o.povyseni)
        assertEquals("Referentka", odmena(postup(kariera()), postup(kariera(testy = testy(5)))).povyseni?.nazev)
    }

    @Test
    fun `se ctyrmi okruhy jde dosahnout nejvyssi hodnosti`() {
        val ctyri = (1..4).map { Okruh(it, "Okruh $it") }
        val sada = (1..40).map { otazka("o$it", okruh = it % 4 + 1) }
        val historie = sada.flatMapIndexed { i, o -> listOf(odpoved(o.id, 0, cas = (i % 14) * den)) }
        val k = kariera(StavUceni(sada, historie), testy(22, *IntArray(29) { 30 }), ctyri, ZoneId.of("UTC"))
        // Zbývají jen čtyři odznaky za poštu a resty.
        assertEquals(k.odznaky.size - 4, k.ziskanych)
        assertNull(k.dalsiHodnost)
    }
}
