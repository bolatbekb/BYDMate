package com.bydmate.app.fork.voicequery

import com.bydmate.app.data.automation.StrippedUrl

/** Export of an «Открыть ссылку» address that holds [QUERY_TOKEN]: `java.net.URI` refuses `{}`. */
object VoiceQueryShare {
    // URI-safe and not a credential name, so the author's stripping keeps it where it stands.
    private const val PLACEHOLDER = "QUERYTOKEN0"

    fun stripUrl(url: String, strip: (String) -> StrippedUrl): StrippedUrl {
        if (QUERY_TOKEN !in url || PLACEHOLDER in url) return strip(url)
        val stripped = strip(url.replace(QUERY_TOKEN, PLACEHOLDER))
        return stripped.copy(url = stripped.url.replace(PLACEHOLDER, QUERY_TOKEN))
    }
}
