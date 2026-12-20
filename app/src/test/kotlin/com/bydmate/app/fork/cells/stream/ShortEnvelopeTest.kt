package com.bydmate.app.fork.cells.stream

import com.bydmate.app.fork.fidscan.RawRecord
import com.bydmate.app.fork.fidscan.parseEnvelope
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import com.bydmate.app.helper.cells.CellStreamAssembler as AuthorAssembler

/** DiLink 3/4 (Han EV 2022, DiLink 4, Android 10) sends 14-byte GB buffers: no counter, BMS pages on channel 0. */
class ShortEnvelopeTest {
    private fun hanLines(): List<String> =
        ShortEnvelopeTest::class.java.getResourceAsStream("/fork/cells/gb-short-dilink4-20261220.txt")!!
            .bufferedReader().readLines().filter { it.isNotBlank() }

    @Test fun `short BMS frame becomes the 18-byte layout on channel 2`() {
        val out = normalizeGbFrame(hex("0000043D00001EFF0CFF0CFF0CC0"))
        assertArrayEquals(hex("0000043D0002000000001EFF0CFF0CFF0CC0"), out)
    }

    @Test fun `long frames are untouched and non-BMS short frames keep their channel`() {
        val leopard = hex("0000043D000200045D6D37CE0CCE0CCE0C46")
        assertSame(leopard, normalizeGbFrame(leopard))
        assertEquals(0, normalizeGbFrame(hex("0000012D0000A02800220C316F69"))[5].toInt())
        assertEquals(18, normalizeGbFrame(hex("0000012D0000A02800220C316F69")).size)
    }

    @Test fun `envelope length goes by buffer size`() {
        assertEquals(GB_SHORT_ENVELOPE_BYTES, gbEnvelopeBytes(14))
        assertEquals(GB_ENVELOPE_BYTES, gbEnvelopeBytes(18))
        assertEquals(GB_ENVELOPE_BYTES, gbEnvelopeBytes(74))
    }

    @Test fun `real Han pass decodes to 178 cells and 12 probes`() {
        val clock = FakeClock()
        val a = CellStreamAssembler(clock)
        hanLines().forEach { feedLine(a, clock, it) }
        val r = readingOf(a.snapshot(true, 0, 0L)) as CellReading.Complete
        assertEquals(178, r.cellsMv.size); assertEquals(3325, r.cellsMv.min()); assertEquals(3329, r.cellsMv.max())
        assertEquals(592, r.cellsMv.sum() / 1000)
        assertEquals(12, r.probesC.size); assertEquals(16, r.probesC.min()); assertEquals(17, r.probesC.max())
    }

    @Test fun `author assembler reads the normalized Han frames`() {
        val author = AuthorAssembler { 1_000L }
        val frames = hanLines().map { hex(it.trim().split(" ")[4]) }
        assertFalse(author.onFrame(frames.first { it[3].toInt() == 0x3D }))
        frames.forEach { author.onFrame(normalizeGbFrame(it)) }
        val s = author.snapshot()
        assertEquals(178, s.cellsMv.size); assertTrue(s.cellsMv.all { it in 3325..3329 })
        assertEquals(12, s.tempsC.size); assertTrue(s.tempsC.all { it in 16..17 })
    }

    @Test fun `raw recorder reads the short envelope`() {
        assertEquals(RawRecord(0x43D, 0, 0, 8, 6), parseEnvelope(GB_STREAM_FID, hex("0000043D00001EFF0CFF0CFF0CC0")))
    }
}
