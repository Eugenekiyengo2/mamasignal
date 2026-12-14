package org.mamasignal.core

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Decodes the standard Bluetooth "Blood Pressure Measurement" characteristic (0x2A35)
 * from the Blood Pressure service (0x1810), as defined in the Bluetooth Blood Pressure Profile.
 *
 * Layout: flags (1 byte), systolic, diastolic, mean arterial pressure (SFLOAT each), then optional
 * timestamp (7 bytes), pulse rate (SFLOAT), user ID (1 byte) and measurement status (2 bytes).
 */
object BloodPressureParser {

    const val SERVICE_UUID = "00001810-0000-1000-8000-00805f9b34fb"
    const val MEASUREMENT_UUID = "00002a35-0000-1000-8000-00805f9b34fb"
    const val CCCD_UUID = "00002902-0000-1000-8000-00805f9b34fb"

    private const val KPA_TO_MMHG = 7.50062

    data class Measurement(
        val systolic: Int,
        val diastolic: Int,
        val meanArterial: Int?,
        val pulse: Int?,
        val irregularPulse: Boolean,
        val bodyMovement: Boolean,
    )

    fun parse(bytes: ByteArray): Measurement? {
        if (bytes.size < 7) return null
        val flags = bytes[0].toInt() and 0xFF
        val kpa = flags and 0x01 != 0
        val hasTime = flags and 0x02 != 0
        val hasPulse = flags and 0x04 != 0
        val hasUser = flags and 0x08 != 0
        val hasStatus = flags and 0x10 != 0

        fun mmHg(v: Double?) = v?.let { if (kpa) it * KPA_TO_MMHG else it }?.roundToInt()

        val sys = mmHg(sfloat(bytes, 1)) ?: return null
        val dia = mmHg(sfloat(bytes, 3)) ?: return null
        val map = mmHg(sfloat(bytes, 5))
        var i = 7
        if (hasTime) i += 7
        var pulse: Int? = null
        if (hasPulse) {
            if (bytes.size < i + 2) return null
            pulse = sfloat(bytes, i)?.roundToInt(); i += 2
        }
        if (hasUser) i += 1
        var irregular = false
        var movement = false
        if (hasStatus && bytes.size >= i + 2) {
            val status = (bytes[i].toInt() and 0xFF) or ((bytes[i + 1].toInt() and 0xFF) shl 8)
            movement = status and 0x01 != 0
            irregular = status and 0x04 != 0
        }
        if (sys <= dia || sys !in 50..300 || dia !in 20..200) return null
        return Measurement(sys, dia, map, pulse, irregular, movement)
    }

    /** IEEE-11073 16-bit SFLOAT, little-endian. Returns null for NaN, NRes and infinity. */
    fun sfloat(bytes: ByteArray, offset: Int): Double? {
        val raw = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
        if (raw in setOf(0x07FF, 0x0800, 0x07FE, 0x0802, 0x0801)) return null
        var mantissa = raw and 0x0FFF
        var exponent = raw shr 12
        if (mantissa >= 0x0800) mantissa -= 0x1000
        if (exponent >= 0x08) exponent -= 0x10
        return mantissa * 10.0.pow(exponent)
    }

    /** Builds a measurement packet. Used by tests and by the demo cuff in debug builds. */
    fun encode(systolic: Int, diastolic: Int, map: Int, pulse: Int? = null): ByteArray {
        fun sf(v: Int) = listOf((v and 0xFF).toByte(), ((v shr 8) and 0x0F).toByte())
        val flags = if (pulse != null) 0x04 else 0x00
        val out = mutableListOf(flags.toByte())
        out += sf(systolic); out += sf(diastolic); out += sf(map)
        if (pulse != null) out += sf(pulse)
        return out.toByteArray()
    }
}
