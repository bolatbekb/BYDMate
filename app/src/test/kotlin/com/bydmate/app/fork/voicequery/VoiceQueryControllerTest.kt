package com.bydmate.app.fork.voicequery

import android.content.Context
import com.bydmate.app.agent.AgentOrchestrator
import com.bydmate.app.agent.AgentResult
import com.bydmate.app.data.automation.ActionDispatcher
import com.bydmate.app.data.automation.AutomationEngine
import com.bydmate.app.data.automation.DispatchResult
import com.bydmate.app.data.automation.VoiceFireResult
import com.bydmate.app.data.local.dao.RuleDao
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.RuleEntity
import com.bydmate.app.util.appStringsOver
import com.bydmate.app.voice.AgentIdentity
import com.bydmate.app.voice.AgentPersona
import com.bydmate.app.voice.AudioCapture
import com.bydmate.app.voice.ContinuousAsr
import com.bydmate.app.voice.ContinuousAsrEvent
import com.bydmate.app.voice.RuStressMarker
import com.bydmate.app.voice.TtsEngine
import com.bydmate.app.voice.TtsVoiceCatalog
import com.bydmate.app.voice.VoiceAutomationResolver
import com.bydmate.app.voice.VoiceController
import com.bydmate.app.voice.VoiceEarcon
import com.bydmate.app.voice.VoiceGate
import com.bydmate.app.voice.VoiceJournal
import com.bydmate.app.voice.VoiceJournalEntry
import com.bydmate.app.voice.VoiceRefusal
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Collections

/** «Голос с запросом» in the voice session: after the built-in parser, before the agent; a quiet answer. */
class VoiceQueryControllerTest {

    private class FakeContinuousAsr : ContinuousAsr {
        val events = MutableSharedFlow<ContinuousAsrEvent>(extraBufferCapacity = 16)
        override fun isReady(): Boolean = true
        override fun transcribe(pcm: Flow<ShortArray>): Flow<ContinuousAsrEvent> = events
    }

    private class Rig(
        val controller: VoiceController,
        val asr: FakeContinuousAsr,
        val engine: AutomationEngine,
        val journal: VoiceJournal,
        val tts: TtsEngine,
        val earcon: VoiceEarcon,
    ) {
        val dispatched: MutableList<String> = Collections.synchronizedList(mutableListOf())
        val answers: MutableList<String> = Collections.synchronizedList(mutableListOf())
    }

