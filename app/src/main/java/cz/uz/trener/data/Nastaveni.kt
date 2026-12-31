package cz.uz.trener.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.uloziste: DataStore<Preferences> by preferencesDataStore("nastaveni")

enum class Vzhled(val nazev: String) { SYSTEM("Podle telefonu"), SVETLY("Světlý"), TMAVY("Tmavý") }

enum class BarvaSovy(val nazev: String) {
    HNEDA("Hnědá"),
    SEDA("Šedá"),
    SNEZNA("Sněžná"),
    REZAVA("Rezavá"),
}

data class Predvolby(
    /** Už prošla uvítáním. */
    val uvitana: Boolean = false,
    /** Oslovení v pátém pádě, prázdné = neoslovovat jménem. */
    val osloveni: String = "",
    /** Den zkoušky jako počet dní od roku 1970, null = zatím neví. */
    val denZkousky: Long? = null,
    /** Prázdné = sova ještě jméno nemá. */
    val jmenoSovy: String = "",
    val barvaSovy: BarvaSovy = BarvaSovy.HNEDA,
    val vzhled: Vzhled = Vzhled.SYSTEM,
    /** Ohňostroj, jiskry a vibrace. */
    val efekty: Boolean = true,
    val zvuky: Boolean = true,
    /** Otázky, které šly naposledy do schránky. Aplikaci může systém mezitím ukončit. */
    val kopirovane: Set<String> = emptySet(),
)

class Nastaveni(context: Context) {
    private val uloziste = context.applicationContext.uloziste

    val predvolby: Flow<Predvolby> = uloziste.data.map(::precti)

    /** Změna vychází z uloženého stavu, takže dvě rychlé úpravy po sobě se nepřepíšou. */
    suspend fun uprav(zmena: (Predvolby) -> Predvolby) {
        uloziste.edit { zapis(it, zmena(precti(it))) }
    }

    private fun precti(p: Preferences): Predvolby {
        val vychozi = Predvolby()
        return Predvolby(
            uvitana = p[UVITANA] ?: vychozi.uvitana,
            osloveni = p[OSLOVENI] ?: vychozi.osloveni,
            denZkousky = p[DEN_ZKOUSKY],
            jmenoSovy = p[JMENO_SOVY] ?: vychozi.jmenoSovy,
            barvaSovy = BarvaSovy.entries.find { it.name == p[BARVA_SOVY] } ?: vychozi.barvaSovy,
            vzhled = Vzhled.entries.find { it.name == p[VZHLED] } ?: vychozi.vzhled,
            efekty = p[EFEKTY] ?: vychozi.efekty,
            zvuky = p[ZVUKY] ?: vychozi.zvuky,
            kopirovane = p[KOPIROVANE] ?: vychozi.kopirovane,
        )
    }

    private fun zapis(p: MutablePreferences, nove: Predvolby) {
        p[UVITANA] = nove.uvitana
        p[OSLOVENI] = nove.osloveni
        nove.denZkousky.let { if (it == null) p.remove(DEN_ZKOUSKY) else p[DEN_ZKOUSKY] = it }
        p[JMENO_SOVY] = nove.jmenoSovy
        p[BARVA_SOVY] = nove.barvaSovy.name
        p[VZHLED] = nove.vzhled.name
        p[EFEKTY] = nove.efekty
        p[ZVUKY] = nove.zvuky
        p[KOPIROVANE] = nove.kopirovane
    }

    private companion object {
        val UVITANA = booleanPreferencesKey("uvitana")
        val OSLOVENI = stringPreferencesKey("osloveni")
        val DEN_ZKOUSKY = longPreferencesKey("denZkousky")
        val JMENO_SOVY = stringPreferencesKey("jmenoSovy")
        val BARVA_SOVY = stringPreferencesKey("barvaSovy")
        val VZHLED = stringPreferencesKey("vzhled")
        val EFEKTY = booleanPreferencesKey("efekty")
        val ZVUKY = booleanPreferencesKey("zvuky")
        val KOPIROVANE = stringSetPreferencesKey("kopirovane")
    }
}
