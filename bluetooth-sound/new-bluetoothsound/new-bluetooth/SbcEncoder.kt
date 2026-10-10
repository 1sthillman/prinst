package com.mxw01.stpage.bluetooth.raw

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.roundToInt

/**
 * Pure Kotlin SBC (Sub-Band Coding) encoder.
 *
 * Bluetooth A2DP Core Specification v1.3 — Appendix B'den alınan
 * standart PROTO_8_80 filtre katsayılarını kullanır.
 *
 * Desteklenen konfigürasyon (A2DP için en yaygın):
 *   - Sample rate : 44100 Hz veya 48000 Hz
 *   - Channel mode: Joint Stereo veya Mono
 *   - Subbands    : 8
 *   - Blocks      : 16
 *   - Allocation  : Loudness
 *   - Bitpool     : 2–53 (negotiation ile belirlenir)
 *
 * Kullanım:
 *   val encoder = SbcEncoder(SbcConfig(sampleRate = 44100, bitpool = 40))
 *   val pcm = ShortArray(encoder.samplesPerFrame)  // stereo: 2 * blocks * subbands
 *   val frame: ByteArray = encoder.encodeFrame(pcm)
 */
class SbcEncoder(val config: SbcConfig) {

    // ──────────────────────────────────────────────────────────────────────────
    // Bluetooth A2DP Spec Appendix B — PROTO_8_80 filtre katsayıları (80 değer)
    // ──────────────────────────────────────────────────────────────────────────
    private val PROTO_8_80 = doubleArrayOf(
         0.00000000E+00,  1.56575398E-04,  3.43256425E-04,  5.54620202E-04,
         8.23919506E-04,  1.13992507E-03,  1.47640169E-03,  1.78371725E-03,
         2.01182542E-03,  2.10371989E-03,  1.99454554E-03,  1.61656283E-03,
         9.02154502E-04, -1.78805361E-04, -1.64973098E-03, -3.49717454E-03,
        -5.65949473E-03, -8.13265089E-03, -1.08439982E-02, -1.37633866E-02,
        -1.67979096E-02, -1.97963489E-02, -2.26302740E-02, -2.50776604E-02,
        -2.69849485E-02, -2.82023934E-02, -2.85876470E-02, -2.80400372E-02,
        -2.65137865E-02, -2.39937480E-02, -2.05703843E-02, -1.63706481E-02,
        -1.16080233E-02, -6.44354656E-03, -1.01092290E-03,  4.90128272E-03,
         1.01825597E-02,  1.54944517E-02,  2.06702767E-02,  2.56084399E-02,
         3.01634435E-02,  3.41991082E-02,  3.75988655E-02,  4.02598564E-02,
         4.21027304E-02,  4.30784914E-02,  4.31652613E-02,  4.23737470E-02,
         4.07540773E-02,  3.83765698E-02,  3.53295878E-02,  3.17173898E-02,
         2.76483527E-02,  2.32487216E-02,  1.86441011E-02,  1.39571838E-02,
         9.31261455E-03,  4.77753296E-03,  4.16051003E-04, -3.72120747E-03,
        -7.10914439E-03, -9.93607717E-03, -1.21033823E-02, -1.36037564E-02,
        -1.43929655E-02, -1.44573691E-02, -1.38000039E-02, -1.24464522E-02,
        -1.04804327E-02, -8.03853367E-03, -5.27422599E-03, -2.36538265E-03,
         5.48076078E-04,  3.28371960E-03,  5.84991799E-03,  7.93403786E-03
    )

    // ──────────────────────────────────────────────────────────────────────────
    // Loudness offset tablosu (Spec Table 12.7) — 8 subband, 4 frekans
    // Sıra: [sampleRateIdx][subband]
    // ──────────────────────────────────────────────────────────────────────────
    private val LOUDNESS_OFFSET_8 = arrayOf(
        // 16000 Hz
        intArrayOf(-2, 0, 0, 0, 0, 0, 0, 1),
        // 32000 Hz
        intArrayOf(-3, 0, 0, 0, 0, 0, 1, 2),
        // 44100 Hz
        intArrayOf(-4, 0, 0, 0, 0, 0, 1, 2),
        // 48000 Hz
        intArrayOf(-4, 0, 0, 0, 0, 0, 1, 2)
    )

    private val NSUBBANDS = 8
    private val NBLOCKS = 16
    val channels get() = if (config.isMono) 1 else 2
    val samplesPerFrame get() = NBLOCKS * NSUBBANDS * channels

