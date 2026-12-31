package cz.uz.trener.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.uz.trener.Prostredi
import cz.uz.trener.domain.Jistota
import cz.uz.trener.domain.LIMIT_TESTU_MS
import cz.uz.trener.domain.Rezim
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SezeniTest {
    private val p = Prostredi()
    private val repo = p.repozitar

    @Before
    fun pred() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun po() {
        p.zavri()
        Dispatchers.resetMain()
    }

    private fun zkouska(blok: suspend CoroutineScope.() -> Unit) = runBlocking { withTimeout(20_000, blok) }

    private suspend inline fun <reified T> Flow<*>.cekej(): T = filterIsInstance<T>().first()

    private suspend fun uceni(id: Long) =
        UceniViewModel(id, repo).also { it.stav.first { s -> s !is StavObrazovkyUceni.Nacita } }

    private suspend fun test(id: Long) =
        TestViewModel(id, repo).also { it.stav.first { s -> s !is StavTestu.Nacita } }

    private val UceniViewModel.dotaz get() = stav.value as StavObrazovkyUceni.Dotaz
    private val TestViewModel.bezi get() = stav.value as StavTestu.Bezi

    @Test
    fun `po zamichani se ulozi puvodni cislo moznosti, jistota i rezim`() = zkouska {
        val id = checkNotNull(repo.zacniUceni(repo.stavUceni.first(), 20))
        val vm = uceni(id)
        val ocekavane = (0 until 8).map { i ->
            // Klepnutí na první řádek obrazovky, ať je na něm zamíchaná kterákoli možnost.
            val naObrazovce = vm.dotaz.poradi.first()
            val otazka = vm.dotaz.otazka.id
            p.ted += 2_000
            vm.vyber(naObrazovce)
            val jistota = if (i % 2 == 0) Jistota.VIM else Jistota.NEJISTA
            vm.potvrd(jistota)
            vm.dalsi()
            Triple(otazka, naObrazovce, jistota)
        }
        repo.pockejNaZapisy()
        val ulozene = repo.odpovediSezeni(id)
        assertEquals(ocekavane, ulozene.map { Triple(it.otazkaId, it.zvolena, it.jistota) })
        assertTrue(ulozene.all { it.rezim == Rezim.UCENI && it.trvaniMs == 2_000L })
    }

    @Test
    fun `dvojite potvrzeni ulozi jednu odpoved`() = zkouska {
        val vm = uceni(checkNotNull(repo.zacniUceni(listOf("zk-001", "zk-002"))))
        vm.vyber(0)
        vm.potvrd(Jistota.VIM)
        vm.potvrd(Jistota.VIM)
        repo.pockejNaZapisy()
        assertEquals(1, repo.historie.first().size)
    }

    @Test
    fun `chyba se vrati a uceni jde po ukonceni aplikace dokoncit`() = zkouska {
        val id = checkNotNull(repo.zacniUceni(listOf("zk-001", "zk-002")))
        val prvni = uceni(id)
        val chybna = prvni.dotaz.otazka
        prvni.vyber((checkNotNull(chybna.spravna) + 1) % 3)
        prvni.potvrd(Jistota.VIM)
        assertEquals(3, prvni.dotaz.celkem)

        // Nový ViewModel = aplikace spuštěná znovu.
        val druhe = uceni(id)
        assertEquals("zk-002", druhe.dotaz.otazka.id)
        repeat(2) {
            druhe.vyber(checkNotNull(druhe.dotaz.otazka.spravna))
            druhe.potvrd(Jistota.VIM)
            druhe.dalsi()
        }
        val souhrn = druhe.stav.value as StavObrazovkyUceni.Souhrn
        assertTrue(souhrn.prave)
        assertEquals(1, souhrn.napoprve)
        assertEquals(2, souhrn.celkem)
        assertEquals(listOf("zk-001"), souhrn.chyby.map { it.id })
        repo.pockejNaZapisy()
        assertNull(repo.rozdelaneUceni.first())
        // Znovu otevřený souhrn už neslaví.
        assertFalse((uceni(id).stav.value as StavObrazovkyUceni.Souhrn).prave)
    }

    @Test
    fun `serie spravnych roste a chyba ji vynuluje`() = zkouska {
        val vm = uceni(checkNotNull(repo.zacniUceni((1..4).map { "zk-00$it" })))
        val serie = listOf(true, true, false, true).map { spravne ->
            val spravna = checkNotNull(vm.dotaz.otazka.spravna)
            vm.vyber(if (spravne) spravna else (spravna + 1) % 3)
            vm.potvrd(Jistota.VIM)
            vm.dotaz.serie.also { vm.dalsi() }
        }
        assertEquals(listOf(1, 2, 0, 1), serie)
    }

    @Test
    fun `test prezije ukonceni aplikace se spravnym casem`() = zkouska {
        val id = repo.zacniTest()
        val prvni = test(id)
        val otazka = prvni.bezi.otazka.id
        prvni.vyber(1)
        prvni.vyber(2)
        prvni.prepniOznaceni()
        prvni.jdiNa(7)

        p.ted += 10 * 60_000
        val druhy = test(id)
        assertEquals(20 * 60_000L, druhy.bezi.zbyvaMs)
        assertEquals(mapOf(otazka to 2), druhy.bezi.odpovedi)
        assertEquals(setOf(otazka), druhy.bezi.oznacene)
        assertEquals(7, druhy.bezi.pozice)
        assertEquals(prvni.bezi.otazky, druhy.bezi.otazky)
    }

    @Test
    fun `po vyprseni se test sam odevzda a prazdne odpovedi jsou chyba`() = zkouska {
        val id = repo.zacniTest()
        val vm = test(id)
        vm.vyber(checkNotNull(vm.bezi.otazka.spravna))
        p.ted += LIMIT_TESTU_MS
        vm.stav.cekej<StavTestu.Odevzdano>()

        val sezeni = checkNotNull(repo.sezeni(id))
        assertEquals(sezeni.limitDo, sezeni.konec)
        assertEquals(listOf(1, 30, false), listOf(sezeni.spravne, sezeni.celkem, sezeni.slozeno))
        assertEquals(29, repo.odpovediSezeni(id).count { it.zvolena == null })
    }

    @Test
    fun `test vyprsely pri vypnute aplikaci odevzda uz uvod`() = zkouska {
        val id = repo.zacniTest()
        p.ted += LIMIT_TESTU_MS * 3
        val uvod = UvodViewModel(repo)
        uvod.stav.first { it is StavUvodu.Pripraveno && it.kariera.ziskanych > 0 }
        val sezeni = checkNotNull(repo.sezeni(id))
        assertEquals(sezeni.limitDo, sezeni.konec)
    }

    @Test
    fun `odpoved po limitu ani druhe odevzdani nic nezmeni`() = zkouska {
        val id = repo.zacniTest()
        val vm = test(id)
        val otazka = vm.bezi.otazka
        p.ted += LIMIT_TESTU_MS
        vm.vyber(checkNotNull(otazka.spravna))
        vm.stav.cekej<StavTestu.Odevzdano>()
        val pred = repo.odpovediSezeni(id)
        repo.odevzdejTest(id)
        assertEquals(pred, repo.odpovediSezeni(id))
        assertEquals(0, repo.sezeni(id)?.spravne)
    }

    @Test
    fun `23 spravnych je slozeno a vysledek ukaze chyby i odznaky`() = zkouska {
        val id = repo.zacniTest()
        val vm = test(id)
        repeat(30) { i ->
            vm.jdiNa(i)
            val spravna = checkNotNull(vm.bezi.otazka.spravna)
            vm.vyber(if (i < 23) spravna else (spravna + 1) % 3)
        }
        // Dokud není odevzdáno, odpovědi se do historie nepočítají.
        repo.pockejNaZapisy()
        assertTrue(repo.historie.first().isEmpty())
        vm.odevzdej()
        vm.stav.cekej<StavTestu.Odevzdano>()

        val vysledek = VysledekViewModel(id, repo).stav.cekej<StavVysledku>()
        assertTrue(vysledek.test.vysledek.slozeno)
        assertFalse(vysledek.test.upraveny)
        assertEquals(7, vysledek.chyby.size)
        assertEquals(30, vysledek.okruhy.sumOf { it.uspesnost.celkem })
        assertTrue(vysledek.odmena.odznaky.map { it.id }.containsAll(listOf("test-1", "slozeno-1")))
    }
}
