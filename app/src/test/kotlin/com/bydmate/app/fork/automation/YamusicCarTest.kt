package com.bydmate.app.fork.automation

import com.bydmate.app.data.automation.ActionValidationError
import com.bydmate.app.data.automation.RuleDraftValidator
import com.bydmate.app.data.automation.RuleJournal
import com.bydmate.app.data.local.entity.ActionDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.json.JSONObject
import org.junit.Test

class YamusicCarTest {
    private fun action(payload: String?) = ActionDef("", "x", "yamusic_car", payload)

    @Test fun `every command maps to its exact address`() {
        val fixed = mapOf(
            "wave" to "yamusiccar://play/wave",
            "likes" to "yamusiccar://play/likes",
            "likes_shuffle" to "yamusiccar://play/likes?shuffle=1",
            "resume" to "yamusiccar://play/resume",
            "disk" to "yamusiccar://play/disk",
            "play" to "yamusiccar://control/play",
            "pause" to "yamusiccar://control/pause",
            "toggle" to "yamusiccar://control/toggle",
            "stop" to "yamusiccar://control/stop",
            "next" to "yamusiccar://control/next",
            "prev" to "yamusiccar://control/prev",
            "like" to "yamusiccar://control/like",
            "shuffle_on" to "yamusiccar://control/shuffle?on=1",
            "shuffle_off" to "yamusiccar://control/shuffle?on=0",
            "repeat_off" to "yamusiccar://control/repeat?mode=off",
            "repeat_all" to "yamusiccar://control/repeat?mode=all",
            "repeat_one" to "yamusiccar://control/repeat?mode=one",
            "open" to "yamusiccar://open",
        )
        fixed.forEach { (cmd, uri) -> assertEquals(cmd, uri, yamusicCarUri(cmd, null, false)) }
        assertEquals("yamusiccar://play/wave?station=artist:A-1_b", yamusicCarUri("wave_artist", "A-1_b", false))
        assertEquals("yamusiccar://play/wave?station=track:123", yamusicCarUri("wave_track", "123", false))
        assertEquals("yamusiccar://play/wave?station=album:x", yamusicCarUri("wave_album", "x", false))
        assertEquals("yamusiccar://play/wave?station=playlist:12345_3", yamusicCarUri("wave_playlist", "12345_3", false))
    }

    @Test fun `every command in the list is built`() {
        YAMUSIC_CAR_COMMANDS.forEach { c ->
            val id = when (c.id) { "wave_playlist" -> "1_2"; else -> if (c.idKind == YamusicCarId.NONE) null else "abc" }
            val uri = if (c.id == "search") YamusicCarPayload(command = "search", text = "x").uri() else yamusicCarUri(c.id, id, false)
            assertNotNull(c.id, uri)
        }
        assertEquals(23, YAMUSIC_CAR_COMMANDS.size)
    }

    @Test fun `show appends ui=show with the right separator and never to open`() {
        assertEquals("yamusiccar://play/wave?ui=show", yamusicCarUri("wave", null, true))
        assertEquals("yamusiccar://play/likes?shuffle=1&ui=show", yamusicCarUri("likes_shuffle", null, true))
        assertEquals("yamusiccar://play/wave?station=artist:a&ui=show", yamusicCarUri("wave_artist", "a", true))
        assertEquals("yamusiccar://control/next?ui=show", yamusicCarUri("next", null, true))
        assertEquals("yamusiccar://open", yamusicCarUri("open", null, true))
    }

    @Test fun `bad ids give null`() {
        val long65 = "a".repeat(65)
        listOf(null, "", " ", "a b", long65, "Иван", "a:b", "a/b").forEach {
            assertNull("artist $it", yamusicCarUri("wave_artist", it, false))
        }
        assertEquals("yamusiccar://play/wave?station=track:${"a".repeat(64)}", yamusicCarUri("wave_track", "a".repeat(64), false))
    }

    @Test fun `bad playlist ids give null`() {
        assertNull(yamusicCarUri("wave_playlist", "abc_3", false))
        assertNull(yamusicCarUri("wave_playlist", "123_1234567890123", false))
        assertNull(yamusicCarUri("wave_playlist", "123_", false))
        assertNull(yamusicCarUri("wave_playlist", "_3", false))
        assertNull(yamusicCarUri("wave_playlist", "123", false))
        assertNull(yamusicCarUri("wave_playlist", null, false))
        assertEquals("yamusiccar://play/wave?station=playlist:1_123456789012", yamusicCarUri("wave_playlist", "1_123456789012", false))
    }

    @Test fun `unknown command gives null`() {
        assertNull(yamusicCarUri("nope", null, false))
        assertNull(yamusicCarUri("", null, false))
    }

    @Test fun `payload is turned into the address`() {
        assertEquals("yamusiccar://play/wave?station=artist:ab&ui=show",
            yamusicCarUriFromPayload("""{"command":"wave_artist","id":"ab","show":true}"""))
        assertEquals("yamusiccar://play/wave?station=playlist:7_9",
            yamusicCarUriFromPayload("""{"command":"wave_playlist","uid":"7","kind":"9"}"""))
        assertNull(yamusicCarUriFromPayload("""{"command":"wave_artist"}"""))
        assertNull(yamusicCarUriFromPayload("not json"))
        assertNull(yamusicCarUriFromPayload(null))
    }

