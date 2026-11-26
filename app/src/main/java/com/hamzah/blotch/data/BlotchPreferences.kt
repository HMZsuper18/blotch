package com.hamzah.blotch.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.blotchDataStore by preferencesDataStore("blotch_profile")

data class Profile(
    val name: String = "",
    val avatarIndex: Int = 0
)

class BlotchPreferences(private val context: Context) {
    private val nameKey = stringPreferencesKey("player_name")
    private val avatarKey = intPreferencesKey("avatar_index")

    val profile: Flow<Profile> = context.blotchDataStore.data.map { prefs ->
        Profile(
            name = prefs[nameKey].orEmpty(),
            avatarIndex = prefs[avatarKey] ?: 0
        )
    }

    suspend fun save(name: String, avatarIndex: Int) {
        context.blotchDataStore.edit {
            it[nameKey] = name
            it[avatarKey] = avatarIndex
        }
    }
}
