package com.bydmate.app.fork.automation

import android.content.Intent
import com.bydmate.app.data.automation.DispatchResult
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// fork: voice query
class StreamTubeTest {
    @Test fun `play and search addresses`() {
        assertEquals("streamtube://play?q=%D0%BE%D0%B1%D0%B7%D0%BE%D1%80%20BYD%20Seal", streamTubeUri("play", "обзор BYD Seal"))
        assertEquals("streamtube://search?q=a%20b", streamTubeUri("search", "a b"))
        assertEquals("streamtube://play?q=a", streamTubeUri("weird", "a"))
    }

    @Test fun `blank query is null`() {
        assertNull(streamTubeUri("play", "  "))
    }

    @Test fun `long query is cut to 200 characters before encoding`() {
        assertEquals("streamtube://play?q=" + "a".repeat(200), streamTubeUri("play", "a".repeat(250)))
    }

    @Test fun `long cyrillic query is cut to fit the address StreamTube accepts`() {
        val uri = streamTubeUri("play", "я".repeat(200))!!
        assertTrue(uri.length <= STREAMTUBE_MAX_URI)
        assertEquals("streamtube://play?q=" + "%D1%8F".repeat(167), uri)
    }

    @Test fun `cut never splits an emoji`() {
        val uri = streamTubeUri("search", "\uD83C\uDFB5".repeat(100))!!
        assertTrue(uri.length <= STREAMTUBE_MAX_URI)
        assertTrue(uri.endsWith("%F0%9F%8E%B5"))
    }

    @Test fun `control characters become spaces`() {
        assertEquals("streamtube://play?q=a%20b%20c", streamTubeUri("play", "a\nb\t\tc"))
    }

    @Test fun `reserved characters are escaped`() {
        assertEquals("streamtube://play?q=a%26b%23c%3Fd%25", streamTubeUri("play", "a&b#c?d%"))
    }

    @Test fun `target by choice and installed apps`() {
        assertEquals(STREAMTUBE_PACKAGE, youtubeTarget(YoutubeApp.AUTO, true, true))
        assertEquals(YOUTUBE_STOCK, youtubeTarget(YoutubeApp.AUTO, false, true))
        assertEquals(YOUTUBE_STOCK, youtubeTarget(YoutubeApp.STREAMTUBE, false, true))
        assertEquals(STREAMTUBE_PACKAGE, youtubeTarget(YoutubeApp.STREAMTUBE, true, true))
        assertEquals(YOUTUBE_STOCK, youtubeTarget(YoutubeApp.YOUTUBE, true, true))
        assertEquals(STREAMTUBE_PACKAGE, youtubeTarget(YoutubeApp.YOUTUBE, true, false))
        assertNull(youtubeTarget(YoutubeApp.AUTO, false, false))
        assertNull(youtubeTarget(YoutubeApp.YOUTUBE, false, false))
    }

    @Test fun `app key round trip`() {
        assertEquals(YoutubeApp.AUTO, YoutubeApp.fromKey(null))
        assertEquals(YoutubeApp.AUTO, YoutubeApp.fromKey("junk"))
        assertEquals(YoutubeApp.STREAMTUBE, YoutubeApp.fromKey("streamtube"))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class StreamTubeDispatchTest {
    private val sent = mutableListOf<Pair<Intent, String>>()
    private var minimized = 0
    private fun run(payload: String?, choice: YoutubeApp, st: Boolean, yt: Boolean): DispatchResult? = runBlocking {
        dispatchStreamTube(
            payload?.let { JSONObject(it) }, choice, { it == STREAMTUBE_PACKAGE && st || it != STREAMTUBE_PACKAGE && yt },
            { i, l -> sent += i to l; DispatchResult(true) }, { minimized++ },
        )
    }

    @Test fun `streamtube gets a VIEW intent with its package and a label without the text`() {
        val r = run("""{"query":"обзор","mode":"search"}""", YoutubeApp.AUTO, true, true)
        assertTrue(r!!.success)
        val (intent, label) = sent.single()
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(STREAMTUBE_PACKAGE, intent.`package`)
        assertEquals("streamtube://search?q=%D0%BE%D0%B1%D0%B7%D0%BE%D1%80", intent.dataString)
        assertEquals("streamtube_search:5", label)
        assertEquals(1, minimized)
    }

    @Test fun `youtube target, missing query and no apps hand off to author code`() {
        assertNull(run("""{"query":"x"}""", YoutubeApp.YOUTUBE, true, true))
        assertNull(run("""{"query":" "}""", YoutubeApp.AUTO, true, true))
        assertNull(run(null, YoutubeApp.AUTO, true, true))
        assertNull(run("""{"query":"x"}""", YoutubeApp.AUTO, false, false))
        assertTrue(sent.isEmpty())
    }

    private fun runFailing(yt: Boolean): DispatchResult? = runBlocking {
        dispatchStreamTube(
            JSONObject("""{"query":"обзор"}"""), YoutubeApp.AUTO, { it == STREAMTUBE_PACKAGE || yt },
            { i, l -> sent += i to l; DispatchResult(false, "boom") }, { minimized++ },
        )
    }

    @Test fun `a failed StreamTube start falls back to stock YouTube when it is installed`() {
        assertNull(runFailing(yt = true))
        assertEquals(1, sent.size)
        assertEquals(0, minimized)
    }

    @Test fun `a failed StreamTube start without stock YouTube reports the failure`() {
        val r = runFailing(yt = false)
        assertTrue(r != null && !r.success)
        assertEquals(0, minimized)
    }
}
