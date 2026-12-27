package com.bydmate.app.fork.library

import org.json.JSONArray
import org.json.JSONObject

// fork: the scenario library — ready rules kept in the fork's repository (`scenarios/`), grouped and versioned.

/** A text in the app languages; [of] picks the app's, then English, then Russian. */
data class LibraryText(val byLang: Map<String, String>) {
    fun of(lang: String): String = byLang[lang] ?: byLang["en"] ?: byLang["ru"] ?: byLang.values.firstOrNull().orEmpty()
}

/** Which cars a scenario is for. */
enum class LibraryVehicle { ANY, EV, PHEV }

data class LibraryItem(
    val id: String,
    /** Path under `scenarios/`, e.g. `music/ym-play-track.json`. */
    val file: String,
    val version: Int,
    val title: LibraryText,
    val description: LibraryText,
    val minApp: String,
    val vehicle: LibraryVehicle,
    /** Apps with the least version, as written: «Я.Музыка Car 1.1.50». */
    val needs: List<String>,
    val author: String,
    /** What BYDMate already does without this scenario (a built-in voice command, the alerts…); null when nothing. */
    val builtin: LibraryText? = null,
)

data class LibraryGroup(val id: String, val title: LibraryText, val items: List<LibraryItem>)

data class LibraryIndex(val version: Int, val groups: List<LibraryGroup>)

object ScenarioLibrary {
    const val FORMAT = "bydmate_library"

    /** The index format this build reads; a newer one is refused (the app asks for an update). */
    const val INDEX_VERSION = 1

    /** Where the library lives; files are read from `$BASE_URL/<file>`. */
    const val BASE_URL = "https://raw.githubusercontent.com/bolatbekb/BYDMate/main/scenarios"

    private val ID = Regex("^[a-z0-9][a-z0-9-]{0,63}$")
    private val FILE = Regex("^[a-z0-9-]+/[a-z0-9-]+\\.json$")

    sealed class Parsed {
        data class Ok(val index: LibraryIndex) : Parsed()
        object Newer : Parsed()
        object Invalid : Parsed()
    }

    /** The index; items with a bad id or file path are dropped, so one broken entry never hides the rest. */
    fun parse(text: String): Parsed {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return Parsed.Invalid
        if (root.optString("format") != FORMAT) return Parsed.Invalid
        val version = root.optInt("version", -1)
        if (version < 1) return Parsed.Invalid
        if (version > INDEX_VERSION) return Parsed.Newer
        val groups = root.optJSONArray("groups") ?: return Parsed.Invalid
        return Parsed.Ok(LibraryIndex(version, objects(groups).mapNotNull(::group)))
    }

    private fun group(o: JSONObject): LibraryGroup? {
        val id = o.optString("id").takeIf { ID.matches(it) } ?: return null
        val items = objects(o.optJSONArray("items") ?: JSONArray()).mapNotNull(::item)
        return LibraryGroup(id, text(o.optJSONObject("title")), items)
    }

    private fun item(o: JSONObject): LibraryItem? {
        val id = o.optString("id").takeIf { ID.matches(it) } ?: return null
        val file = o.optString("file").takeIf { FILE.matches(it) } ?: return null
        return LibraryItem(
            id = id,
            file = file,
            version = o.optInt("version", 1).coerceAtLeast(1),
            title = text(o.optJSONObject("title")),
            description = text(o.optJSONObject("description")),
            minApp = o.optString("min_app"),
            vehicle = when (o.optString("vehicle")) {
                "ev" -> LibraryVehicle.EV
                "phev" -> LibraryVehicle.PHEV
                else -> LibraryVehicle.ANY
            },
            needs = o.optJSONArray("needs")?.let { a -> (0 until a.length()).map(a::optString).filter(String::isNotBlank) }.orEmpty(),
            author = o.optString("author"),
            builtin = o.optJSONObject("builtin")?.let(::text)?.takeIf { it.byLang.isNotEmpty() },
        )
    }

    private fun text(o: JSONObject?): LibraryText =
        LibraryText(o?.keys()?.asSequence()?.associateWith { o.optString(it) }?.filterValues(String::isNotBlank).orEmpty())

    private fun objects(a: JSONArray): List<JSONObject> = (0 until a.length()).mapNotNull(a::optJSONObject)
}
