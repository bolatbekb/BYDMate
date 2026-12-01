package com.bydmate.bricks

/** One reading of the navigator's guidance (Ruling 14); the rules over it arrive with the navigator brick. */
data class NavInfo(val active: Boolean, val code: Int, val distanceM: Int, val street: String, val etaSec: Int, val remainM: Int)