    private val loudnessOffsets: IntArray

    // Analiz filtre history buffer [kanal][80]
    private val analysisState = Array(2) { DoubleArray(80) }

    init {
        val srIdx = when (config.sampleRate) {
            16000 -> 0; 32000 -> 1; 44100 -> 2; else -> 3  // 48000
        }
        loudnessOffsets = LOUDNESS_OFFSET_8[srIdx]
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Public API
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Bir SBC frame encode eder.
     * @param pcm  Interleaved stereo PCM (L,R,L,R,...) veya mono PCM
     *             Boyut: samplesPerFrame
     * @return SBC frame byte dizisi (sync word dahil)
     */
    fun encodeFrame(pcm: ShortArray): ByteArray {
        require(pcm.size >= samplesPerFrame) {
            "PCM size must be >= $samplesPerFrame (was ${pcm.size})"
        }

        // 1) PCM → Sub-band örnekleri
        val sbSamples = Array(channels) { Array(NBLOCKS) { DoubleArray(NSUBBANDS) } }
        for (ch in 0 until channels) {
            for (blk in 0 until NBLOCKS) {
                sbSamples[ch][blk] = analysisFilterBank(pcm, ch, blk)
            }
        }

        // 2) Joint stereo mid/side dönüşümü (stereo modda)
        val joinBits = if (!config.isMono) applyJointStereo(sbSamples) else 0

        // 3) Scale factor hesapla
        val scaleFactor = computeScaleFactors(sbSamples)

        // 4) Bit tahsisi
        val bits = allocateBits(scaleFactor)

        // 5) Frame paketle
        return packFrame(sbSamples, scaleFactor, bits, joinBits)
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 1) Analiz Filtre Bankası
    // ──────────────────────────────────────────────────────────────────────────

    private fun analysisFilterBank(pcm: ShortArray, ch: Int, blk: Int): DoubleArray {
        val state = analysisState[ch]
        val step = channels
        val offset = blk * NSUBBANDS * step + ch

        // History buffer'ı kaydır ve yeni örnekleri ekle
        System.arraycopy(state, 0, state, NSUBBANDS, 80 - NSUBBANDS)
        for (i in 0 until NSUBBANDS) {
            val pcmIdx = offset + (NSUBBANDS - 1 - i) * step
            state[i] = if (pcmIdx < pcm.size) pcm[pcmIdx].toDouble() else 0.0
        }

        // Windowing: y[i] = sum(C[i+j*8] * state[i+j*8]) for j=0..9
        val y = DoubleArray(NSUBBANDS * 10)
        for (i in 0 until NSUBBANDS * 10) {
            y[i] = PROTO_8_80[i] * state[i]
        }

        // DCT — sub-band çıkışları
        val out = DoubleArray(NSUBBANDS)
        for (k in 0 until NSUBBANDS) {
            var sum = 0.0
            for (i in 0 until 10) {
                var t = 0.0
                for (j in 0 until NSUBBANDS) {
                    t += y[j + i * NSUBBANDS]
                }
                sum += t * Math.cos((2 * k + 1) * (i * NSUBBANDS - 4.0) * Math.PI / (2.0 * NSUBBANDS))
            }
            out[k] = sum
        }
        return out
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 2) Joint Stereo
    // ──────────────────────────────────────────────────────────────────────────

    private fun applyJointStereo(sb: Array<Array<DoubleArray>>): Int {
        var joinBits = 0
        for (k in 0 until NSUBBANDS - 1) {
            // Mid-side faydalı mı hesapla
            var lPow = 0.0; var rPow = 0.0; var mPow = 0.0; var sPow = 0.0
            for (blk in 0 until NBLOCKS) {
                val l = sb[0][blk][k]; val r = sb[1][blk][k]
                lPow += l * l; rPow += r * r
                mPow += (l + r) * (l + r); sPow += (l - r) * (l - r)
            }
            // Mid-side daha iyi bit kullanımı sağlıyorsa uygula
            if ((lPow + rPow) > (mPow + sPow) / 4.0 + 1e-10) {
                joinBits = joinBits or (1 shl (NSUBBANDS - 1 - k))
                for (blk in 0 until NBLOCKS) {
                    val l = sb[0][blk][k]; val r = sb[1][blk][k]
                    sb[0][blk][k] = (l + r) / 2.0
                    sb[1][blk][k] = (l - r) / 2.0
                }
            }
        }
        return joinBits
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 3) Scale Factor Hesaplama
    // ──────────────────────────────────────────────────────────────────────────

    private fun computeScaleFactors(sb: Array<Array<DoubleArray>>): Array<IntArray> {
        return Array(channels) { ch ->
            IntArray(NSUBBANDS) { k ->
                var maxAbs = 0.0
                for (blk in 0 until NBLOCKS) {
                    val v = abs(sb[ch][blk][k])
                    if (v > maxAbs) maxAbs = v
                }
                if (maxAbs < 1.0) 0
                else maxOf(0, minOf(15, ceil_log2(maxAbs).toInt()))
            }
        }
    }

    private fun ceil_log2(v: Double): Double =
        if (v <= 1.0) 0.0 else floor(log2(v)) + 1.0

    // ──────────────────────────────────────────────────────────────────────────
    // 4) Bit Tahsisi (Loudness)
    // ──────────────────────────────────────────────────────────────────────────

    private fun allocateBits(scaleFactor: Array<IntArray>): Array<IntArray> {
        val bitneed = Array(channels) { IntArray(NSUBBANDS) }
        var bitcount = 0
        var slicecount = 0
        var bitslice = 0

        // Bitneed hesapla — Loudness modu
        for (ch in 0 until channels) {
            for (sb in 0 until NSUBBANDS) {
                bitneed[ch][sb] = if (scaleFactor[ch][sb] == 0) {
                    -5
                } else {
                    scaleFactor[ch][sb] - loudnessOffsets[sb]
                }
            }
        }

        // Max bitneed bul
        var maxBitneed = 0
        for (ch in 0 until channels) {
            for (sb in 0 until NSUBBANDS) {
                if (bitneed[ch][sb] > maxBitneed) maxBitneed = bitneed[ch][sb]
            }
        }

        // Bit slice ile iterasyon
        bitslice = maxBitneed + 1
        do {
            bitslice--
            bitcount += slicecount
            slicecount = 0
            for (ch in 0 until channels) {
                for (sb in 0 until NSUBBANDS) {
                    val bn = bitneed[ch][sb]
                    if (bn >= bitslice + 1 && bn < bitslice + 17) slicecount++
                    else if (bn >= bitslice + 17) slicecount += 16
                }
            }
        } while (bitcount + slicecount < config.bitpool)

        // Kalan bitleri dağıt
        val bits = Array(channels) { IntArray(NSUBBANDS) }
        val remaining = config.bitpool - bitcount
        var assigned = 0
        for (ch in 0 until channels) {
            for (sb in 0 until NSUBBANDS) {
                val bn = bitneed[ch][sb]
                bits[ch][sb] = when {
                    bn < bitslice + 2 -> 0
                    bn - bitslice < 17 -> bn - bitslice
                    else -> 16
                }
            }
        }

        // Kalan bitleri en yüksek bitneed'den başlayarak ver
        var rem = remaining
        outer@ for (ch in 0 until channels) {
            for (sb in 0 until NSUBBANDS) {
                if (rem <= 0) break@outer
                if (bitneed[ch][sb] == bitslice + 1 && bits[ch][sb] == 0) {
                    bits[ch][sb] = 1
                    rem--
                }
            }
        }
        outer@ for (ch in 0 until channels) {
            for (sb in 0 until NSUBBANDS) {
                if (rem <= 0) break@outer
                if (bits[ch][sb] in 1..15) {
                    bits[ch][sb]++
                    rem--
                }
            }
        }

        return bits
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 5) Frame Paketleme
    // ──────────────────────────────────────────────────────────────────────────

    private fun packFrame(
        sb: Array<Array<DoubleArray>>,
        scaleFactor: Array<IntArray>,
        bits: Array<IntArray>,
        joinBits: Int
    ): ByteArray {
        val writer = BitWriter()

        // Sync word
        writer.writeBits(0x9C, 8)

        // Sampling frequency (2 bit)
        val srCode = when (config.sampleRate) {
            16000 -> 0; 32000 -> 1; 44100 -> 2; else -> 3
        }
        writer.writeBits(srCode, 2)

        // Blocks (2 bit): 00=4, 01=8, 10=12, 11=16
        writer.writeBits(3, 2) // 16 blok

        // Channel mode (2 bit): 00=Mono, 01=DualChannel, 10=Stereo, 11=JointStereo
        writer.writeBits(if (config.isMono) 0 else 3, 2)

        // Allocation method (1 bit): 0=Loudness, 1=SNR
        writer.writeBits(0, 1)

        // Subbands (1 bit): 0=4, 1=8
        writer.writeBits(1, 1)

        // Bitpool
        writer.writeBits(config.bitpool, 8)

        // CRC — placeholder (sonra hesaplanacak)
        val crcPos = writer.byteCount
        writer.writeBits(0, 8)

        // Joint stereo bits (sadece joint stereo modda)
        if (!config.isMono) {
            writer.writeBits(joinBits, NSUBBANDS)
        }

        // Scale factors (4 bit each)
        for (ch in 0 until channels) {
            for (sb in 0 until NSUBBANDS) {
                writer.writeBits(scaleFactor[ch][sb], 4)
            }
        }

        // Audio samples (quantized)
        for (blk in 0 until NBLOCKS) {
            for (ch in 0 until channels) {
                for (sb in 0 until NSUBBANDS) {
                    val b = bits[ch][sb]
                    if (b > 0) {
                        val sf = scaleFactor[ch][sb]
                        val levels = (1 shl b) - 1
                        val rawVal = sb[ch][blk][sb]
                        val normalized = rawVal / (1.0 * (1 shl sf))
                        val quantized = ((normalized + 1.0) * levels / 2.0)
                            .roundToInt()
                            .coerceIn(0, levels)
                        writer.writeBits(quantized, b)
                    }
                }
            }
        }

        val frameBytes = writer.toByteArray()

        // CRC hesapla ve yerleştir
        frameBytes[crcPos] = computeCrc(frameBytes, crcPos).toByte()

        return frameBytes
    }

    // ──────────────────────────────────────────────────────────────────────────
    // CRC-8 (polynomial 0x1D — Bluetooth SBC spec)
    // ──────────────────────────────────────────────────────────────────────────

    private fun computeCrc(frame: ByteArray, crcPos: Int): Int {
        var crc = 0x0F
        // Header (4 byte) + scale factors dahil, CRC byte hariç
        val endByte = crcPos + 1 + channels * NSUBBANDS / 2 +
                      (if (!config.isMono) 1 else 0)
        for (i in 0 until endByte) {
            if (i == crcPos) continue
            val b = frame[i].toInt() and 0xFF
            for (bit in 7 downTo 0) {
                val msb = (crc shr 7) and 1
                crc = ((crc shl 1) and 0xFF) or ((b shr bit) and 1)
                if (msb == 1) crc = crc xor 0x1D
            }
        }
        return crc and 0xFF
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Yardımcı: Bit writer
    // ──────────────────────────────────────────────────────────────────────────

    private class BitWriter {
        private val buf = mutableListOf<Byte>()
        private var current = 0
        private var bitsInCurrent = 0
        var byteCount = 0; private set

        fun writeBits(value: Int, numBits: Int) {
            for (i in numBits - 1 downTo 0) {
                val bit = (value shr i) and 1
                current = (current shl 1) or bit
                bitsInCurrent++
                if (bitsInCurrent == 8) {
                    buf.add(current.toByte())
                    byteCount++
                    current = 0
                    bitsInCurrent = 0
                }
            }
        }

        fun toByteArray(): ByteArray {
            val result = buf.toByteArray().copyOf(buf.size + if (bitsInCurrent > 0) 1 else 0)
            if (bitsInCurrent > 0) {
                result[buf.size] = (current shl (8 - bitsInCurrent)).toByte()
            }
            return result
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// SBC Konfigürasyon
// ──────────────────────────────────────────────────────────────────────────────

data class SbcConfig(
    val sampleRate: Int = 44100,
    val isMono: Boolean = false,
    val bitpool: Int = 40          // Çoğu hoparlörde güvenli değer: 35-53
) {
    companion object {
        /** Yüksek kalite stereo (44.1kHz, ~328 kbps) */
        val HIGH_QUALITY = SbcConfig(sampleRate = 44100, isMono = false, bitpool = 53)

        /** Orta kalite stereo (44.1kHz, ~237 kbps) */
        val MEDIUM_QUALITY = SbcConfig(sampleRate = 44100, isMono = false, bitpool = 40)

        /** Düşük gecikme (48kHz, ~220 kbps) */
        val LOW_LATENCY = SbcConfig(sampleRate = 48000, isMono = false, bitpool = 35)
    }
}
