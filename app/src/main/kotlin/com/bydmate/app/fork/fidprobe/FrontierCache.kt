package com.bydmate.app.fork.fidprobe

import java.io.File

/**
 * fork: кэш авто-результата пробы в [file] (кладётся в `filesDir`). Ключ — отпечаток прошивки + код версии
 * приложения (как у `FidCatalogCache`): при их смене кэш считается неактуальным и будет перепроба. filesDir
 * стирается при переустановке приложения — это осознанно: перепроба при первом запуске дёшева, а заводские пины
 * (в APK) достаточны. Сохраняются **только** [Resolution.Accepted] (найденный адрес). [Resolution.Unsupported] и
 * [Resolution.Pending] НЕ кэшируются — чтобы сигнал, молчавший на холодном старте, при следующем запуске пробовался
 * снова, а не прятался до переустановки. Адрес кандидата восстанавливается из реестра по (device, fid).
 */
class FrontierCache(
    private val file: File,
    private val registry: List<FrontierSignalSpec> = FrontierRegistry.specs,
) {

    /** Полный снимок или null (нет файла / чужой ключ / не распарсилось). */
    fun load(fingerprint: String, version: Int): Map<FrontierSignal, Resolution>? {
        if (!file.exists()) return null
        return runCatching {
            val lines = file.readText().lineSequence().filter { it.isNotBlank() }.toList()
            val header = lines.firstOrNull() ?: return null
            if (header != header(fingerprint, version)) return null
            val out = LinkedHashMap<FrontierSignal, Resolution>()
            lines.drop(1).forEach { line ->
                val parts = line.split('=', limit = 2)
                val id = if (parts.size == 2) FrontierSignal.entries.firstOrNull { it.name == parts[0] } else null
                if (id != null) parseResolution(id, parts[1])?.let { out[id] = it }
            }
            out
        }.getOrNull()
    }

    fun save(resolved: Map<FrontierSignal, Resolution>, fingerprint: String, version: Int) {
        val body = buildString {
            appendLine(header(fingerprint, version))
            for ((id, res) in resolved) {
                when (res) {
                    is Resolution.Accepted ->
                        appendLine("${id.name}=ACCEPTED:${res.candidate.device}:${res.candidate.fid}:${res.confirmed}")
                    // Unsupported/Pending не кэшируем: при следующем запуске сигнал пробуется заново.
                    Resolution.Unsupported, Resolution.Pending -> Unit
                }
            }
        }
        file.parentFile?.mkdirs()
        file.writeText(body)
    }

    private fun parseResolution(id: FrontierSignal, value: String): Resolution? = when {
        value == "UNSUPPORTED" -> Resolution.Unsupported
        value.startsWith("ACCEPTED:") -> {
            val parts = value.removePrefix("ACCEPTED:").split(':')
            val dev = parts.getOrNull(0)?.toIntOrNull()
            val fid = parts.getOrNull(1)?.toIntOrNull()
            val confirmed = parts.getOrNull(2)?.toBooleanStrictOrNull() ?: false
            val candidate = registry.firstOrNull { it.id == id }
                ?.candidates?.firstOrNull { it.device == dev && it.fid == fid }
            candidate?.let { Resolution.Accepted(it, confirmed) } // реестр изменился → пропуск, перепроба
        }
        else -> null
    }

    private fun header(fingerprint: String, version: Int): String =
        "# bydmate fid-frontier v$FORMAT fingerprint=$fingerprint version=$version"

    companion object {
        private const val FORMAT = 1
        const val CACHE_FILE = "fid-frontier.txt"
    }
}
