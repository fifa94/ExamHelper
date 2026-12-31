package cz.uz.trener.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.uz.trener.Aplikace
import cz.uz.trener.Prostredi
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DenikTest {
    @get:Rule
    val slozka = TemporaryFolder()
    private var ted = 1_800_000_000_000L

    private fun denik() = Denik(slozka.root) { ted }

    @Test
    fun `pad prezije restart, upozorni jednou a vypis zustane`() {
        val prvni = denik()
        ted += 60_000
        prvni.pad("main", IllegalStateException("rozbité", RuntimeException("příčina")))

        val druhy = denik()
        assertTrue(druhy.novyPad.value)
        assertFalse(druhy.padaPriStartu)
        assertTrue("rozbité" in druhy.vypisPadu() && "příčina" in druhy.vypisPadu() && "DenikTest.kt" in druhy.vypisPadu())
        druhy.vyrizeno()
        assertFalse(denik().novyPad.value)
        assertTrue("rozbité" in denik().vypisPadu())
    }

    @Test
    fun `pad hned po startu zapne nouzovy rezim, dokud to nezkusi znovu`() {
        denik().pad("main", RuntimeException("x"))
        assertTrue(denik().padaPriStartu)
        denik().zkusitZnovu()
        assertFalse(denik().padaPriStartu)
    }

    @Test
    fun `denik neroste a nezapisovatelna slozka aplikaci neshodi`() {
        val denik = denik()
        repeat(5_000) { denik.zapis("událost číslo $it") }
        assertTrue(File(slozka.root, "udalosti.txt").length() < 80_000)
        assertTrue("událost číslo 4999" in denik.vypisUdalosti())

        val soubor = slozka.newFile("soubor")
        Denik(soubor) { ted }.apply { zapis("a"); pad("main", RuntimeException("b")); vyrizeno(); zkusitZnovu() }
    }

    @Test
    fun `hlidani pad zapise a preda dal`() {
        val puvodni = Thread.getDefaultUncaughtExceptionHandler()
        try {
            var predano: Throwable? = null
            Thread.setDefaultUncaughtExceptionHandler { _, e -> predano = e }
            denik().hlidejPady()
            Thread({ error("spadlo") }, "pokus").apply { start(); join() }
            assertNotNull(predano)
            assertTrue("vlákno pokus" in denik().vypisPadu())
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(puvodni)
        }
    }

    @Test
    fun `hlaseni ma vse k ladeni a zadna jmena`() = runBlocking {
        val p = Prostredi()
        val context = ApplicationProvider.getApplicationContext<Aplikace>()
        val denik = denik().apply { zapis("Obrazovka Testy"); pad("main", RuntimeException("rozbité")) }
        p.repozitar.zacniUceni(p.repozitar.stavUceni.first(), 5)
        val text = sestavHlaseni(context, denik, p.repozitar, Predvolby(osloveni = "Jano", jmenoSovy = "Berta"))
        listOf("Verze ", "Android ", "Sada 1, 40 otázek", "Rozdělané: UCENI BEZNE", "rozbité", "Obrazovka Testy").forEach {
            assertTrue(it, it in text)
        }
        assertFalse("Jano" in text || "Berta" in text)

        // Rozbitá databáze nesmí zabránit odeslání výpisu pádu.
        p.zavri()
        val bezDb = sestavHlaseni(context, denik, p.repozitar, null)
        assertTrue("rozbité" in bezDb)
        // Nouzový režim nemá ani databázi, ani nastavení.
        assertTrue("rozbité" in sestavHlaseni(context, denik, null, null))
        assertEquals(1, Regex("== Pády ==").findAll(bezDb).count())
    }
}
