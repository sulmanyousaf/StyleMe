package com.styleme.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.styleme.app.domain.model.User
import com.styleme.app.domain.model.TryOnResult
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "styleme_prefs")

@Singleton
class LocalDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gson: Gson
) {
    companion object {
        private val USER_NAME = stringPreferencesKey("user_name")
        private val USER_EMAIL = stringPreferencesKey("user_email")
        private val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        private val API_TOKEN = stringPreferencesKey("api_token")
        private val COLAB_URL = stringPreferencesKey("colab_url")
        private val SAVED_RESULTS = stringPreferencesKey("saved_results_json")
    }

    fun getUser(): Flow<User?> {
        return context.dataStore.data.map { prefs ->
            if (prefs[IS_LOGGED_IN] == true) {
                User(
                    name = prefs[USER_NAME] ?: "",
                    email = prefs[USER_EMAIL] ?: "",
                    isLoggedIn = true
                )
            } else null
        }
    }

    suspend fun saveUser(name: String, email: String) {
        context.dataStore.edit { prefs ->
            prefs[USER_NAME] = name
            prefs[USER_EMAIL] = email
            prefs[IS_LOGGED_IN] = true
        }
    }

    suspend fun clearUser() {
        context.dataStore.edit { prefs ->
            prefs.remove(USER_NAME)
            prefs.remove(USER_EMAIL)
            prefs[IS_LOGGED_IN] = false
        }
    }

    suspend fun isLoggedIn(): Boolean {
        var loggedIn = false
        context.dataStore.data.map { it[IS_LOGGED_IN] ?: false }.collect {
            loggedIn = it
        }
        return loggedIn
    }

    suspend fun saveApiToken(token: String) {
        context.dataStore.edit { prefs ->
            prefs[API_TOKEN] = token
        }
    }

    suspend fun getApiToken(): String {
        var token = ""
        context.dataStore.data.map { prefs ->
            prefs[API_TOKEN] ?: ""
        }.collect { token = it }
        return token
    }

    suspend fun saveColabUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[COLAB_URL] = url
        }
    }

    suspend fun getColabUrl(): String {
        var url = ""
        context.dataStore.data.map { prefs ->
            prefs[COLAB_URL] ?: ""
        }.collect { url = it }
        return url
    }

    suspend fun saveResults(results: List<TryOnResult>) {
        val json = gson.toJson(results)
        context.dataStore.edit { prefs ->
            prefs[SAVED_RESULTS] = json
        }
    }

    fun getResults(): Flow<List<TryOnResult>> {
        return context.dataStore.data.map { prefs ->
            val json = prefs[SAVED_RESULTS] ?: "[]"
            val type = object : TypeToken<List<TryOnResult>>() {}.type
            try {
                gson.fromJson(json, type) ?: emptyList()
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
}
