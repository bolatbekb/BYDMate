package com.bydmate.app.fork.startup

import android.content.Context
import com.bydmate.app.data.local.LocalePreferences

/**
 * fork: the start screen known without the database (owner 2026-12-10, the open lag): after the setup, the prefs
 * mirror the app start already reads says so, and the home is drawn in the first frame instead of after an empty one
 * that waited for Room. Null: not known, the database decides (AppNavigation, as before).
 */
fun knownStart(context: Context): String? =
    if (runCatching { LocalePreferences(context).isSetupCompletedMirror() }.getOrDefault(false)) "dashboard" else null
