package com.mxw01.stpage.bluetooth.raw

import java.io.OutputStream

/**
 * A2DP RTP paket builder (RFC 3550 + A2DP SBC payload format).
 *
 * A2DP media transport üzerinden gönderilen her paket şu yapıya sahip:
 *
 *  ┌────────────────────────────────────────────┐
 *  │  RTP Header (12 byte)                      │
 *  │    V=2, P=0, X=0, CC=0, M=0/1, PT=96      │
 *  │    Sequence Number (16 bit, artan)          │
 *  │    Timestamp (32 bit, sample bazlı)         │
 *  │    SSRC (32 bit, sabit random değer)        │
 *  ├────────────────────────────────────────────┤
 *  │  SBC Media Payload Header (1 byte)          │
 *  │    FragmentFlag(1) | StartFlag(1) |         │
 *  │    LastFlag(1) | NumFrames(5)               │
 *  ├────────────────────────────────────────────┤
 *  │  SBC Frames (N adet, art arda)              │
 *  └────────────────────────────────────────────┘
 *
 * Referans: Bluetooth A2DP Spec 1.3 — Section 12.9 (SBC Media Payload Format)
 */
class RtpSbcPacketBuilder(private val ssrc: Int = generateSsrc()) {

    private var sequenceNumber: Int = (Math.random() * 65536).toInt() and 0xFFFF
    private var timestamp: Long = (Math.random() * Long.MAX_VALUE).toLong() and 0xFFFFFFFFL

    companion object {
        const val RTP_PAYLOAD_TYPE = 96    // Dynamic PT (A2DP standard)
        const val RTP_VERSION = 2
        const val MAX_FRAMES_PER_PACKET = 15  // SBC payload header: 5 bit, max 31 ama tipik 15

        private fun generateSsrc(): Int = (Math.random() * Int.MAX_VALUE).toInt()
    }

    /**
     * Bir veya birden fazla SBC frame'i RTP paketine sarar ve [output]'a yazar.
     *
     * @param sbcFrames     SBC frame'leri listesi
     * @param samplesPerFrame  Her frame'deki PCM örnek sayısı (timestamp artışı için)
     * @param isLastPacket  Son paket ise RTP Marker bit set edilir
     */
    fun writePacket(
        output: OutputStream,
        sbcFrames: List<ByteArray>,
        samplesPerFrame: Int,
        isLastPacket: Boolean = false
    ) {
        require(sbcFrames.isNotEmpty()) { "At least one SBC frame required" }
        require(sbcFrames.size <= 15) { "Max 15 frames per RTP packet" }

        val totalPayloadSize = sbcFrames.sumOf { it.size }
        val packet = ByteArray(12 + 1 + totalPayloadSize)
        var pos = 0

        // ── RTP Header (12 byte) ──────────────────────────────────────────────

        // Byte 0: V(2) | P(1) | X(1) | CC(4)
        packet[pos++] = ((RTP_VERSION shl 6) or 0x00).toByte()

        // Byte 1: M(1) | PT(7)
        val marker = if (isLastPacket) 0x80 else 0x00
        packet[pos++] = (marker or RTP_PAYLOAD_TYPE).toByte()

        // Byte 2-3: Sequence Number (big-endian)
        packet[pos++] = ((sequenceNumber shr 8) and 0xFF).toByte()
        packet[pos++] = (sequenceNumber and 0xFF).toByte()
        sequenceNumber = (sequenceNumber + 1) and 0xFFFF

        // Byte 4-7: Timestamp (big-endian)
        val ts = timestamp and 0xFFFFFFFFL
        packet[pos++] = ((ts shr 24) and 0xFF).toByte()
        packet[pos++] = ((ts shr 16) and 0xFF).toByte()
        packet[pos++] = ((ts shr  8) and 0xFF).toByte()
        packet[pos++] = (ts and 0xFF).toByte()
        timestamp += samplesPerFrame.toLong() * sbcFrames.size

        // Byte 8-11: SSRC (big-endian)
        packet[pos++] = ((ssrc shr 24) and 0xFF).toByte()
        packet[pos++] = ((ssrc shr 16) and 0xFF).toByte()
        packet[pos++] = ((ssrc shr  8) and 0xFF).toByte()
        packet[pos++] = (ssrc and 0xFF).toByte()

        // ── SBC Media Payload Header (1 byte) ─────────────────────────────────
        // F(1)=0 | S(1)=0 | L(1)=0 | NumFrames(5)
        // (Fragmentation desteklenmediği için F/S/L hep 0)
        packet[pos++] = (sbcFrames.size and 0x1F).toByte()

        // ── SBC Frames ────────────────────────────────────────────────────────
        for (frame in sbcFrames) {
            System.arraycopy(frame, 0, packet, pos, frame.size)
            pos += frame.size
        }

        output.write(packet, 0, pos)
        output.flush()
    }

    /**
     * Büyük SBC frame listesini MTU'ya göre otomatik bölerek gönderir.
     * Tipik BT MTU: ~895 byte → ~5-7 SBC frame per packet
     *
     * @param allFrames  Gönderilebilecek tüm SBC frame'leri
     * @param mtu        Bluetooth L2CAP MTU (default: 895)
     */
    fun writeFramesBatched(
        output: OutputStream,
        allFrames: List<ByteArray>,
        samplesPerFrame: Int,
        mtu: Int = 895
    ) {
        if (allFrames.isEmpty()) return

        val singleFrameSize = allFrames.first().size
        // RTP header (12) + SBC payload header (1) + N frames
        val framesPerPacket = minOf(
            MAX_FRAMES_PER_PACKET,
            (mtu - 13) / singleFrameSize
        ).coerceAtLeast(1)

        val chunks = allFrames.chunked(framesPerPacket)
        chunks.forEachIndexed { idx, chunk ->
            writePacket(
                output = output,
                sbcFrames = chunk,
                samplesPerFrame = samplesPerFrame,
                isLastPacket = (idx == chunks.lastIndex)
            )
        }
    }
}
