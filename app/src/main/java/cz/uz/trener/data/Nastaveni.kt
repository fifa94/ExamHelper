package cz.uz.trener.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.uloziste: DataStore<Preferences> by preferencesDataStore("nastaveni")

/** Drobná nastavení. Zbytek přibude v úkolu 2.10. */
class Nastaveni(context: Context) {
    private val uloziste = context.applicationContext.uloziste
    private val klicEfekty = booleanPreferencesKey("efekty")

    /** Ohňostroj, jiskry a vibrace. */
    val efekty: Flow<Boolean> = uloziste.data.map { it[klicEfekty] ?: true }

    suspend fun nastavEfekty(zapnute: Boolean) {
        uloziste.edit { it[klicEfekty] = zapnute }
    }
}
