package br.com.fpagency.fpedit.data.inbox

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.inboxDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fpedit_inbox_preferences"
)

@Singleton
class InboxLocalDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private object Keys {
        val CACHED_AVISOS_JSON = stringPreferencesKey("cached_avisos_json")
        val READ_AVISO_IDS = stringSetPreferencesKey("read_aviso_ids")
    }

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val avisoListType = Types.newParameterizedType(List::class.java, AvisoDto::class.java)
    private val avisoAdapter = moshi.adapter<List<AvisoDto>>(avisoListType)

    val cachedAvisosDto: Flow<List<AvisoDto>> = context.inboxDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val json = preferences[Keys.CACHED_AVISOS_JSON] ?: return@map emptyList()
            try {
                avisoAdapter.fromJson(json) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }

    val readAvisoIds: Flow<Set<String>> = context.inboxDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[Keys.READ_AVISO_IDS] ?: emptySet()
        }

    suspend fun saveCachedAvisos(dtos: List<AvisoDto>) {
        val json = avisoAdapter.toJson(dtos)
        context.inboxDataStore.edit { preferences ->
            preferences[Keys.CACHED_AVISOS_JSON] = json
        }
    }

    suspend fun markAsRead(avisoId: String) {
        if (avisoId.isBlank()) return
        context.inboxDataStore.edit { preferences ->
            val current = preferences[Keys.READ_AVISO_IDS] ?: emptySet()
            preferences[Keys.READ_AVISO_IDS] = current + avisoId
        }
    }

    suspend fun markAllAsRead(avisoIds: Collection<String>) {
        val validIds = avisoIds.filter { it.isNotBlank() }.toSet()
        if (validIds.isEmpty()) return
        context.inboxDataStore.edit { preferences ->
            val current = preferences[Keys.READ_AVISO_IDS] ?: emptySet()
            preferences[Keys.READ_AVISO_IDS] = current + validIds
        }
    }
}
