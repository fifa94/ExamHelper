package cz.uz.trener.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.uloziste: DataStore<Preferences> by preferencesDataStore("nastaveni")

data class Predvolby(
    /** Ohňostroj, jiskry a vibrace. */
    val efekty: Boolean = true,
    val zvuky: Boolean = true,
    /** Prázdné = sova ještě jméno nemá. */
    val jmenoSovy: String = "",
)

/** Zbytek nastavení přibude v úkolu 2.10. */
class Nastaveni(context: Context) {
    private val uloziste = context.applicationContext.uloziste
    private val efekty = booleanPreferencesKey("efekty")
    private val zvuky = booleanPreferencesKey("zvuky")
    private val jmenoSovy = stringPreferencesKey("jmenoSovy")

    val predvolby: Flow<Predvolby> = uloziste.data.map {
        Predvolby(
            efekty = it[efekty] ?: true,
            zvuky = it[zvuky] ?: true,
            jmenoSovy = it[jmenoSovy].orEmpty(),
        )
    }

    suspend fun uloz(nove: Predvolby) {
        uloziste.edit {
            it[efekty] = nove.efekty
            it[zvuky] = nove.zvuky
            it[jmenoSovy] = nove.jmenoSovy
        }
    }
}
