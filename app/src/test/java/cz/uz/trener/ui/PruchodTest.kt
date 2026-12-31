package cz.uz.trener.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.uz.trener.Prostredi
import cz.uz.trener.data.DruhUceni
import cz.uz.trener.domain.Hlasky
import cz.uz.trener.domain.Kancelar
import cz.uz.trener.domain.LIMIT_TESTU_MS
import cz.uz.trener.domain.Odmena
import cz.uz.trener.domain.Predmet
import cz.uz.trener.domain.Odpoved
import cz.uz.trener.domain.Rezim
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Projde aplikaci jako uživatelka a uloží snímky do app/build/snimky. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h740dp-xhdpi")
class PruchodTest {
    @get:Rule
    val compose = createComposeRule()

    private val hlasky = Hlasky.nacti(File("src/main/assets/hlasky.json").readText())

    private fun snimek(nazev: String) {
        compose.waitForIdle()
        val soubor = File("build/snimky/$nazev.png").apply { parentFile?.mkdirs() }
        val obraz = compose.onAllNodes(isRoot())[0].captureToImage().asAndroidBitmap()
        soubor.outputStream().use { obraz.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun cekejNa(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }

    private fun klepni(text: String) = compose.onNodeWithText(text, substring = true).performClick()

    private fun pridejTest(p: Prostredi, spravnych: Int) = runBlocking {
        val r = p.repozitar
        val id = r.zacniTest()
        val klic = r.banka.sada().klic
        checkNotNull(r.sezeni(id)).otazky.forEachIndexed { i, otazka ->
            val spravna = klic.getValue(otazka)
            val zvolena = if (i < spravnych) spravna else (spravna + 1) % 3
            r.ulozOdpovedTestu(Odpoved(otazka, zvolena, p.ted, 1_000, null, Rezim.TEST, id))
        }
        r.odevzdejTest(id)
        p.ted += 24 * 60 * 60 * 1_000L
    }

    private fun ucSeATestuj(tmavy: Boolean, predpona: String) {
        val p = Prostredi()
        listOf(14, 18, 17, 22, 24, 21, 26).forEach { pridejTest(p, it) }
        compose.setContent { TemaTrener(tmavy) { Navigace(p.repozitar, hlasky = hlasky) } }

        cekejNa("Tvoje hodnost")
        snimek("$predpona-uvod")
        compose.onNodeWithText("Resty").performScrollTo()
        snimek("$predpona-uvod-resty")
        compose.onNode(hasContentDescription("Otevřít kancelář", substring = true)).performScrollTo().performClick()
        cekejNa("Pojmenovat sovu")
        snimek("$predpona-kancelar")
        compose.onNode(hasContentDescription("Zpět na úvod")).performClick()
        cekejNa("Tvoje hodnost")

        klepni("Učit se")
        cekejNa("Učení, 1 z")
        compose.onNodeWithText("Vím").assertIsNotEnabled()
        // Napoprvé chyba, aby byla vidět obě zvýraznění.
        val otazka = compose.onNode(hasText("Zkušební otázka", substring = true))
            .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
        val (a, b) = Regex("je (\\d+) krát (\\d+)").find(otazka)!!.destructured
        klepni("Vyjde ${a.toInt() * b.toInt() + 1}.")
        snimek("$predpona-uceni-vyber")
        klepni("Vím")
        cekejNa("Tentokrát ne")
        snimek("$predpona-uceni-chyba")

        compose.onNodeWithText("Učení, 1 z", substring = true).assertExists()
        compose.onNode(hasContentDescription("Zpět na úvod")).performClick()
        cekejNa("Pokračovat v učení")

        klepni("Ostrý test")
        cekejNa("Otázka 1 z 30")
        compose.onAllNodes(hasText("Vyjde", substring = true))[1].performClick()
        compose.onNodeWithText("Označit k pozdější kontrole").performScrollTo().performClick()
        compose.waitForIdle()
        // Před odevzdáním nesmí být nikde vidět, co je správně.
        listOf("Správn", "Zdroj", "Tentokrát").forEach {
            compose.onAllNodesWithText(it, substring = true).assertCountEquals(0)
        }
        snimek("$predpona-test")
        klepni("Přehled otázek (1 z 30)")
        snimek("$predpona-test-prehled")
        klepni("Odevzdat test")
        compose.onNode(isDialog()).assertExists()
        compose.onNodeWithText("Bez odpovědi: 29 otázek.", substring = true).assertExists()
        compose.onNodeWithText("Odevzdat").performClick()
        cekejNa("Nesloženo")
        snimek("$predpona-vysledek")
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Bez odpovědi"))
        snimek("$predpona-vysledek-chyby")
        compose.onNode(hasContentDescription("Zpět na úvod")).performClick()

        cekejNa("Odznaky (")
        compose.onNodeWithText("Výsledky testů a okruhů").performScrollTo().performClick()
        cekejNa("Body v posledních testech")
        snimek("$predpona-prehled")
        compose.onNode(hasContentDescription("Zpět na úvod")).performClick()
        cekejNa("Odznaky (")
        compose.onNodeWithText("Odznaky (", substring = true).performScrollTo().performClick()
        cekejNa("Získané")
        snimek("$predpona-odznaky")
        p.zavri()
    }

    @Test
    fun `pruchod ve svetlem rezimu`() = ucSeATestuj(tmavy = false, "svetly")

    @Test
    fun `pruchod v tmavem rezimu`() = ucSeATestuj(tmavy = true, "tmavy")

    /** Oslavy se fotí uprostřed animace, hodiny proto posouvá test. */
    @Test
    fun `oslavy`() {
        val p = Prostredi()
        val r = p.repozitar
        val klic = runBlocking { r.banka.sada().klic }
        val prubeh = runBlocking {
            pridejTest(p, 20)
            pridejTest(p, 27)
            r.prubeh.first()
        }
        val test = prubeh.testy.first()
        val otazka = prubeh.sada.otazky.first()
        var obsah by mutableStateOf<@Composable () -> Unit>({})
        compose.setContent { TemaTrener(false) { Box(Modifier.fillMaxSize()) { obsah() } } }
        compose.mainClock.autoAdvance = false

        fun ukaz(nazev: String, posun: Long, novy: @Composable () -> Unit) {
            compose.runOnIdle { obsah = novy }
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            compose.mainClock.advanceTimeByFrame()
            compose.mainClock.advanceTimeBy(posun)
            compose.waitForIdle()
            compose.onRoot().captureToImage() // první snímek po výměně obsahu bývá ještě starý
            val soubor = File("build/snimky/$nazev.png").apply { parentFile?.mkdirs() }
            val obraz = compose.onAllNodes(isRoot())[0].captureToImage().asAndroidBitmap()
            soubor.outputStream().use { obraz.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        val dotaz = StavObrazovkyUceni.Dotaz(otazka, listOf(1, 0, 2), 5, 20, klic.getValue(otazka.id))
        var stav by mutableStateOf(dotaz)
        val uceni: @Composable () -> Unit = { UceniObrazovka(stav, {}, {}, {}, {}, {}) }
        compose.runOnIdle { obsah = uceni }
        compose.mainClock.advanceTimeBy(300)
        stav = dotaz.copy(vyhodnoceno = true, serie = 1)
        ukaz("oslava-1-spravne", 250, uceni)
        stav = dotaz.copy(cislo = 6, vyhodnoceno = true, serie = 5)
        ukaz("oslava-2-serie", 500, uceni)

        val vysledek = StavVysledku(test, emptyList(), emptyList(), prubeh.odmenaZaSezeni(test.sezeniId), Kancelar(4))
        val slozeno: @Composable () -> Unit = { VysledekObrazovka(vysledek, prave = true, {}, {}) }
        ukaz("oslava-3-ohnostroj", 1_000, slozeno)
        ukaz("oslava-4-ohnostroj", 900, slozeno)
        // Dotyk oslavu ukončí.
        compose.onAllNodes(isRoot())[0].performTouchInput { click(topCenter) }
        ukaz("oslava-5-po-klepnuti", 100, slozeno)

        val vyrizeno = StavObrazovkyUceni.Souhrn(
            napoprve = 4, celkem = 5, chyby = emptyList(), prave = true,
            odmena = Odmena(vyrizenychRestu = 2, znamek = 2, predmety = listOf(Predmet.LAMPA)),
            druh = DruhUceni.RESTY, kancelar = Kancelar(4),
        )
        val resty: @Composable () -> Unit = {
            CompositionLocalProvider(LokalniHlasky provides hlasky) { UceniObrazovka(vyrizeno, {}, {}, {}, {}, {}) }
        }
        ukaz("oslava-6-skartovacka", 800, resty)
        listOf(Nalada.KLID to 0, Nalada.RADOST to 40, Nalada.POVZBUZENI to 10).forEach { (nalada, znamek) ->
            ukaz("sova-$nalada", 300) {
                key(nalada) {
                    Column(Modifier.fillMaxSize().background(barvy.top)) {
                        SovaVKancelari(Kancelar(znamek).predmety, nalada, "Sova $nalada")
                    }
                }
            }
        }
        p.zavri()
    }

    @Test
    fun `bez klice nejde zacit a uvod rekne proc`() {
        val p = Prostredi(json = { File("../Questions/questions.json").readText().replace(Regex("\"spravna\": \\d"), "\"spravna\": null") })
        compose.setContent { TemaTrener(false) { Navigace(p.repozitar, hlasky = hlasky) } }
        cekejNa("Klíč není úplný")
        compose.onNodeWithText("Učit se").assertIsNotEnabled()
        compose.onNodeWithText("Ostrý test").assertIsNotEnabled()
        snimek("bez-klice")
        p.zavri()
    }

    @Test
    fun `test po limitu prejde na vysledek sam`() {
        val p = Prostredi()
        compose.setContent { TemaTrener(false) { Navigace(p.repozitar, hlasky = hlasky) } }
        cekejNa("Tvoje hodnost")
        klepni("Ostrý test")
        cekejNa("Otázka 1 z 30")
        p.ted += LIMIT_TESTU_MS
        compose.waitUntil(10_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS)
            compose.onAllNodesWithText("Nesloženo").fetchSemanticsNodes().isNotEmpty()
        }
        p.zavri()
    }
}
