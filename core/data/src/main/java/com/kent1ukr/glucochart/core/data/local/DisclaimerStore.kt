package com.kent1ukr.glucochart.core.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/** When the user last went through all the disclaimers; kept on this device only. */
interface DisclaimerStore {
    /** Epoch milliseconds, or null if never (or unreadable, so they are shown again). */
    suspend fun acknowledgedAt(): Long?
    suspend fun setAcknowledgedAt(millis: Long)
}

/**
 * Its own DataStore file, apart from the credentials: signing out clears those, but not this.
 * Must be a singleton: DataStore allows one instance per file.
 */
class DataStoreDisclaimerStore(context: Context) : DisclaimerStore {
    private val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.applicationContext.preferencesDataStoreFile(FILE_NAME) },
    )

    override suspend fun acknowledgedAt(): Long? = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[KEY] }
        .first()

    override suspend fun setAcknowledgedAt(millis: Long) {
        store.edit { it[KEY] = millis }
    }

    private companion object {
        const val FILE_NAME = "disclaimers"
        val KEY = longPreferencesKey("acknowledged_at")
    }
}
