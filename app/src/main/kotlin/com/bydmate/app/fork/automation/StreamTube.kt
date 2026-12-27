package com.bydmate.app.fork.automation

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.bydmate.app.data.automation.DispatchResult
import com.bydmate.app.fork.voicequery.MAX_QUERY
import com.bydmate.app.fork.voicequery.encodeQuery
import com.bydmate.app.fork.voicequery.oneLineQuery
import org.json.JSONObject

// fork: voice query — YouTube commands to StreamTube.

const val STREAMTUBE_PACKAGE = "io.github.streamtube.android"

/** The first StreamTube that takes `streamtube://play` and `streamtube://search`. */
const val STREAMTUBE_MIN_VERSION = "0.3.8"

/** Marker: the target is stock YouTube, the author's code picks its package. */
const val YOUTUBE_STOCK = "youtube"

private val YOUTUBE_PACKAGES = listOf("anddea.youtube", "com.google.android.youtube")

/** StreamTube ignores a longer address (its `AppLink.MAX_URI`): 200 Cyrillic letters encode to 1200. */
internal const val STREAMTUBE_MAX_URI = 1024

/** streamtube://play?q=… or streamtube://search?q=…; null for an empty query. A query too long to fit [STREAMTUBE_MAX_URI] once encoded loses its tail. */
fun streamTubeUri(mode: String, query: String): String? {
    var q = oneLineQuery(query) ?: return null
    val prefix = "streamtube://${if (mode == "search") "search" else "play"}?q="
    var enc = encodeQuery(q)
    while (prefix.length + enc.length > STREAMTUBE_MAX_URI) {
        q = q.dropLast(if (q.length > 1 && q[q.length - 1].isLowSurrogate()) 2 else 1).trimEnd()
        enc = encodeQuery(q)
    }
    return prefix + enc
}

/** The StreamTube package, [YOUTUBE_STOCK], or null when neither app is installed. */
fun youtubeTarget(choice: YoutubeApp, streamTubeInstalled: Boolean, youtubeInstalled: Boolean): String? {
    val preferStream = choice == YoutubeApp.STREAMTUBE || choice == YoutubeApp.AUTO
    return when {
        preferStream && streamTubeInstalled -> STREAMTUBE_PACKAGE
        youtubeInstalled -> YOUTUBE_STOCK
        streamTubeInstalled -> STREAMTUBE_PACKAGE
        else -> null
    }
}

/** null = not ours (stock YouTube, no query or no app): the author's code goes on. */
suspend fun dispatchStreamTube(
    payload: JSONObject?,
    context: Context,
    start: (Intent, String) -> DispatchResult,
    minimize: suspend (JSONObject?) -> Unit,
): DispatchResult? = dispatchStreamTube(
    payload, YoutubeAppPrefs.get(context), { isLaunchable(context, it) }, start, minimize,
)

internal suspend fun dispatchStreamTube(
    payload: JSONObject?,
    choice: YoutubeApp,
    installed: (String) -> Boolean,
    start: (Intent, String) -> DispatchResult,
    minimize: suspend (JSONObject?) -> Unit,
): DispatchResult? {
    val query = payload?.optString("query")?.takeIf(String::isNotBlank) ?: return null
    val target = youtubeTarget(choice, installed(STREAMTUBE_PACKAGE), YOUTUBE_PACKAGES.any(installed))
    if (target != STREAMTUBE_PACKAGE) return null
    val mode = if (payload.optString("mode") == "search") "search" else "play"
    val uri = streamTubeUri(mode, query) ?: return null
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        .setPackage(STREAMTUBE_PACKAGE)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    // The label never carries the query text: only the mode and the length.
    val result = start(intent, "streamtube_$mode:${query.trim().take(MAX_QUERY).length}")
    // StreamTube refused the address: stock YouTube, when there is one, gets the command instead.
    if (!result.success) return if (YOUTUBE_PACKAGES.any(installed)) null else result
    minimize(payload)
    return result
}

fun isLaunchable(context: Context, pkg: String): Boolean =
    context.packageManager.getLaunchIntentForPackage(pkg) != null

/** Packages behind «ютуб» for `launch_app`: StreamTube first when the setting resolves to it. */
fun youtubeAliasPackages(context: Context, author: List<String>): List<String> {
    val target = youtubeTarget(
        YoutubeAppPrefs.get(context), isLaunchable(context, STREAMTUBE_PACKAGE), author.any { isLaunchable(context, it) },
    )
    return if (target == STREAMTUBE_PACKAGE) listOf(STREAMTUBE_PACKAGE) + author else author
}

/** Where the YouTube action goes on this head unit by the setting: [STREAMTUBE_PACKAGE], [YOUTUBE_STOCK] or null. */
fun youtubeTargetFor(context: Context): String? = youtubeTarget(
    YoutubeAppPrefs.get(context),
    isLaunchable(context, STREAMTUBE_PACKAGE),
    YOUTUBE_PACKAGES.any { isLaunchable(context, it) },
)
