package com.jaryjay.defender.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jaryjay.defender.core.Hardcoded
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("redirects")
private val defaultKey = stringPreferencesKey("default")
private const val JUST_GO_BACK = ""

class RedirectStore(context: Context) {
    private val dataStore = context.dataStore

    val redirects: Flow<Redirects> = dataStore.data.map { preferences ->
        Redirects(
            default = preferences.redirect(defaultKey) ?: Redirect.JustGoBack,
            byTarget = Hardcoded.allTargets.mapNotNull { target ->
                preferences.redirect(targetKey(target.id))?.let { target.id to it }
            }.toMap(),
        )
    }

    suspend fun setDefault(redirect: Redirect) {
        dataStore.edit { it[defaultKey] = redirect.serialize() }
    }

    suspend fun setForTarget(targetId: String, redirect: Redirect?) {
        dataStore.edit {
            if (redirect == null) it.remove(targetKey(targetId))
            else it[targetKey(targetId)] = redirect.serialize()
        }
    }

    private fun targetKey(targetId: String) = stringPreferencesKey("target_$targetId")

    private fun Preferences.redirect(key: Preferences.Key<String>): Redirect? = when (val value = this[key]) {
        null -> null
        JUST_GO_BACK -> Redirect.JustGoBack
        else -> Redirect.OpenApp(value)
    }

    private fun Redirect.serialize() = when (this) {
        Redirect.JustGoBack -> JUST_GO_BACK
        is Redirect.OpenApp -> packageName
    }
}
