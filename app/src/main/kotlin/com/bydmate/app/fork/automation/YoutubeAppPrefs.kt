package com.bydmate.app.fork.automation

import android.content.Context

// fork: voice query — which app the YouTube commands go to.

enum class YoutubeApp(val key: String) {
    AUTO("auto"),
    STREAMTUBE("streamtube"),
    YOUTUBE("youtube"),
    ;

    companion object {
        fun fromKey(key: String?): YoutubeApp = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

object YoutubeAppPrefs {
    const val PREFS = "bydmate_youtube_app"
    private const val KEY = "target"

    fun get(context: Context): YoutubeApp =
        YoutubeApp.fromKey(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))

    fun set(context: Context, app: YoutubeApp) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, app.key).apply()
    }
}
