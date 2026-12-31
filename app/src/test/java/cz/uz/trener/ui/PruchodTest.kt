package cz.uz.trener.ui

import android.content.Context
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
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
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.uz.trener.Prostredi
import cz.uz.trener.data.BarvaSovy
import cz.uz.trener.data.Denik
import cz.uz.trener.data.DruhUceni
import cz.uz.trener.data.Predvolby
import cz.uz.trener.data.Vzhled
import cz.uz.trener.domain.den
import cz.uz.trener.domain.Hlasky
import cz.uz.trener.domain.Kancelar
import cz.uz.trener.domain.LIMIT_TESTU_MS
import cz.uz.trener.domain.Odmena
import cz.uz.trener.domain.Otazka
import cz.uz.trener.domain.Predmet
import cz.uz.trener.domain.exportNavrhu
import cz.uz.trener.domain.pismeno
import cz.uz.trener.domain.textProChat
import cz.uz.trener.domain.Odpoved
import cz.uz.trener.domain.Rezim
import java.io.File
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    private fun snimek(nazev: String, koren: Int = 0) {
        compose.waitForIdle()
        val soubor = File("build/snimky/$nazev.png").apply { parentFile?.mkdirs() }
        val obraz = compose.onAllNodes(isRoot())[koren].captureToImage().asAndroidBitmap()
        soubor.outputStream().use { obraz.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun cekejNa(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }

    private fun klepni(text: String) = compose.onNodeWithText(text, substring = true).performClick()

    private fun zpet() = compose.onNode(hasContentDescription("Zpět")).performClick()

    private fun zalozka(nazev: String) =
        compose.onNode(hasText(nazev) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()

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
        val predvolby = Predvolby(uvitana = true, osloveni = "Jano", denZkousky = dnes(p) + 49)
        listOf(14, 18, 17, 22, 24, 21, 26).forEach { pridejTest(p, it) }
        compose.setContent { TemaTrener(tmavy) { Navigace(p.repozitar, predvolby, hlasky = hlasky) } }

        cekejNa("Tvoje hodnost")
        compose.onNodeWithText("Ahoj, Jano!").assertExists()
        compose.onNodeWithText("Zkouška za 42 dní").assertExists()
        snimek("$predpona-domu")
        compose.onNodeWithText("Tvoje hodnost").performScrollTo()
        snimek("$predpona-domu-dole")
        compose.onNode(hasContentDescription("Otevřít kancelář", substring = true)).performScrollTo().performClick()
        cekejNa("Pojmenovat sovu")
        snimek("$predpona-kancelar")
        zpet()
        cekejNa("Tvoje hodnost")

        klepni("Učit se")
        cekejNa("Učení, 1 z")
        compose.onNodeWithText("Vím").assertIsNotEnabled()
        // Napoprvé chyba, aby byla vidět obě zvýraznění.
        val otazka = compose.onNode(hasText("Zkušební otázka", substring = true))
            .fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        val (a, b) = Regex("je (\\d+) krát (\\d+)").find(otazka)!!.destructured
        klepni("Vyjde ${a.toInt() * b.toInt() + 1}.")
        snimek("$predpona-uceni-vyber")
        klepni("Vím")
        cekejNa("Tentokrát ne")
        snimek("$predpona-uceni-chyba")
        compose.onNodeWithText("Ověřit v ChatGPT").performScrollTo()
        snimek("$predpona-uceni-chat")

        compose.onNodeWithText("Učení, 1 z", substring = true).assertExists()
        zpet()
        cekejNa("Pokračovat v učení")

        zalozka("Testy")
        cekejNa("Sestavit cvičný test")
        snimek("$predpona-testy")
        klepni("Sestavit cvičný test")
        cekejNa("Začít, 20 otázek")
        snimek("$predpona-cvicny")
        zpet()
        cekejNa("Připravit ostrý test")
        klepni("Připravit ostrý test")
        cekejNa("Než začneš")
        snimek("$predpona-pred-testem")
        klepni("Spustit test")
        cekejNa("Otázka 1 z 30")
        compose.onAllNodes(hasText("Vyjde", substring = true))[1].performClick()
        compose.onNodeWithText("Označit k pozdější kontrole").performScrollTo().performClick()
        compose.waitForIdle()
        // Před odevzdáním nesmí být nikde vidět, co je správně.
        listOf("Správn", "Zdroj", "Tentokrát", "ChatGPT").forEach {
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
        zpet()

        // Zpět z výsledku vede na záložku, odkud test začal, ne do běžícího testu.
        cekejNa("Připravit ostrý test")
        zalozka("Pokrok")
        cekejNa("Co už umíš")
        snimek("$predpona-pokrok")
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Úspěšnost okruhů"))
        snimek("$predpona-pokrok-dole")
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Sbírka"))
        compose.onNodeWithText("Kancelář").assertExists()
        compose.onNodeWithText("Odznaky").performClick()
        cekejNa("Získané")
        snimek("$predpona-odznaky")
        zpet()
        cekejNa("Pokrok")
        zalozka("Nastavení")
        cekejNa("O tobě")
        snimek("$predpona-nastaveni")
        compose.onNodeWithText("Verze").performScrollTo()
        snimek("$predpona-nastaveni-dole")
        p.zavri()
    }

    @Test
    fun `pruchod ve svetlem rezimu`() = ucSeATestuj(tmavy = false, "svetly")

    @Test
    fun `pruchod v tmavem rezimu`() = ucSeATestuj(tmavy = true, "tmavy")

    @Test
    fun `skutecna sada jde ucit i testovat a dlouhe texty se vejdou`() {
        val p = Prostredi(json = { File("../Questions/questions.json").readText() })
        val sada = runBlocking { p.repozitar.banka.sada() }
        assertEquals(300, sada.pouzitelne.size)
        assertTrue(sada.otazky.all { !it.zdroj.isNullOrBlank() && !it.duvod.isNullOrBlank() })
        val nejdelsi = sada.otazky.maxBy { it.text.length + it.odpovedi.sumOf(String::length) }
        var ukazka by mutableStateOf(false)
        compose.setContent {
            TemaTrener(false) {
                if (ukazka) {
                    val dotaz = StavObrazovkyUceni.Dotaz(nejdelsi, listOf(1, 0, 2), 5, 20, nejdelsi.spravna, vyhodnoceno = true)
                    UceniObrazovka(dotaz, {}, {}, {}, {}, {})
                } else {
                    Navigace(p.repozitar, hlasky = hlasky)
                }
            }
        }
        cekejNa("Tvoje hodnost")
        compose.onAllNodesWithText("Klíč není úplný").assertCountEquals(0)
        snimek("skutecna-domu")
        zalozka("Testy")
        cekejNa("Sestavit cvičný test")
        klepni("Sestavit cvičný test")
        cekejNa("Začít, 20 otázek")
        snimek("skutecna-cvicny")
        zpet()
        cekejNa("Připravit ostrý test")
        klepni("Připravit ostrý test")
        cekejNa("Než začneš")
        klepni("Spustit test")
        cekejNa("Otázka 1 z 30")
        snimek("skutecna-test")
        ukazka = true
        snimek("skutecna-nejdelsi")
        p.zavri()
    }

    /** Den, který pro prostředí platí na začátku testu. */
    private fun dnes(p: Prostredi) = den(p.ted, ZoneId.systemDefault())

    @Test
    fun `prvni spusteni a nastaveni`() {
        val p = Prostredi()
        var predvolby by mutableStateOf(Predvolby())
        compose.setContent {
            TemaTrener(predvolby.vzhled == Vzhled.TMAVY) {
                Navigace(p.repozitar, predvolby, onUprav = { predvolby = it(predvolby) }, hlasky = hlasky)
            }
        }
        cekejNa("Ahoj, tady sova")
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("Jano")
        snimek("uvitani-1")
        klepni("Pokračovat")
        cekejNa("Pojmenuj si mě")
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("Berta")
        compose.onNodeWithText("Rezavá").performScrollTo().performClick()
        snimek("uvitani-2")
        klepni("Pokračovat")
        cekejNa("Kdy to vypukne?")
        snimek("uvitani-3")
        klepni("Zatím nevím")
        cekejNa("Uložit")
        snimek("uvitani-kalendar", koren = 1)
        klepni("Zrušit")
        klepni("Jdeme na to")
        cekejNa("Ahoj, Jano!")
        assertEquals(Predvolby(uvitana = true, osloveni = "Jano", jmenoSovy = "Berta", barvaSovy = BarvaSovy.REZAVA), predvolby)

        zalozka("Nastavení")
        cekejNa("O tobě")
        // Dialog se jménem tu chybí: textové pole v dialogu se v Robolectricu nikdy neustálí, ani holé z knihovny.
        compose.onNodeWithText("Tmavý").performScrollTo().performClick()
        compose.onNodeWithText("Zvuky").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(Vzhled.TMAVY, predvolby.vzhled)
        assertFalse(predvolby.zvuky)
        compose.onNodeWithText("Písma a licence").performScrollTo().performClick()
        cekejNa("SIL OPEN FONT LICENSE")
        zpet()
        cekejNa("O tobě")
        p.zavri()
    }

    @Test
    fun `kontrola pres ChatGPT nezmeni klic a jde poslat dal`() {
        val p = Prostredi()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sada = runBlocking { p.repozitar.banka.sada() }
        var predvolby by mutableStateOf(Predvolby(uvitana = true))
        compose.setContent {
            TemaTrener(false) { Navigace(p.repozitar, predvolby, onUprav = { predvolby = it(predvolby) }, hlasky = hlasky) }
        }
        cekejNa("Tvoje hodnost")
        zalozka("Nastavení")
        cekejNa("O tobě")
        compose.onNodeWithText("Kontrola odpovědí").performScrollTo().performClick()
        cekejNa("Zkontrolováno 0 z 40")
        klepni("1. Zkopírovat 10 otázek")
        cekejNa("Zkopírováno")
        val davka = sada.otazky.take(10)
        assertEquals(textProChat(davka), context.zeSchranky())
        assertEquals(davka.map { it.id }.toSet(), predvolby.kopirovane)

        // První odpověď jinak než klíč, druhá souhlasí, třetí je vadná.
        fun odpoved(o: Otazka, moznost: Int) = "ID: ${o.id}\nSPRÁVNĚ: ${pismeno(moznost)}\nZNĚNÍ: ${o.odpovedi[moznost]}\n" +
            "ZDROJ: smyšlený předpis, § 1\nODKAZ: https://example.com/\nDŮVOD: Plyne to z § 1.\nJISTOTA: nízká\nKONEC\n"
        val (a, b, c) = davka
        context.zkopiruj(odpoved(a, (a.spravna!! + 1) % 3) + odpoved(b, b.spravna!!) + odpoved(c, 0).replace("JISTOTA", "JINAK"))
        klepni("3. Vložit odpověď")
        cekejNa("Uloženo: 2 odpovědi")
        compose.onNodeWithText("Otázka ${c.id}: chybí řádek JISTOTA.").assertExists()
        cekejNa("Zkontrolováno 2 z 40")
        snimek("kontrola")
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(a.text))
        snimek("kontrola-navrh")
        assertEquals(sada.klic, runBlocking { p.repozitar.banka.sada().klic })

        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Poslat Filipovi"))
        // Klepnout tu nejde: FileProvider na Windows neumí cesty se zpětným lomítkem.
        val export = runBlocking { exportNavrhu(sada, p.repozitar.navrhy.first(), p.ted) }
        assertTrue(a.id in export && b.id in export && c.id !in export)
        p.zavri()
    }

    @Test
    fun `po padu nabidne hlaseni`() {
        val p = Prostredi()
        val slozka = File(ApplicationProvider.getApplicationContext<Context>().filesDir, "denik-test")
        val denik = Denik(slozka) { p.ted }.apply { pad("main", IllegalStateException("rozbité")) }
        compose.setContent { TemaTrener(false) { Navigace(p.repozitar, hlasky = hlasky, denik = denik) } }
        cekejNa("Aplikace minule spadla")
        compose.onNodeWithText("Nahlásit").performScrollTo()
        snimek("pad-domu")
        klepni("Nahlásit")
        cekejNa("Co se stalo?")
        compose.onNode(hasSetTextAction()).performTextInput("Klepla jsem na Testy.")
        snimek("pad-hlaseni")
        compose.onNodeWithText("Ukázat, co se pošle").performScrollTo().performClick()
        cekejNa("rozbité")
        zpet()
        cekejNa("Aplikace minule spadla")
        compose.onNodeWithText("Zahodit").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Aplikace minule spadla").assertCountEquals(0)
        assertFalse(denik.novyPad.value)
        assertTrue("Obrazovka CilHlaseni" in denik.vypisUdalosti())
        assertTrue(hlaseniSPopisem(" popis ", "údaje").startsWith("== Co se stalo ==\npopis\n\n"))
        p.zavri()
    }

    @Test
    fun `nouzova obrazovka jde i bez databaze`() {
        var znovu = false
        compose.setContent { TemaTrener(false) { HlaseniObrazovka({ "údaje" }, {}, onZnovu = { znovu = true }) } }
        cekejNa("Něco se rozbilo")
        snimek("nouze")
        klepni("Zkusit spustit znovu")
        assertTrue(znovu)
    }

    @Test
    fun `cvicny test bere jen vybrane okruhy`() {
        val p = Prostredi()
        compose.setContent { TemaTrener(false) { Navigace(p.repozitar, hlasky = hlasky) } }
        val sada = runBlocking { p.repozitar.banka.sada() }
        cekejNa("Tvoje hodnost")
        zalozka("Testy")
        cekejNa("Sestavit cvičný test")
        klepni("Sestavit cvičný test")
        cekejNa("Začít, 20 otázek")
        // Bez chyb v historii není co opravovat.
        compose.onNodeWithText("Chyby").performScrollTo().performClick()
        compose.onNodeWithText("Začít").assertIsNotEnabled()
        compose.onNodeWithText("Nové").performClick()
        compose.onNodeWithText("10").performScrollTo().performClick()
        val okruhy = sada.pouzitelne.map { it.okruh }.distinct().sorted()
        okruhy.drop(1).forEach { compose.onNodeWithText(sada.nazevOkruhu(it)).performScrollTo().performClick() }
        klepni("Začít, ")
        cekejNa("Učení, 1 z")
        val sezeni = runBlocking {
            p.repozitar.rozdelanaUceni.first().single()
        }
        val podleId = sada.pouzitelne.associateBy { it.id }
        assertTrue(sezeni.otazky.isNotEmpty() && sezeni.otazky.all { podleId.getValue(it).okruh == okruhy.first() })
        zpet()
        // Zpět nevede do sestavování, ale rovnou na záložku.
        cekejNa("Připravit ostrý test")
        p.zavri()
    }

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
        snimek("bez-klice")
        zalozka("Testy")
        cekejNa("Sestavit cvičný test")
        compose.onNodeWithText("Sestavit cvičný test").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Připravit ostrý test").performScrollTo().assertIsNotEnabled()
        p.zavri()
    }

    @Test
    fun `test po limitu prejde na vysledek sam`() {
        val p = Prostredi()
        compose.setContent { TemaTrener(false) { Navigace(p.repozitar, hlasky = hlasky) } }
        cekejNa("Tvoje hodnost")
        zalozka("Testy")
        cekejNa("Připravit ostrý test")
        klepni("Připravit ostrý test")
        cekejNa("Než začneš")
        klepni("Spustit test")
        cekejNa("Otázka 1 z 30")
        p.ted += LIMIT_TESTU_MS
        compose.waitUntil(10_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS)
            compose.onAllNodesWithText("Nesloženo").fetchSemanticsNodes().isNotEmpty()
        }
        p.zavri()
    }
}
