package io.github.lk024.orario.wear

import android.content.Context
import android.util.Log
import io.github.lk024.orario.data.RemotePause
import io.github.lk024.orario.data.SubstitutionsApi
import io.github.lk024.orario.data.SyncResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * La pausa del foglio, impostata dal telefono o dal Mac: l'orologio la legge soltanto, come le supplenze.
 * Nei giorni in pausa l'app attenua l'orario e Tile e complicazione mostrano quando si riprende.
 */
class PauseRepository(context: Context, private val api: SubstitutionsApi) {

    private val prefs = context.getSharedPreferences("pause", Context.MODE_PRIVATE)
    private val _pause = MutableStateFlow(read())
    val pause: StateFlow<ClosedRange<LocalDate>?> = _pause.asStateFlow()

    suspend fun sync(): SyncResult = withContext(Dispatchers.IO) {
        if (!api.enabled) return@withContext SyncResult.Unchanged
        val remote = runCatching { api.fetchPause() }
            .onFailure { Log.w(TAG, "Sync pausa fallito", it) }
            .getOrNull() ?: return@withContext SyncResult.Failed
        val value = when (remote) {
            // Script non aggiornato: resta quella che c'era
            RemotePause.Unsupported -> return@withContext SyncResult.Unchanged
            RemotePause.None -> null
            is RemotePause.Period -> remote.from..remote.to
        }
        if (value == _pause.value) return@withContext SyncResult.Unchanged
        prefs.edit()
            .putString(KEY_FROM, value?.start?.toString())
            .putString(KEY_TO, value?.endInclusive?.toString())
            .apply()
        _pause.value = value
        SyncResult.Updated
    }

    private fun read(): ClosedRange<LocalDate>? {
        val from = prefs.getString(KEY_FROM, null)?.let(LocalDate::parse) ?: return null
        val to = prefs.getString(KEY_TO, null)?.let(LocalDate::parse) ?: return null
        return from..to
    }

    private companion object {
        const val TAG = "Pause"
        const val KEY_FROM = "from"
        const val KEY_TO = "to"
    }
}
