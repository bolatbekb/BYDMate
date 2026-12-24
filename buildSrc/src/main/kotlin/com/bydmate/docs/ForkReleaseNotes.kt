package com.bydmate.docs

import java.io.File

/**
 * The fork's release notes (`release-notes/v<a.b.c.d>.md`, Russian, for the driver) as Keep-a-Changelog markdown,
 * put before the author's CHANGELOG so «Что нового» lists our versions first (newest on top), then the author's.
 *
 * Per file: `## [<version>]` (` - nightly` when a `.prerelease` marker lies beside it); every `##`/`###` heading
 * becomes a group, its bullets, numbered points and paragraphs the items. A sub-bullet stays its own item
 * behind «— », a continuation line joins the item above. Left out: the file title, sections about the author's
 * release (it is listed below in full) and the in-car checklist for testers. fork-local.
 */
object ForkReleaseNotes {

    private val FILE_REGEX = Regex("""^v(\d+(?:\.\d+){1,3})\.md$""")
    private val HEADING_REGEX = Regex("""^(#{1,6})\s+(.+)$""")
    private val BULLET_REGEX = Regex("""^(\s*)[-*]\s+(.+)$""")
    private val NUMBERED_REGEX = Regex("""^\s*\d+[.)]\s+(.+)$""")

    /** Sections not shown: the author's release (its own entries follow) and the testers' checklist. */
    private val SKIPPED_PREFIXES = listOf("от автора", "из официального bydmate", "из версии автора", "что проверить")

    /** A heading «Что нового в 5.1.1.4» names the version, not a topic: its points go under «Новое». */
    private const val WHATS_NEW_PREFIX = "что нового"
    private const val NEW_TITLE = "Новое"
    private const val SUB_ITEM = "— "
    private const val NIGHTLY = "nightly"

    /** [authorChangelog] with the notes of [dir] before it; no dir or no notes: unchanged. */
    fun prepend(authorChangelog: String, dir: File?): String {
        val notes = dir?.listFiles()?.mapNotNull { f -> FILE_REGEX.matchEntire(f.name)?.let { it.groupValues[1] to f } }
            .orEmpty()
            .sortedWith { a, b -> compareVersions(b.first, a.first) }
        if (notes.isEmpty()) return authorChangelog
        val fork = notes.joinToString("\n") { (version, file) ->
            val nightly = File(file.parentFile, "v$version.prerelease").exists()
            toChangelog(version, nightly, file.readText(Charsets.UTF_8))
        }
        return fork + "\n" + authorChangelog
    }

    /** One release file as a changelog release; empty when nothing in it is shown. */
    fun toChangelog(version: String, nightly: Boolean, markdown: String): String {
        val groups = mutableListOf<Pair<String, MutableList<String>>>()
        var current: MutableList<String>? = null
        var skipping = false
        var top: Pair<String, MutableList<String>>? = null // points before any heading
        var paragraph = false // the last item is a paragraph (its next plain line joins it)

        fun target(): MutableList<String>? {
            if (skipping) return null
            current?.let { return it }
            val t = top ?: (NEW_TITLE to mutableListOf<String>()).also { top = it; groups += it }
            return t.second
        }

        for (raw in markdown.lines()) {
            if (raw.isBlank()) {
                paragraph = false
                continue
            }
            val heading = HEADING_REGEX.matchEntire(raw.trim())
            if (heading != null) {
                paragraph = false
                val level = heading.groupValues[1].length
                val title = inline(heading.groupValues[2])
                val lower = title.lowercase()
                if (level == 1) continue
                skipping = SKIPPED_PREFIXES.any { lower.startsWith(it) }
                current = if (skipping) {
                    null
                } else {
                    val name = if (lower.startsWith(WHATS_NEW_PREFIX)) NEW_TITLE else title
                    mutableListOf<String>().also { groups += name to it }
                }
                continue
            }
            if (raw.trimStart().startsWith("|") || raw.trimStart().startsWith("```")) continue
            val items = target() ?: continue
            val bullet = BULLET_REGEX.matchEntire(raw)
            val numbered = NUMBERED_REGEX.matchEntire(raw)
            when {
                bullet != null -> {
                    val text = inline(bullet.groupValues[2])
                    items += if (bullet.groupValues[1].isNotEmpty()) SUB_ITEM + text else text
                    paragraph = false
                }
                numbered != null -> {
                    items += inline(numbered.groupValues[1])
                    paragraph = false
                }
                // an indented line under a point, or the next line of a paragraph: the same item
                (raw.first().isWhitespace() || paragraph) && items.isNotEmpty() ->
                    items[items.lastIndex] = items.last() + " " + inline(raw)
                else -> {
                    items += inline(raw)
                    paragraph = true
                }
            }
        }
        val shown = groups.filter { it.second.isNotEmpty() }
        if (shown.isEmpty()) return ""
        return buildString {
            append("## [").append(version).append(']')
            if (nightly) append(" - ").append(NIGHTLY)
            append('\n')
            for ((title, items) in shown) {
                append("### ").append(title).append('\n')
                items.forEach { append("- ").append(it).append('\n') }
            }
        }
    }

    /** Links to their text (the screen shows plain text); the rest is the author's parser's job. */
    private fun inline(s: String): String =
        s.trim().replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1").replace(Regex("""\s+"""), " ")

    /** Numeric, part by part: 5.2.0.10 after 5.2.0.9. */
    internal fun compareVersions(a: String, b: String): Int {
        val pa = a.split('.').map { it.toIntOrNull() ?: 0 }
        val pb = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val c = pa.getOrElse(i) { 0 }.compareTo(pb.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }
}
