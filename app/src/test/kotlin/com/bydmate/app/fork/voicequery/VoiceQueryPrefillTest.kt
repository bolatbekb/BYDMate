package com.bydmate.app.fork.voicequery

import androidx.test.core.app.ApplicationProvider
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.TriggerDef
import com.bydmate.app.fork.automation.YAMUSIC_CAR_KIND
import com.bydmate.app.fork.automation.YamusicCarPayload
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class VoiceQueryPrefillTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val voice = TriggerDef("VoiceQuery", "", "==", "найди песню", "", kind = VOICE_QUERY_KIND)
    private val button = TriggerDef("Button", "", "==", "1", "", kind = "button_press")
    private fun youtube(q: String) = ActionDef("", "YouTube", "youtube", """{"query":"$q","mode":"play"}""")
    private fun yamusic(p: YamusicCarPayload) = ActionDef("", "Я.Музыка Car", YAMUSIC_CAR_KIND, p.toPayload())
    private fun query(a: ActionDef) = JSONObject(a.payload!!).optString("query")

    @Test fun `new youtube action in a voice rule gets the block`() {
        assertEquals(QUERY_TOKEN, query(prefillNewAction(youtube(""), listOf(voice), ctx)))
    }

    @Test fun `new action in another rule stays as it is`() {
        val a = youtube("")
        assertSame(a, prefillNewAction(a, listOf(button), ctx))
    }

    @Test fun `new yamusic action in a voice rule becomes the search with the block`() {
        val p = YamusicCarPayload.fromPayload(prefillNewAction(yamusic(YamusicCarPayload()), listOf(voice), ctx).payload)!!
        assertEquals("search", p.command)
        assertEquals(QUERY_TOKEN, p.text)
    }

    @Test fun `a typed query is never replaced`() {
        assertEquals("обзор", query(prefillNewAction(youtube("обзор"), listOf(voice), ctx)))
    }

    @Test fun `adding the voice trigger fills blank queries of the actions already there`() {
        val wave = yamusic(YamusicCarPayload())
        val search = yamusic(YamusicCarPayload(command = "search"))
        val out = prefillOnTriggerAdded(listOf(youtube(""), wave, search), voice)
        assertEquals(QUERY_TOKEN, query(out[0]))
        assertSame(wave, out[1])
        assertEquals(QUERY_TOKEN, YamusicCarPayload.fromPayload(out[2].payload)!!.text)
        assertEquals(listOf(youtube("")), prefillOnTriggerAdded(listOf(youtube("")), button))
    }

    @Test fun `switching to the search in a voice rule fills a blank text`() {
        assertEquals(QUERY_TOKEN, YamusicCarPayload(command = "search").prefilledSearch(true).text)
        assertEquals("", YamusicCarPayload(command = "search").prefilledSearch(false).text)
        assertEquals("", YamusicCarPayload(command = "wave").prefilledSearch(true).text)
    }
}
