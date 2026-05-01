package dev.carnager.noteriouscompanion.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "companion_settings")

data class AppSettings(
    val baseUrl: String = "",
    val scopePrefix: String = "",
    val shoppingListPage: String = "Einkaufsliste",
    val shoppingCatalogPage: String = "Artikelkatalog",
    val appNotificationsEnabled: Boolean = true,
    val username: String = "",
    val password: String = "",
    val bearerToken: String = "",
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val BaseUrl = stringPreferencesKey("snapshot_url")
        val ScopePrefix = stringPreferencesKey("scope_prefix")
        val ShoppingListPage = stringPreferencesKey("shopping_list_page")
        val ShoppingCatalogPage = stringPreferencesKey("shopping_catalog_page")
        val AppNotificationsEnabled = booleanPreferencesKey("app_notifications_enabled")
        val Username = stringPreferencesKey("username")
        val Password = stringPreferencesKey("password")
        val BearerToken = stringPreferencesKey("bearer_token")
    }

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            AppSettings(
                baseUrl = preferences[Keys.BaseUrl].orEmpty(),
                scopePrefix = preferences[Keys.ScopePrefix].orEmpty(),
                shoppingListPage = preferences[Keys.ShoppingListPage] ?: "Einkaufsliste",
                shoppingCatalogPage = preferences[Keys.ShoppingCatalogPage] ?: "Artikelkatalog",
                appNotificationsEnabled = preferences[Keys.AppNotificationsEnabled] ?: true,
                username = preferences[Keys.Username].orEmpty(),
                password = preferences[Keys.Password].orEmpty(),
                bearerToken = preferences[Keys.BearerToken].orEmpty(),
            )
        }

    suspend fun save(settings: AppSettings) {
        context.dataStore.edit { preferences ->
            preferences[Keys.BaseUrl] = settings.baseUrl.trim()
            preferences[Keys.ScopePrefix] = settings.scopePrefix.trim().trim('/')
            preferences[Keys.ShoppingListPage] = settings.shoppingListPage.trim()
            preferences[Keys.ShoppingCatalogPage] = settings.shoppingCatalogPage.trim()
            preferences[Keys.AppNotificationsEnabled] = settings.appNotificationsEnabled
            preferences[Keys.Username] = settings.username.trim()
            preferences[Keys.Password] = settings.password
            preferences[Keys.BearerToken] = settings.bearerToken.trim()
        }
    }
}
