package com.bydmate.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * fork: «Мой автомобиль» opens the Settings list (owner, 2026-12-11: as before 5.0.0); the fork's other sections sit
 * right after the author's «Авто и тарифы».
 */
class SettingsSectionOrderTest {
    @Test
    fun myCarComesFirst() {
        assertEquals("MY_CAR", SettingsSection.entries.first().name)
    }

    @Test
    fun theOtherForkSectionsFollowCarAndTariffs() {
        val names = SettingsSection.entries.map { it.name }
        val at = names.indexOf("CAR_TARIFFS")
        assertEquals(listOf("LEDGER", "ALERTS"), names.subList(at + 1, at + 3))
    }
}