    private fun awaitTrue(timeoutMs: Long = 10_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(20)
        }
        fail("condition not met within ${timeoutMs}ms")
    }

    private fun rig(phrase: String, fire: VoiceFireResult = VoiceFireResult.Fired, rulesFail: Boolean = false): Rig {
        val gate = mockk<VoiceGate> {
            every { isEnabled() } returns true
            every { vehicleSnapshot() } returns null
            every { ttsEnabled() } returns true
            every { closeAfterCommand() } returns false
            every { snapshotAgeMs() } returns null // no live snapshot: a vehicle question is not answered
        }
        val audioCapture = mockk<AudioCapture>(relaxed = true)
        every { audioCapture.captureSession(any(), any<(ShortArray) -> Any?>()) } returns flow { }
        val dao = mockk<RuleDao>()
        // the exact «Голос» lookup reads first; a failing second read is the query lookup's
        if (rulesFail) coEvery { dao.getEnabled() } returns emptyList<RuleEntity>() andThenThrows IllegalStateException("db gone")
        else coEvery { dao.getEnabled() } returns listOf(queryRule(phrase))
        val resolver = VoiceAutomationResolver(dao)
        val engine = mockk<AutomationEngine>(relaxed = true)
        coEvery { engine.fireVoiceRule(any(), any(), any()) } returns fire
        val agent = mockk<AgentOrchestrator>(relaxed = true)
        coEvery { agent.ask(any(), any(), any()) } returns AgentResult.Disabled
        coEvery { agent.expectsFollowUp() } returns false
        val ctx = mockk<Context>(relaxed = true)
        every { ctx.createConfigurationContext(any()) } returns ctx
        val tts = mockk<TtsEngine>(relaxed = true) { every { speaking } returns MutableStateFlow(false) }
        val earcon = mockk<VoiceEarcon>(relaxed = true)
        val dispatcher = mockk<ActionDispatcher>(relaxed = true)
        val asr = FakeContinuousAsr()
        val journal = VoiceJournal()
        val controller = VoiceController(
            audioCapture, dispatcher, earcon, gate,
            engine, resolver, agent, ctx, tts, journal, asr,
            agentIdentity = { AgentIdentity("", AgentPersona.NAVIGATOR) },
            ttsModelManager = mockk(relaxed = true),
            ruStressMarker = RuStressMarker { null },
            selectedTtsVoice = { TtsVoiceCatalog.byId("dmitri") },
            appStrings = appStringsOver(ctx),
        )
        return Rig(controller, asr, engine, journal, tts, earcon).also { r ->
            controller.showAnswerHook = { r.answers += it }
            coEvery { dispatcher.dispatch(any<ActionDef>(), any()) } answers {
                r.dispatched += firstArg<ActionDef>().command
                DispatchResult(true)
            }
        }
    }

    private fun queryRule(phrase: String) = RuleEntity(
        id = 9L, name = "Песня", enabled = true, triggerLogic = "AND",
        triggers = """[{"param":"","chineseName":"","operator":"==","value":"$phrase","displayName":"$phrase","kind":"voice_query"}]""",
        actions = """[{"command":"","displayName":"x","kind":"yamusic_car","payload":"{\"text\":\"{query}\"}"}]""",
    )

    private fun Rig.say(text: String): VoiceJournalEntry {
        controller.onPttPressed()
        awaitTrue { controller.listening.value }
        awaitTrue { asr.events.subscriptionCount.value >= 1 }
        asr.events.tryEmit(ContinuousAsrEvent.Utterance(text))
        awaitTrue { journal.entries.value.isNotEmpty() }
        return journal.entries.value.first()
    }

    @Test fun `a query rule fires with the spoken tail and answers quietly`() {
        val r = rig("найди песню")
        val entry = r.say("найди песню Группа крови")

        assertEquals(VoiceJournalEntry.Route.AUTOMATION, entry.route)
        assertEquals("Песня", entry.command)
        coVerify(exactly = 1) { r.engine.fireVoiceRule(9L, any(), "Группа крови") }
        awaitTrue { r.answers.isNotEmpty() }
        assertEquals(listOf("🎤 Группа крови"), r.answers.toList())
        verify(exactly = 2) { r.earcon.ok() } // the session start and the fired rule
        verify(exactly = 0) { r.earcon.fail() }
        verify(exactly = 0) { r.tts.speak(any()) }
    }

    @Test fun `a confirming query rule is quiet too`() {
        val r = rig("найди песню", VoiceFireResult.Confirming)
        r.say("найди песню кино")
        awaitTrue { r.answers.isNotEmpty() }
        assertEquals(listOf("🎤 кино"), r.answers.toList())
        verify(exactly = 0) { r.tts.speak(any()) }
    }

    @Test fun `a blocked query rule says why like a voice rule`() {
        val r = rig("найди песню", VoiceFireResult.ConstraintNotMet("нет сети"))
        val entry = r.say("найди песню кино")
        assertEquals(VoiceJournalEntry.Route.AUTOMATION, entry.route)
        assertEquals(VoiceJournalEntry.Outcome.BLOCKED, entry.outcome)
        verify(exactly = 1) { r.earcon.fail() }
    }

    @Test fun `a built-in command is never taken by a query rule`() {
        val r = rig("закрой")
        val entry = r.say("закрой окна")

        assertEquals(VoiceJournalEntry.Route.NLU, entry.route)
        assertEquals(listOf("车窗关闭"), r.dispatched.toList())
        coVerify(exactly = 0) { r.engine.fireVoiceRule(any(), any(), any()) }
    }

    @Test fun `a vehicle question without a live value goes to the agent, not a query rule`() {
        val r = rig("сколько")
        val entry = r.say("сколько градусов на улице")
        assertEquals(VoiceJournalEntry.Route.REFUSED, entry.route)
        assertEquals(VoiceRefusal.VALUE_UNKNOWN, entry.refusal)
        coVerify(exactly = 0) { r.engine.fireVoiceRule(any(), any(), any()) }
    }

    @Test fun `an empty tail goes to the agent`() {
        val r = rig("найди песню")
        val entry = r.say("найди песню")
        assertEquals(VoiceJournalEntry.Route.REFUSED, entry.route)
        coVerify(exactly = 0) { r.engine.fireVoiceRule(any(), any(), any()) }
    }

    @Test fun `a failing rule read goes to the agent as before`() {
        val r = rig("найди песню", rulesFail = true)
        val entry = r.say("найди песню кино")
        assertTrue(entry.route == VoiceJournalEntry.Route.REFUSED || entry.route == VoiceJournalEntry.Route.AGENT)
        coVerify(exactly = 0) { r.engine.fireVoiceRule(any(), any(), any()) }
    }
}
