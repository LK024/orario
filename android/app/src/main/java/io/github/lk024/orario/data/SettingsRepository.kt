package io.github.lk024.orario.data

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.LocalDate

enum class ThemeMode { System, Light, Dark }

/** Stile della palette generata dal colore scelto: Standard (Tonal Spot) o Vibrante. */
enum class ColorStyle { Standard, Vibrant }

data class Settings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val seedColor: Int = DEFAULT_SEED,
    val colorStyle: ColorStyle = ColorStyle.Standard,
    val weeklyView: Boolean = false,
    val blockReminders: Boolean = false,
    val blockLead: Int = 30,
    val lunchReminders: Boolean = false,
    val lunchLead: Int = 10,
    val pauses: PauseCalendar = PauseCalendar(),
    val liveDay: Boolean = true,
) {
    val reminderSettings get() = ReminderSettings(blockReminders, blockLead, lunchReminders, lunchLead, pauses)

    companion object {
        // Lo stesso rosso dell'icona
        const val DEFAULT_SEED = 0xFFD93025.toInt()
    }
}

private val Context.dataStore by preferencesDataStore("settings")

class SettingsRepository(private val context: Context, private val api: SubstitutionsApi) {

    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val seedColor = intPreferencesKey("seed_color")
        val colorStyle = stringPreferencesKey("color_style")
        val weeklyView = booleanPreferencesKey("weekly_view")
        val blockReminders = booleanPreferencesKey("block_reminders")
        val blockLead = intPreferencesKey("block_lead")
        val lunchReminders = booleanPreferencesKey("lunch_reminders")
        val lunchLead = intPreferencesKey("lunch_lead")
        /** Pause e anno scolastico, in JSON. */
        val pauses = stringPreferencesKey("pauses")
        // La pausa singola delle versioni precedenti: si legge una volta e diventa la prima dell'elenco
        val pauseFrom = stringPreferencesKey("pause_from")
        val pauseTo = stringPreferencesKey("pause_to")
        /** Le pause cambiate qui e non ancora arrivate nel foglio. */
        val pausePending = booleanPreferencesKey("pause_pending")
        val liveDay = booleanPreferencesKey("live_day")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { prefs ->
        Settings(
            themeMode = prefs[Keys.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.System,
            dynamicColor = prefs[Keys.dynamicColor] ?: true,
            seedColor = prefs[Keys.seedColor] ?: Settings.DEFAULT_SEED,
            colorStyle = prefs[Keys.colorStyle]?.let { runCatching { ColorStyle.valueOf(it) }.getOrNull() }
                ?: ColorStyle.Standard,
            weeklyView = prefs[Keys.weeklyView] ?: false,
            blockReminders = prefs[Keys.blockReminders] ?: false,
            blockLead = prefs[Keys.blockLead] ?: 30,
            lunchReminders = prefs[Keys.lunchReminders] ?: false,
            lunchLead = prefs[Keys.lunchLead] ?: 10,
            pauses = calendar(prefs),
            liveDay = prefs[Keys.liveDay] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.themeMode] = mode.name }
    suspend fun setDynamicColor(enabled: Boolean) = context.dataStore.edit { it[Keys.dynamicColor] = enabled }
    suspend fun setSeedColor(color: Int) = context.dataStore.edit { it[Keys.seedColor] = color }
    suspend fun setColorStyle(style: ColorStyle) = context.dataStore.edit { it[Keys.colorStyle] = style.name }
    suspend fun setWeeklyView(weekly: Boolean) = context.dataStore.edit { it[Keys.weeklyView] = weekly }
    suspend fun setBlockReminders(enabled: Boolean, lead: Int) = context.dataStore.edit {
        it[Keys.blockReminders] = enabled
        it[Keys.blockLead] = lead
    }
    suspend fun setLunchReminders(enabled: Boolean, lead: Int) = context.dataStore.edit {
        it[Keys.lunchReminders] = enabled
        it[Keys.lunchLead] = lead
    }
    suspend fun setLiveDay(enabled: Boolean) = context.dataStore.edit { it[Keys.liveDay] = enabled }
    private fun calendar(prefs: Preferences): PauseCalendar =
        prefs[Keys.pauses]?.let { runCatching { json.decodeFromString<PauseCalendar>(it) }.getOrNull() }
            ?: prefs[Keys.pauseFrom]?.let { from ->
                prefs[Keys.pauseTo]?.let { to -> PauseCalendar(listOf(Pause(from, to))) }
            }
            ?: PauseCalendar()

    private fun MutablePreferences.store(calendar: PauseCalendar) {
        this[Keys.pauses] = json.encodeToString(calendar)
        remove(Keys.pauseFrom)
        remove(Keys.pauseTo)
    }

    /** Sostituisce pause e anno scolastico qui; li manda al foglio [syncPauses]. */
    suspend fun setPauses(calendar: PauseCalendar) = context.dataStore.edit {
        it.store(calendar)
        it[Keys.pausePending] = true
    }

    /**
     * Allinea pause e anno scolastico con il foglio, da cui li leggono anche il Mac e l'orologio: come
     * per le supplenze, quello cambiato qui e non ancora inviato vince.
     */
    suspend fun syncPauses(): SyncResult = withContext(Dispatchers.IO) {
        if (!api.enabled) return@withContext SyncResult.Unchanged
        val prefs = context.dataStore.data.first()
        val sent = calendar(prefs)
        val remote = runCatching {
            if (prefs[Keys.pausePending] == true) api.pushPauses(sent) else api.fetchPauses()
        }.onFailure { Log.w(TAG, "Sync pause fallito", it) }.getOrNull() ?: return@withContext SyncResult.Failed
        // Script non ancora aggiornato: resta tutto com'è, e la modifica resta da inviare
        val known = remote as? RemotePauses.Known ?: return@withContext SyncResult.Unchanged
        var changed = false
        context.dataStore.edit {
            // Cambiate di nuovo durante la richiesta: le invia il prossimo aggiornamento
            if (calendar(it) != sent) return@edit
            changed = known.calendar != sent
            it.store(known.calendar)
            it.remove(Keys.pausePending)
        }
        if (changed) SyncResult.Updated else SyncResult.Unchanged
    }

    private companion object {
        const val TAG = "Settings"
        val json = Json { ignoreUnknownKeys = true }
    }
}
