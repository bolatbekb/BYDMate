package com.bydmate.app.data.automation

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.bydmate.app.data.local.dao.RuleDao
import com.bydmate.app.data.local.dao.RuleLogDao
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.RuleEntity
import com.bydmate.app.data.remote.diParsData
import com.bydmate.app.data.repository.PlaceRepository
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkObject
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** fork: voice query — fireVoiceRule substitutes the spoken query into the rule's actions. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AutomationEngineVoiceQueryTest {

    private val searchAction = ActionDef(
        command = "", displayName = "Поиск", kind = "yamusic_car",
        payload = """{"command":"search","text":"{query}"}""",
    )

    private fun rule(confirm: Boolean = false) = RuleEntity(
        id = 7, name = "песня", enabled = true, triggerLogic = "AND",
        triggers = """[{"param":"","chineseName":"","operator":"==","value":"найди песню","displayName":"найди песню","kind":"voice_query"}]""",
        actions = ActionDef.listToJson(listOf(searchAction)),
        confirmBeforeExecute = confirm,
    )

    private fun engine(ruleDao: RuleDao, dispatcher: ActionDispatcher): AutomationEngine {
        val placeRepo = mockk<PlaceRepository> { coEvery { getAllSnapshot() } returns emptyList() }
        val netMon = mockk<NetworkAvailableMonitor> {
            every { lastAvailableAt } returns 0L
            every { probePending } returns false
        }
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        return AutomationEngine(ruleDao, mockk<RuleLogDao>(relaxed = true), dispatcher, placeRepo, netMon, ctx,
            com.bydmate.app.util.AppStrings(ctx))
    }

    private fun dao(r: RuleEntity) = mockk<RuleDao> {
        coEvery { getById(7) } returns r
        coEvery { getEnabled() } returns listOf(r) // a confirmed run checks the rule is still on
        coJustRun { updateLastTriggered(any(), any()) }
    }

    @After fun tearDown() = unmockkObject(ConfirmOverlayManager)

    @Test fun `the spoken query reaches the action`() = runBlocking {
        val dispatcher = mockk<ActionDispatcher> { coEvery { dispatch(any(), any()) } returns DispatchResult(true, null) }
        assertEquals(VoiceFireResult.Fired, engine(dao(rule()), dispatcher).fireVoiceRule(7, diParsData(), "кино"))
        coVerify(timeout = 2000) { dispatcher.dispatch(match { it.payload!!.contains("\"text\":\"кино\"") }, any()) }
    }

    @Test fun `without a query the example stands in for the voice`() = runBlocking {
        val dispatcher = mockk<ActionDispatcher> { coEvery { dispatch(any(), any()) } returns DispatchResult(true, null) }
        engine(dao(rule()), dispatcher).fireVoiceRule(7, diParsData())
        coVerify(timeout = 2000) { dispatcher.dispatch(match { it.payload!!.contains("\"text\":\"Группа крови\"") }, any()) }
    }

    @Test fun `without a query a rule with no voice-query trigger keeps the action as stored`() = runBlocking {
        val dispatcher = mockk<ActionDispatcher> { coEvery { dispatch(any(), any()) } returns DispatchResult(true, null) }
        val plain = rule().copy(triggers = """[{"param":"","chineseName":"","operator":"==","value":"песня","displayName":"песня","kind":"voice"}]""")
        engine(dao(plain), dispatcher).fireVoiceRule(7, diParsData())
        coVerify(timeout = 2000) { dispatcher.dispatch(match { it.payload!!.contains("{query}") }, any()) }
    }

    @Test fun `a confirmed run gets the substituted actions`() = runBlocking {
        mockkObject(ConfirmOverlayManager)
        val onConfirm = slot<() -> Unit>()
        every { ConfirmOverlayManager.show(any(), any(), any(), capture(onConfirm), any(), any()) } returns true
        val dispatcher = mockk<ActionDispatcher> { coEvery { dispatch(any(), any()) } returns DispatchResult(true, null) }
        val r = rule(confirm = true)
        assertEquals(VoiceFireResult.Confirming, engine(dao(r), dispatcher).fireVoiceRule(7, diParsData(), "кино"))
        onConfirm.captured.invoke()
        coVerify(timeout = 2000) { dispatcher.dispatch(match { it.payload!!.contains("\"text\":\"кино\"") }, any()) }
    }
}
