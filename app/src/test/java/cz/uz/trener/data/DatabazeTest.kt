package cz.uz.trener.data

import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.uz.trener.Aplikace
import cz.uz.trener.Prostredi
import cz.uz.trener.domain.Jistota
import cz.uz.trener.domain.Rezim
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
            otazkaId = "a", stara = null, nova = 1, zdroj = "z", duvod = "d", jistotaVysoka = true, datum = 7, odkaz = "https://example.com",
        )
        val navrhId = p.db.navrhy().vloz(navrh)
        assertEquals(listOf(navrh.copy(id = navrhId)), p.db.navrhy().vsechny().first())
    }

    /** Databáze první nahrané verze se musí otevřít i v nové a nic neztratit. */
    @Test
    fun `migrace z verze 1 zachova pokrok`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Aplikace>()
        val soubor = context.getDatabasePath("migrace.db").apply { parentFile?.mkdirs() }
        val schema = Json.parseToJsonElement(
            File("schemas/cz.uz.trener.data.Databaze/1.json").readText(),
        ).jsonObject.getValue("database").jsonObject
        SQLiteDatabase.openOrCreateDatabase(soubor, null).use { db ->
            schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { tabulka ->
                val nazev = tabulka.getValue("tableName").jsonPrimitive.content
                val prikazy = listOf(tabulka) + tabulka["indices"]?.jsonArray.orEmpty().map { it.jsonObject }
                prikazy.forEach {
                    db.execSQL(it.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", nazev))
                }
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL("INSERT INTO sezeni (id, rezim, zacatek, konec, otazky, pozice, oznacene) VALUES (7, 'UCENI', 1, 2, '[\"a\"]', 0, '[]')")
            db.execSQL("INSERT INTO odpoved (otazkaId, zvolena, cas, trvaniMs, jistota, rezim, sezeniId) VALUES ('a', 1, 2, 3, 'VIM', 'UCENI', 7)")
            db.execSQL("INSERT INTO navrh (otazkaId, nova, stav, datum) VALUES ('a', 1, 'NESCHVALENY', 3)")
            db.version = 1
        }
        val nova = Databaze.otevri(context, "migrace.db")
        val sezeni = checkNotNull(nova.sezeni().podleId(7))
        assertEquals(listOf("a"), sezeni.otazky)
        assertEquals(DruhUceni.BEZNE, sezeni.druh)
        assertEquals(1, nova.odpovedi().historie().first().single().zvolena)
        assertEquals(null, nova.navrhy().vsechny().first().single().odkaz)
        nova.close()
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
