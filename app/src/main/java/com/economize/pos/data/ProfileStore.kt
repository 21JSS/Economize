package com.economize.pos.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.businessStore by preferencesDataStore("business")

class ProfileStore(private val store: DataStore<Preferences>) {
    @Inject constructor(@ApplicationContext context: Context) : this(context.businessStore)

    private val key = stringPreferencesKey("profile_v1")
    val profile =
        store.data.map {
            it[key]?.let { text -> Json.decodeFromString<BusinessProfile>(text) }
                ?: BusinessProfile()
        }

    suspend fun write(profile: BusinessProfile) {
        store.edit { it[key] = Json.encodeToString(profile) }
    }
}
