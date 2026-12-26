package com.bydmate.app.fork.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// fork: voice query — minimum app versions
class AppVersionTest {
    @Test fun `equal and newer pass`() {
        assertTrue(isVersionAtLeast("0.3.8", "0.3.8"))
        assertTrue(isVersionAtLeast("0.3.10", "0.3.8"))
        assertTrue(isVersionAtLeast("1.0", "0.3.8"))
        assertTrue(isVersionAtLeast("1.1.50", "1.1.50"))
        assertTrue(isVersionAtLeast("1.2", "1.1.50"))
        assertTrue(isVersionAtLeast("0.3.8.1", "0.3.8"))
    }

    @Test fun `older fails`() {
        assertFalse(isVersionAtLeast("0.3.4", "0.3.8"))
        assertFalse(isVersionAtLeast("0.3", "0.3.8"))
        assertFalse(isVersionAtLeast("1.1.9", "1.1.50"))
    }

    @Test fun `suffixes are ignored`() {
        assertTrue(isVersionAtLeast("0.3.8-nightly", "0.3.8"))
        assertTrue(isVersionAtLeast(" v1.1.50 (build 7)", "1.1.50"))
        assertFalse(isVersionAtLeast("0.3.7-beta2", "0.3.8"))
    }

    @Test fun `null and garbage fail`() {
        assertFalse(isVersionAtLeast(null, "0.3.8"))
        assertFalse(isVersionAtLeast("", "0.3.8"))
        assertFalse(isVersionAtLeast("abc", "0.3.8"))
        assertFalse(isVersionAtLeast("99999999999999999999.1", "0.3.8"))
    }

    @Test fun `minimum constants`() {
        assertEquals("0.3.8", STREAMTUBE_MIN_VERSION)
        assertEquals("1.1.50", YAMUSIC_CAR_MIN_SEARCH_VERSION)
    }

    @Test fun `outdated only when installed and older`() {
        assertEquals("0.3.4", outdatedVersion("0.3.4", "0.3.8"))
        assertEquals(null, outdatedVersion("0.3.8", "0.3.8"))
        assertEquals(null, outdatedVersion(null, "0.3.8"))
    }
}
