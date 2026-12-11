package com.bydmate.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** fork: the fork's own Settings sections sit right after the author's «Авто и тарифы» (5.0.0 layout). */
class SettingsSectionOrderTest {
    @Test
    fun theForkSectionsFollowCarAndTariffs() {
        val names = SettingsSection.entries.map { it.name }
        val at = names.indexOf("CAR_TARIFFS")
        assertEquals(listOf("MY_CAR", "LEDGER", "ALERTS"), names.subList(at + 1, at + 4))
    }
}
