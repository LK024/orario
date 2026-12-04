package io.github.lk024.orario.wear

import android.content.Context
import android.util.Log
import io.github.lk024.orario.data.PauseCalendar
import io.github.lk024.orario.data.RemotePauses
import io.github.lk024.orario.data.SubstitutionsApi
import io.github.lk024.orario.data.SyncResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Pause e anno scolastico del foglio, impostati dal telefono o dal Mac: l'orologio li legge soltanto,
 * come le supplenze. Nei giorni in pausa l'app attenua l'orario e Tile e complicazione mostrano la ripresa.
 */
class PauseRepository(context: Context, private val api: SubstitutionsApi) {

    private val prefs = context.getSharedPreferences("pause", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val _pauses = MutableStateFlow(read())
    val pauses: StateFlow<PauseCalendar> = _pauses.asStateFlow()

    suspend fun sync(): SyncResult = withContext(Dispatchers.IO) {
        if (!api.enabled) return@withContext SyncResult.Unchanged
        val remote = runCatching { api.fetchPauses() }
            .onFailure { Log.w(TAG, "Sync pause fallito", it) }
            .getOrNull() ?: return@withContext SyncResult.Failed
        // Script non aggiornato: restano quelle che c'erano
        val calendar = (remote as? RemotePauses.Known)?.calendar ?: return@withContext SyncResult.Unchanged
        if (calendar == _pauses.value) return@withContext SyncResult.Unchanged
        prefs.edit().putString(KEY, json.encodeToString(calendar)).apply()
        _pauses.value = calendar
        SyncResult.Updated
    }

    private fun read(): PauseCalendar =
        prefs.getString(KEY, null)?.let { runCatching { json.decodeFromString<PauseCalendar>(it) }.getOrNull() }
            ?: PauseCalendar()

    private companion object {
        const val TAG = "Pause"
        const val KEY = "calendar"
    }
}