    @Test fun `validator rejects a bad id and accepts a good one`() {
        assertEquals(ActionValidationError.YamusicCarInvalid(1),
            RuleDraftValidator.validateActions(listOf(action("""{"command":"wave_artist","id":"a b"}"""))))
        assertEquals(ActionValidationError.YamusicCarInvalid(1),
            RuleDraftValidator.validateActions(listOf(action("""{"command":"bogus"}"""))))
        assertNull(RuleDraftValidator.validateActions(listOf(action("""{"command":"wave_artist","id":"ab"}"""))))
        assertNull(RuleDraftValidator.validateActions(listOf(action("""{"command":"next","show":true}"""))))
    }

    @Test fun `journal shows the command only, never an id`() {
        val shown = RuleJournal.shownPayload(action("""{"command":"wave_artist","id":"SECRET","show":true}"""))
        assertEquals("""{"command":"wave_artist"}""", shown)
    }

    @Test fun `writer drops show for open and writes only the fields that apply`() {
        val open = JSONObject(YamusicCarPayload(command = "open", show = true).toPayload())
        assertEquals(false, open.getBoolean("show"))
        assertEquals("open", open.getString("command"))
        val playlist = JSONObject(YamusicCarPayload(command = "wave_playlist", id = "x", uid = " 7 ", kind = "9", show = true).toPayload())
        assertEquals("7", playlist.getString("uid"))
        assertEquals("9", playlist.getString("kind"))
        assertEquals(false, playlist.has("id"))
        assertEquals(true, playlist.getBoolean("show"))
        val station = JSONObject(YamusicCarPayload(command = "wave_track", id = "ab", uid = "7").toPayload())
        assertEquals("ab", station.getString("id"))
        assertEquals(false, station.has("uid"))
    }

    @Test fun `switching the command clears the fields that no longer apply`() {
        val artist = YamusicCarPayload(command = "wave_artist", id = "ab", show = true)
        assertEquals("", artist.withCommand("wave_track").id)
        assertEquals("", artist.withCommand("wave_playlist").id)
        assertEquals(true, artist.withCommand("next").show)
        assertEquals(false, artist.withCommand("open").show)
        val playlist = YamusicCarPayload(command = "wave_playlist", uid = "7", kind = "9")
        val next = playlist.withCommand("next")
        assertEquals("", next.uid)
        assertEquals("", next.kind)
    }

    @Test fun `picking the command already chosen keeps the typed ids`() {
        val p = YamusicCarPayload(command = "wave_artist", id = "abc_1", show = true)
        assertEquals(p, p.withCommand("wave_artist"))
        val pl = YamusicCarPayload(command = "wave_playlist", uid = "123", kind = "7")
        assertEquals(pl, pl.withCommand("wave_playlist"))
    }

    @Test fun `picking another command still clears the ids`() {
        val p = YamusicCarPayload(command = "wave_artist", id = "abc_1")
        assertEquals("", p.withCommand("wave_track").id)
    }

    private val blood = "%D0%93%D1%80%D1%83%D0%BF%D0%BF%D0%B0%20%D0%BA%D1%80%D0%BE%D0%B2%D0%B8"

    @Test fun `search address play, show flag, list mode`() {
        assertEquals("yamusiccar://play/search?text=$blood&type=track&speak=0",
            yamusicCarSearchUri("Группа крови", "track", "play", false))
        assertEquals("yamusiccar://play/search?text=$blood&type=track&speak=0&ui=show",
            yamusicCarSearchUri("Группа крови", "track", "play", true))
        listOf(false, true).forEach {
            assertEquals("yamusiccar://play/search?text=$blood&type=album&speak=0&mode=show&ui=show",
                yamusicCarSearchUri("Группа крови", "album", "show", it))
        }
    }

    @Test fun `search bad type becomes track, empty text is null, long text cut to 200`() {
        assertEquals("yamusiccar://play/search?text=a&type=track&speak=0", yamusicCarSearchUri(" a ", "bogus", "play", false))
        assertNull(yamusicCarSearchUri("   ", "track", "play", false))
        val uri = yamusicCarSearchUri("a".repeat(250), "artist", "play", false)!!
        assertEquals("a".repeat(200), uri.substringAfter("text=").substringBefore("&"))
        assertNull(yamusicCarUri("search", null, false))
    }

    @Test fun `search payload round trip and old payload unchanged`() {
        val p = YamusicCarPayload(command = "search", text = "кино", type = "artist", result = "show", show = true)
        assertEquals(p, YamusicCarPayload.fromPayload(p.toPayload()))
        assertEquals("yamusiccar://play/search?text=%D0%BA%D0%B8%D0%BD%D0%BE&type=artist&speak=0&mode=show&ui=show", p.uri())
        assertEquals(setOf("command", "show"), JSONObject(YamusicCarPayload().toPayload()).keys().asSequence().toSet())
        assertEquals(YamusicCarPayload(), YamusicCarPayload.fromPayload("""{"command":"wave"}"""))
    }

    @Test fun `switching command clears search fields`() {
        val p = YamusicCarPayload(command = "search", text = "x", type = "album", result = "show")
        val w = p.withCommand("wave")
        assertEquals("", w.text); assertEquals("track", w.type); assertEquals("play", w.result)
        assertEquals(p, p.withCommand("search"))
    }

    @Test fun `search text with control characters is one line`() {
        assertEquals("yamusiccar://play/search?text=a%20b&type=track&speak=0",
            yamusicCarSearchUri("a\n\tb", "track", "play", false))
        assertNull(yamusicCarSearchUri("\n\t", "track", "play", false))
    }

    @Test fun `longest cyrillic search fits the address Я Музыка Car accepts`() {
        assertTrue(yamusicCarSearchUri("я".repeat(250), "album", "show", true)!!.length <= 2048)
    }
}
