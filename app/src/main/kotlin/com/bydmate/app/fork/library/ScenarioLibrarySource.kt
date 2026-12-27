package com.bydmate.app.fork.library

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// fork: the scenario library — loads `scenarios/index.json` and the rule files from the repository, keeping the
// last good copies on disk so the list still opens without a network.

/** What the window shows: the index and whether it is the saved copy (the network failed). */
data class LibraryLoad(val index: LibraryIndex?, val fromCache: Boolean, val newerFormat: Boolean = false)

class ScenarioLibrarySource(
    private val dir: File,
    private val fetch: (String) -> String? = ::httpGet,
) {
    constructor(context: Context) : this(File(context.filesDir, "scenario_library"))

    /** The index from the network, else the saved one; a newer format than this build reads is reported. */
    suspend fun loadIndex(): LibraryLoad = withContext(Dispatchers.IO) {
        val fresh = fetch("${ScenarioLibrary.BASE_URL}/index.json")
        when (val parsed = fresh?.let(ScenarioLibrary::parse)) {
            is ScenarioLibrary.Parsed.Ok -> {
                save("index.json", fresh)
                LibraryLoad(parsed.index, fromCache = false)
            }
            ScenarioLibrary.Parsed.Newer -> LibraryLoad(cachedIndex(), fromCache = true, newerFormat = true)
            else -> LibraryLoad(cachedIndex(), fromCache = true)
        }
    }

    /** The rule file of [item]: the network first (it may have a newer version), else the saved copy. */
    suspend fun loadFile(item: LibraryItem): String? = withContext(Dispatchers.IO) {
        val name = item.file.replace('/', '_')
        fetch("${ScenarioLibrary.BASE_URL}/${item.file}")?.also { save(name, it) } ?: read(name)
    }

    private fun cachedIndex(): LibraryIndex? =
        (read("index.json")?.let(ScenarioLibrary::parse) as? ScenarioLibrary.Parsed.Ok)?.index

    private fun save(name: String, text: String) {
        runCatching {
            dir.mkdirs()
            val tmp = File(dir, "$name.tmp")
            tmp.writeText(text)
            tmp.renameTo(File(dir, name))
        }
    }

    private fun read(name: String): String? = runCatching { File(dir, name).takeIf(File::isFile)?.readText() }.getOrNull()

    companion object {
        private const val TIMEOUT_MS = 8_000
        private const val MAX_BYTES = 256 * 1024

        /** A small GET; null on any failure, a non-200 answer or a body over [MAX_BYTES]. */
        fun httpGet(url: String): String? = runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = TIMEOUT_MS
                c.readTimeout = TIMEOUT_MS
                c.setRequestProperty("Cache-Control", "no-cache")
                if (c.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                val bytes = c.inputStream.use { it.readNBytesCompat(MAX_BYTES + 1) }
                if (bytes.size > MAX_BYTES) null else bytes.toString(Charsets.UTF_8)
            } finally {
                c.disconnect()
            }
        }.getOrNull()

        private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (out.size() < limit) {
                val n = read(buf, 0, minOf(buf.size, limit - out.size()))
                if (n < 0) break
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }
    }
}
