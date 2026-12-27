package com.bydmate.app.fork.voicequery

import com.bydmate.app.data.local.entity.ActionDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class VoiceQueryTest {
    @Test fun tailKeepsSpokenCase() =
        assertEquals("Группа крови", VoiceQuery.tail("Найди песню Группа крови", "найди песню"))

    @Test fun leadingFillersSkippedTailKept() =
        assertEquals("позвони мне", VoiceQuery.tail("найди, пожалуйста, песню позвони мне", "найди песню"))

    @Test fun emptyOrDifferentTailIsNull() {
        assertNull(VoiceQuery.tail("найди песню", "найди песню"))
        assertNull(VoiceQuery.tail("найди альбом кино", "найди песню"))
    }

    @Test fun yoHandled() {
        assertEquals("зелёную", VoiceQuery.tail("найди ёлку зелёную", "найди елку"))
        assertEquals("ёжик", VoiceQuery.tail("найди песню ёжик", "найди песню"))
    }

    @Test fun hyphenatedWordMatchesTwoPhraseWords() {
        assertEquals("весёлое", VoiceQuery.tail("найди что-нибудь весёлое", "найди что нибудь"))
        assertEquals("весёлое", VoiceQuery.tail("найди что нибудь весёлое", "найди что-нибудь"))
        assertNull(VoiceQuery.tail("найди что-нибудь", "найди что"))
    }

    @Test fun tailCapped() =
        assertEquals(200, VoiceQuery.tail("найди песню " + "а".repeat(300), "найди песню")!!.length)

    @Test fun matchPrefersLongestPhrase() {
        val rules = listOf(
            VoiceQueryRule(1, "short", "найди"),
            VoiceQueryRule(2, "song", "найди песню"),
        )
        assertEquals(VoiceQueryMatch(2, "song", "кино"), VoiceQuery.match("найди песню кино", rules))
    }

    @Test fun matchEqualPhrasesFirstWins() {
        val rules = listOf(VoiceQueryRule(1, "a", "найди"), VoiceQueryRule(2, "b", "найди"))
        assertEquals(1L, VoiceQuery.match("найди кино", rules)!!.ruleId)
        assertNull(VoiceQuery.match("открой окно", rules))
    }

    private fun act(kind: String, payload: String?) = ActionDef("c", "n", kind, payload)

    @Test fun substituteJsonString() {
        val r = VoiceQuery.substitute(listOf(act("youtube", """{"query":"обзор {query}","mode":"play"}""")), "кино")
        assertEquals("обзор кино", org.json.JSONObject(r[0].payload!!).getString("query"))
        assertEquals("play", org.json.JSONObject(r[0].payload!!).getString("mode"))
    }

    @Test fun substituteUrlEncodedAndTwice() {
        val r = VoiceQuery.substitute(listOf(act("url", """{"url":"https://x/?q={query}&r={query}"}""")), "кино")
        val u = org.json.JSONObject(r[0].payload!!).getString("url")
        assertEquals("https://x/?q=%D0%BA%D0%B8%D0%BD%D0%BE&r=%D0%BA%D0%B8%D0%BD%D0%BE", u)
    }

    @Test fun substituteNoTokenSameObject() {
        val a = act("youtube", """{"query":"x"}""")
        assertSame(a, VoiceQuery.substitute(listOf(a), "кино")[0])
    }

    @Test fun substituteNonJsonUnchanged() {
        val a = act("speak", "plain {query}")
        assertEquals(a, VoiceQuery.substitute(listOf(a), "кино")[0])
    }

    @Test fun encodeQuerySpaces() = assertEquals("a%20b", encodeQuery("a b"))
}
