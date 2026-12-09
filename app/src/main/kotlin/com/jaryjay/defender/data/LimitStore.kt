package com.jaryjay.defender.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jaryjay.defender.core.LimitState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds

private val Context.dataStore by preferencesDataStore("limits")
private val stateKey = stringPreferencesKey("state")
private val json = Json { ignoreUnknownKeys = true }

class LimitStore(context: Context, private val clock: TrustedClock) {
    private val dataStore = context.dataStore
    private val current = MutableStateFlow(runBlocking { load() })
    val state: StateFlow<LimitState> = current

    init {
        @OptIn(FlowPreview::class)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            current.drop(1).sample(5.seconds).collect(::save)
        }
    }

    fun update(change: LimitState.(now: Long) -> LimitState): LimitState {
        val now = clock.now()
        val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        return current.updateAndGet { it.advanceTo(now, today).change(now) }
    }

    private suspend fun load() =
        dataStore.data.first()[stateKey]?.let { json.decodeFromString<LimitState>(it) } ?: LimitState()

    private suspend fun save(state: LimitState) {
        dataStore.edit { it[stateKey] = json.encodeToString(state) }
    }
}
