package com.bydmate.app.fork.look

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class LookSnapshotsTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private fun p(name: String) = ctx.getSharedPreferences(name, Context.MODE_PRIVATE)

    @Test fun `restore brings every value back with its type and drops keys added later`() {
        p("bydmate_skin").edit().putString("skin", "cockpit").putInt("depth", 2).putBoolean("edges", true).commit()
        p("bydmate_home").edit().putFloat("scale", 1.25f).putLong("ts", 5L).putStringSet("pills", setOf("a", "b")).commit()
        p("bydmate_bricks").edit().putString("layout", "[1,2]").commit()
        val snap = LookSnapshots.save(ctx, "Мой вид", now = 100L)

        p("bydmate_skin").edit().putString("skin", "graphite").putInt("new", 1).commit()
        p("bydmate_bricks").edit().clear().commit()
        assert(LookSnapshots.restore(ctx, snap.id))

        assertEquals("cockpit", p("bydmate_skin").getString("skin", null))
        assertEquals(2, p("bydmate_skin").getInt("depth", 0))
        assertEquals(true, p("bydmate_skin").getBoolean("edges", false))
        assertFalse(p("bydmate_skin").contains("new"))
        assertEquals(1.25f, p("bydmate_home").getFloat("scale", 0f))
        assertEquals(5L, p("bydmate_home").getLong("ts", 0L))
        assertEquals(setOf("a", "b"), p("bydmate_home").getStringSet("pills", null))
        assertEquals("[1,2]", p("bydmate_bricks").getString("layout", null))
    }

    @Test fun `newest first, at most MAX, delete and unknown id`() {
        repeat(LookSnapshots.MAX + 2) { LookSnapshots.save(ctx, "s$it", now = it.toLong()) }
        val list = LookSnapshots.list(ctx)
        assertEquals(LookSnapshots.MAX, list.size)
        assertEquals("s${LookSnapshots.MAX + 1}", list.first().name)
        LookSnapshots.delete(ctx, list.first().id)
        assertNull(LookSnapshots.list(ctx).firstOrNull { it.name == "s${LookSnapshots.MAX + 1}" })
        assertFalse(LookSnapshots.restore(ctx, -1L))
    }

    @Test fun `garbage in the store reads as no snapshots`() {
        assertEquals(emptyList<LookSnapshot>(), LookSnapshots.decode("not json"))
    }
}
