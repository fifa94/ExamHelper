package cz.uz.trener.data

import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.uz.trener.Aplikace
import cz.uz.trener.Prostredi
import cz.uz.trener.domain.Jistota
import cz.uz.trener.domain.Rezim
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabazeTest {
    private val p = Prostredi()

    @After
    fun po() = p.zavri()

    @Test
    fun `ulozi a precte sezeni, odpoved i navrh`() = runBlocking {
        val sezeni = Sezeni(
            rezim = Rezim.TEST, zacatek = 1, limitDo = 2, otazky = listOf("a", "b\"c"), oznacene = listOf("a"),
        )
        val id = p.db.sezeni().vloz(sezeni)
        assertEquals(sezeni.copy(id = id), p.db.sezeni().podleId(id))

        val odpoved = OdpovedRadek(
            otazkaId = "a", zvolena = 2, cas = 5, trvaniMs = 6, jistota = Jistota.NEJISTA, rezim = Rezim.UCENI, sezeniId = id,
        )
        val odpovedId = p.db.odpovedi().vloz(odpoved)
        assertEquals(listOf(odpoved.copy(id = odpovedId)), p.db.odpovedi().zeSezeni(id))

        val navrh = NavrhRadek(
            otazkaId = "a", stara = null, nova = 1, zdroj = "z", duvod = "d", jistotaVysoka = true, datum = 7,
        )
        val navrhId = p.db.navrhy().vloz(navrh)
        assertEquals(listOf(navrh.copy(id = navrhId)), p.db.navrhy().vsechny().first())
    }

    @Test
    fun `aplikace nema opravneni k internetu`() {
        val aplikace = ApplicationProvider.getApplicationContext<Aplikace>()
        val opravneni = aplikace.packageManager
            .getPackageInfo(aplikace.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()
        assertFalse(opravneni.contains(android.Manifest.permission.INTERNET))
    }
}
