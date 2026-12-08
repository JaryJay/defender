package com.jaryjay.defender.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jaryjay.defender.core.Site
import com.jaryjay.defender.core.SiteKind
import com.jaryjay.defender.core.SiteList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("sites")
private val sitesKey = stringSetPreferencesKey("sites")

class SiteStore(context: Context) {
    private val dataStore = context.dataStore

    val sites: Flow<SiteList> = dataStore.data.map { it.siteList() }

    suspend fun add(domain: String, kind: SiteKind) = update { it.add(domain, kind, System.currentTimeMillis()) }

    suspend fun remove(site: Site) = update { it.remove(site, System.currentTimeMillis()) }

    private suspend fun update(change: (SiteList) -> SiteList) {
        dataStore.edit { preferences ->
            preferences[sitesKey] = change(preferences.siteList()).sites.map(::serialize).toSet()
        }
    }

    private fun Preferences.siteList() = this[sitesKey]?.let { SiteList(it.map(::parse)) } ?: SiteList()

    private fun serialize(site: Site) =
        listOf(site.domain, site.kind, site.startsAt, site.endsAt ?: "").joinToString("|")

    private fun parse(line: String): Site {
        val (domain, kind, startsAt, endsAt) = line.split("|")
        return Site(domain, SiteKind.valueOf(kind), startsAt.toLong(), endsAt.toLongOrNull())
    }
}
