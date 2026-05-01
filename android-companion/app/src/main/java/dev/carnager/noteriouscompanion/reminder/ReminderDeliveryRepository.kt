package dev.carnager.noteriouscompanion.reminder

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.reminderDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "companion_reminder_delivery",
)

class ReminderDeliveryRepository(private val context: Context) {
    private object Keys {
        val DeliveredIds = stringSetPreferencesKey("delivered_ids")
    }

    suspend fun wasDelivered(reminderId: String): Boolean {
        return deliveredIds().contains(reminderId)
    }

    suspend fun markDelivered(reminderId: String) {
        context.reminderDataStore.edit { preferences ->
            val updated = preferences[Keys.DeliveredIds].orEmpty().toMutableSet()
            updated += reminderId
            preferences[Keys.DeliveredIds] = updated
        }
    }

    suspend fun retain(activeReminderIds: Set<String>) {
        context.reminderDataStore.edit { preferences ->
            val current = preferences[Keys.DeliveredIds].orEmpty()
            preferences[Keys.DeliveredIds] = current.intersect(activeReminderIds)
        }
    }

    private suspend fun deliveredIds(): Set<String> {
        return context.reminderDataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences -> preferences[Keys.DeliveredIds].orEmpty() }
            .first()
    }
}
