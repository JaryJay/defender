package com.jaryjay.defender.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jaryjay.defender.core.RuleKind
import com.jaryjay.defender.core.UserRule
import com.jaryjay.defender.core.UserRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("sites")
private val rulesKey = stringSetPreferencesKey("sites")

private val storedNames = mapOf(
    RuleKind.TRUSTED_SITE to "TRUSTED",
    RuleKind.BLOCKED_SITE to "BLOCKED",
    RuleKind.BLOCKED_APP to "BLOCKED_APP",
)

class RuleStore(context: Context, private val clock: TrustedClock) {
    private val dataStore = context.dataStore

    val rules: Flow<UserRules> = dataStore.data.map { it.userRules() }

    suspend fun add(value: String, kind: RuleKind) = update { it.add(value, kind, clock.now()) }

    suspend fun remove(rule: UserRule) = update { it.remove(rule, clock.now()) }

    private suspend fun update(change: (UserRules) -> UserRules) {
        dataStore.edit { preferences ->
            preferences[rulesKey] = change(preferences.userRules()).rules.map(::serialize).toSet()
        }
    }

    private fun Preferences.userRules() = this[rulesKey]?.let { UserRules(it.map(::parse)) } ?: UserRules()

    private fun serialize(rule: UserRule) =
        listOf(rule.value, storedNames[rule.kind], rule.startsAt, rule.endsAt ?: "").joinToString("|")

    private fun parse(line: String): UserRule {
        val (value, storedName, startsAt, endsAt) = line.split("|")
        val kind = storedNames.entries.first { it.value == storedName }.key
        return UserRule(value, kind, startsAt.toLong(), endsAt.toLongOrNull())
    }
}
