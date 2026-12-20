package com.bydmate.app.fork.cells.stream

const val GB_DEVICE = 1039
val GB_STREAM_FID: Int = 0x9900001F.toInt()
const val MAX_CELL_PAGES = 100
const val MAX_PROBE_PAGES = 16
const val FRESH_MS = 10_000L
const val NO_VALUE = -1
const val NO_TEMP = Int.MIN_VALUE

/** DiLink 5 (Leopard) envelope: CAN id 4 bytes BE, sub, channel, 4 counter bytes; 18 or 74 bytes with the payload. */
const val GB_ENVELOPE_BYTES = 10

/** DiLink 3/4 (Han EV, Android 10) envelope: CAN id 4 bytes BE, sub, channel, no counter; BMS pages on channel 0. */
const val GB_SHORT_ENVELOPE_BYTES = 6
private const val SHORT_FRAME_BYTES = GB_SHORT_ENVELOPE_BYTES + 8
private const val BMS_CAN_FIRST = 0x438
private const val BMS_CAN_LAST = 0x44F
private const val BMS_CHANNEL = 2

/** Envelope length of a stream buffer of [size] bytes: only a 14-byte buffer is the short DiLink 3/4 one. */
fun gbEnvelopeBytes(size: Int): Int = if (size == SHORT_FRAME_BYTES) GB_SHORT_ENVELOPE_BYTES else GB_ENVELOPE_BYTES

/**
 * A short DiLink 3/4 buffer in the DiLink 5 layout (zero counter, BMS frames on channel 2), so the
 * Leopard decoders read it as is; any other buffer comes back untouched.
 */
fun normalizeGbFrame(b: ByteArray): ByteArray {
    if (b.size != SHORT_FRAME_BYTES) return b
    val out = ByteArray(GB_ENVELOPE_BYTES + b.size - GB_SHORT_ENVELOPE_BYTES)
    b.copyInto(out, 0, 0, GB_SHORT_ENVELOPE_BYTES)
    b.copyInto(out, GB_ENVELOPE_BYTES, GB_SHORT_ENVELOPE_BYTES)
    val can = (u(b[0]) shl 24) or (u(b[1]) shl 16) or (u(b[2]) shl 8) or u(b[3])
    if (can in BMS_CAN_FIRST..BMS_CAN_LAST && out[5].toInt() == 0) out[5] = BMS_CHANNEL.toByte()
    return out
}

/** One GB stream buffer: CAN id (4 bytes BE), sub, channel, 4 counter bytes, then the CAN payload. */
data class GbFrame(val can: Int, val sub: Int, val ch: Int, val payload: ByteArray)

/** Null unless [fid] is the GB stream callback and the buffer holds a full envelope; short buffers normalized first. */
fun parseGbEnvelope(fid: Int, raw: ByteArray): GbFrame? {
    if (fid != GB_STREAM_FID) return null
    val b = normalizeGbFrame(raw)
    if (b.size < GB_ENVELOPE_BYTES) return null
    val can = (u(b[0]) shl 24) or (u(b[1]) shl 16) or (u(b[2]) shl 8) or u(b[3])
    return GbFrame(can, u(b[4]), u(b[5]), b.copyOfRange(GB_ENVELOPE_BYTES, b.size))
}

internal fun u(b: Byte): Int = b.toInt() and 0xFF
