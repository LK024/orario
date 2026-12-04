package io.github.lk024.orario.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate

/** Riga della scheda "Supplenze" come la restituisce lo script ([hour] parte da 1). */
@Serializable
data class RemoteSubstitution(
    val date: String,
    val hour: Int,
    val title: String? = null,
    val room: String? = null,
    val teacher: String? = null,
) {
    fun toOverride() = Override(date, hour - 1, title?.let { Lesson(it, room, teacher) })
}

/** Modifica fatta sul telefono e non ancora arrivata nel foglio. */
@Serializable
data class PendingChange(
    val date: String,
    val hour: Int,
    val lesson: Lesson? = null,
    val delete: Boolean = false,
) {
    val key get() = Override(date, hour, lesson).key
}

@Serializable
private data class Change(
    val date: String,
    val hour: Int,
    val title: String?,
    val room: String?,
    val teacher: String?,
    val delete: Boolean,
)

@Serializable
private data class Request(val token: String, val changes: List<Change>)

@Serializable
private data class Response(val substitutions: List<RemoteSubstitution>? = null, val error: String? = null)

/** Pause e anno scolastico nel foglio, come li restituisce lo script (scheda "Pausa"). */
sealed interface RemotePauses {
    /** Script non ancora aggiornato: la risposta non parla di pause, quindi resta tutto com'è. */
    data object Unsupported : RemotePauses
    data class Known(val calendar: PauseCalendar) : RemotePauses
}

/** Legge "pauses" (`[{from, to, name}]`) e "schoolYear" (`{start, end}` o null) dalla risposta dello script. */
fun parseRemotePauses(text: String): RemotePauses {
    val response = Json.parseToJsonElement(text).jsonObject
    response["error"]?.jsonPrimitive?.contentOrNull?.let { error("Script: $it") }
    val list = response["pauses"] as? JsonArray ?: return RemotePauses.Unsupported
    fun JsonObject.date(key: String) = this[key]?.jsonPrimitive?.contentOrNull
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val pauses = list.mapNotNull { item ->
        val pause = item as? JsonObject ?: return@mapNotNull null
        val from = pause.date("from") ?: return@mapNotNull null
        val to = pause.date("to") ?: return@mapNotNull null
        Pause.of(from, to, pause["name"]?.jsonPrimitive?.contentOrNull)
    }
    val year = (response["schoolYear"] as? JsonObject)?.let { year ->
        val start = year.date("start") ?: return@let null
        val end = year.date("end") ?: return@let null
        SchoolYear.of(start, end)
    }
    return RemotePauses.Known(PauseCalendar(pauses, year))
}

/**
 * Client dello script Apps Script del foglio (vedi apps-script/README.md).
 * Senza URL o chiave in local.properties la sincronizzazione è spenta e le supplenze restano sul telefono.
 */
class SubstitutionsApi(private val url: String, private val token: String) {

    private val json = Json { ignoreUnknownKeys = true }

    val enabled get() = url.isNotBlank() && token.isNotBlank()

    fun fetch(): List<Override> =
        read(open("$url?token=${URLEncoder.encode(token, "UTF-8")}"))

    /** Invia le modifiche e restituisce l'elenco aggiornato. */
    fun push(changes: List<PendingChange>): List<Override> {
        val body = json.encodeToString(Request(token, changes.map {
            Change(it.date, it.hour + 1, it.lesson?.title, it.lesson?.room, it.lesson?.teacher, it.delete)
        }))
        val connection = open(url).apply {
            requestMethod = "POST"
            doOutput = true
            // text/plain: niente preflight se un giorno lo usa anche la PWA dal browser
            setRequestProperty("Content-Type", "text/plain;charset=utf-8")
        }
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        return read(connection)
    }

    /** Legge pause e anno scolastico dal foglio. */
    fun fetchPauses(): RemotePauses =
        readPauses(open("$url?token=${URLEncoder.encode(token, "UTF-8")}"))

    /** Sostituisce nel foglio pause e anno scolastico e restituisce quelli salvati. */
    fun pushPauses(calendar: PauseCalendar): RemotePauses {
        val body = buildJsonObject {
            put("token", token)
            putJsonArray("pauses") {
                calendar.pauses.forEach { pause ->
                    addJsonObject {
                        put("from", pause.from)
                        put("to", pause.to)
                        put("name", pause.name)
                    }
                }
            }
            val year = calendar.schoolYear
            if (year != null) {
                putJsonObject("schoolYear") {
                    put("start", year.start)
                    put("end", year.end)
                }
            } else {
                put("schoolYear", JsonNull)
            }
        }.toString()
        val connection = open(url).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "text/plain;charset=utf-8")
        }
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        return readPauses(connection)
    }

    private fun readPauses(connection: HttpURLConnection): RemotePauses {
        try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            return parseRemotePauses(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun open(address: String) = (URL(address).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 20_000
        instanceFollowRedirects = true
    }

    private fun read(connection: HttpURLConnection): List<Override> {
        try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "HTTP ${connection.responseCode}" }
            val response = json.decodeFromString<Response>(connection.inputStream.bufferedReader().use { it.readText() })
            check(response.error == null) { "Script: ${response.error}" }
            return response.substitutions.orEmpty().map { it.toOverride() }
        } finally {
            connection.disconnect()
        }
    }
}

/** Le modifiche non ancora inviate vincono su quello che c'è nel foglio. */
fun mergeWithPending(remote: List<Override>, pending: List<PendingChange>): Map<OverrideKey, Override> {
    val merged = remote.associateBy { it.key }.toMutableMap()
    pending.forEach { change ->
        if (change.delete) merged.remove(change.key)
        else merged[change.key] = Override(change.date, change.hour, change.lesson)
    }
    return merged
}
