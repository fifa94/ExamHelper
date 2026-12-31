package cz.uz.trener.domain

import cz.uz.trener.zkusebniJson
import cz.uz.trener.zkusebniSada
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KontrolaSadyTest {
    private fun sada(verze: Int = 1, otazky: String) = """{"verze": $verze, "otazky": [$otazky]}"""

    private fun json(id: String = "a", odpovedi: String = """["x","y","z"]""", spravna: String = "0") =
        """{"id":"$id","okruh":1,"text":"T","odpovedi":$odpovedi,"spravna":$spravna}"""

    private fun chyby(json: String, verze: Int = 0) =
        (zkontrolujSadu(json, verze) as VysledekKontroly.Neuspech).chyby

    @Test
    fun `ostra sada ma 300 otazek a projde kontrolou`() {
        val vysledek = zkontrolujSadu(File("../Questions/questions.json").readText(), 0)
        assertTrue(vysledek.toString().take(500), vysledek is VysledekKontroly.Uspech)
        assertEquals(300, (vysledek as VysledekKontroly.Uspech).sada.otazky.size)
    }

    @Test
    fun `zkusebni sada ma 40 otazek s klicem a ruznymi moznostmi`() {
        val sada = zkusebniSada()
        assertEquals(40, sada.pouzitelne.size)
        assertTrue(sada.otazky.all { it.odpovedi.toSet().size == 3 })
    }

    @Test
    fun `starsi verze neprojde, stejna a novejsi ano`() {
        assertTrue(chyby(sada(2, json()), verze = 3).single().contains("novější verze 3"))
        assertTrue(zkontrolujSadu(sada(3, json()), 3) is VysledekKontroly.Uspech)
        assertTrue(zkontrolujSadu(sada(4, json()), 3) is VysledekKontroly.Uspech)
    }

    @Test
    fun `duplicitni ID neprojde`() {
        assertEquals(listOf("Otázka a je v souboru 2krát."), chyby(sada(otazky = "${json()},${json()}")))
    }

    @Test
    fun `dve moznosti neprojdou`() {
        assertTrue(chyby(sada(otazky = json(odpovedi = """["x","y"]"""))).single().contains("má jich 2"))
    }

    @Test
    fun `klic 3 a zaporny klic neprojdou`() {
        assertTrue(chyby(sada(otazky = json(spravna = "3"))).single().contains("neplatný klíč 3"))
        assertTrue(chyby(sada(otazky = json(spravna = "-1"))).single().contains("neplatný klíč -1"))
    }

    @Test
    fun `klic null projde, ale otazka se nepouzije`() {
        val sada = (zkontrolujSadu(sada(otazky = json(spravna = "null")), 0) as VysledekKontroly.Uspech).sada
        assertNull(sada.otazky.single().spravna)
        assertTrue(sada.pouzitelne.isEmpty())
    }

    @Test
    fun `poskozeny JSON neprojde`() {
        assertEquals(1, chyby(zkusebniJson().dropLast(20)).size)
        assertEquals(1, chyby("").size)
        assertEquals(1, chyby("""{"neco": 1}""").size)
    }

    @Test
    fun `prazdna sada neprojde`() {
        assertEquals(listOf("V souboru není žádná otázka."), chyby(sada(otazky = "")))
    }

    @Test
    fun `vypisou se vsechny chyby najednou`() {
        assertEquals(2, chyby(sada(otazky = "${json("a", spravna = "7")},${json("b", odpovedi = "[]")}")).size)
    }
}
