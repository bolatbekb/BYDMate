package com.bydmate.app.fork.voicequery

import com.bydmate.app.data.automation.RuleParseResult
import com.bydmate.app.data.automation.RuleShare
import com.bydmate.app.fork.automation.yamusicCarUriFromPayload
import com.bydmate.app.fork.automation.streamTubeUri
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The voice-query scenarios of the library (`scenarios/music`, `scenarios/video`) import and build the right addresses. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class VoiceQueryScenarioFilesTest {
    private val names = listOf("music/ym-play-track", "music/ym-play-album", "music/ym-play-artist", "music/ym-find-track",
        "music/ym-find-album", "music/ym-find-artist", "video/st-play", "video/st-find")

    /** The library folder of the repository (unit tests run in `app/`). */
    private fun load(name: String): String = java.io.File("../scenarios/$name.json").readText()

    @Test fun `every file imports with two voice phrases joined by OR and one action`() {
        names.forEach { n ->
            val r = RuleShare.parse(load(n), "call")
            assertTrue("$n: $r", r is RuleParseResult.Ok)
            val rule = (r as RuleParseResult.Ok).rule
            assertEquals("OR", rule.triggerLogic)
            assertEquals(2, rule.triggers.count { it.kind == VOICE_QUERY_KIND })
            assertEquals(1, rule.actions.size)
        }
    }

    @Test fun `the actions build the search addresses with the spoken query`() {
        val q = "Группа крови"
        val find = (RuleShare.parse(load("music/ym-find-track"), "call") as RuleParseResult.Ok).rule
        val uri = yamusicCarUriFromPayload(VoiceQuery.substitute(find.actions, q).single().payload)!!
        assertTrue(uri, uri.startsWith("yamusiccar://play/search?text=${encodeQuery(q)}&type=track&speak=0&mode=show"))
        val yt = (RuleShare.parse(load("video/st-find"), "call") as RuleParseResult.Ok).rule
        val query = JSONObject(VoiceQuery.substitute(yt.actions, q).single().payload!!).getString("query")
        assertEquals("streamtube://search?q=${encodeQuery(q)}", streamTubeUri("search", query))
    }
}
