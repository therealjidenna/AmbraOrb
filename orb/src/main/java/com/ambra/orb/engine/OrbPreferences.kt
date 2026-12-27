package com.ambra.orb.engine

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.orbStore by preferencesDataStore(name = "orb")

data class OrbPosition(val onRight: Boolean, val yFraction: Float)

@Singleton
class OrbPreferences @Inject constructor(@ApplicationContext private val context: Context) {
    private val onRightKey = booleanPreferencesKey("on_right")
    private val yKey = floatPreferencesKey("y_fraction")

    suspend fun position(): OrbPosition {
        val prefs = context.orbStore.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .first()
        return OrbPosition(prefs[onRightKey] ?: true, prefs[yKey] ?: 0.4f)
    }

    suspend fun savePosition(position: OrbPosition) {
        context.orbStore.edit {
            it[onRightKey] = position.onRight
            it[yKey] = position.yFraction
        }
    }
}
