package com.bydmate.app.ui.home.bricks

import org.junit.Assert.assertEquals
import org.junit.Test

class ButtonsGridTest {
    @Test fun squareArea() = assertEquals(3 to 2, buttonsGrid(5, 3, 3))

    @Test fun oneRowTakesAllWhenWide() = assertEquals(5 to 1, buttonsGrid(5, 6, 1))

    @Test fun oneRowIsLimitedByWidth() = assertEquals(2 to 3, buttonsGrid(5, 2, 1))

    @Test fun wideArea() = assertEquals(4 to 2, buttonsGrid(5, 12, 6))

    @Test fun nothingToShow() = assertEquals(0 to 0, buttonsGrid(0, 4, 2))
}
