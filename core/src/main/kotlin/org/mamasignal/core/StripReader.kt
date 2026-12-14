package org.mamasignal.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Suggests a urine protein result from a photo of the test pad. The health worker always confirms it.
 *
 * Protein pads change from yellow (negative) through yellow-green to green and blue-green as protein rises.
 * The reference hues below are SAMPLE values. Each strip brand has its own colour chart, so before field use
 * photograph that brand's chart under typical light and replace [DEFAULT_CHART].
 */
object StripReader {

    data class ChartEntry(val protein: Protein, val hueDegrees: Double)

    val DEFAULT_CHART = listOf(
        ChartEntry(Protein.NEGATIVE, 58.0),
        ChartEntry(Protein.TRACE, 69.0),
        ChartEntry(Protein.ONE_PLUS, 85.0),
        ChartEntry(Protein.TWO_PLUS, 115.0),
        ChartEntry(Protein.THREE_PLUS, 155.0),
    )

    enum class Problem { TOO_DARK, GLARE_OR_WASHED_OUT, NOT_A_PAD_COLOUR }

    data class Result(
        val suggestion: Protein?,
        /** 0 to 1: how close the colour is to the chosen chart colour compared with its neighbours. */
        val confidence: Double,
        val hueDegrees: Double,
        val problem: Problem?,
        val averageRgb: Triple<Int, Int, Int>,
    )

    /** [argb] holds pixels as 0xAARRGGBB, row by row, [width] x [height]. Only the central [fraction] square is read. */
    fun read(argb: IntArray, width: Int, height: Int, fraction: Double = 0.3, chart: List<ChartEntry> = DEFAULT_CHART): Result {
        val (r, g, b) = averageCentre(argb, width, height, fraction)
        return classify(r, g, b, chart)
    }

    fun averageCentre(argb: IntArray, width: Int, height: Int, fraction: Double): Triple<Int, Int, Int> {
        require(argb.size >= width * height && width > 0 && height > 0)
        val side = (min(width, height) * fraction).toInt().coerceAtLeast(1)
        val x0 = (width - side) / 2
        val y0 = (height - side) / 2
        var r = 0L; var g = 0L; var b = 0L; var n = 0L
        for (y in y0 until y0 + side) for (x in x0 until x0 + side) {
            val p = argb[y * width + x]
            r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF; n++
        }
        return Triple((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }

    fun classify(r: Int, g: Int, b: Int, chart: List<ChartEntry> = DEFAULT_CHART): Result {
        val (h, s, v) = hsv(r, g, b)
        val rgb = Triple(r, g, b)
        val problem = when {
            v < 0.25 -> Problem.TOO_DARK
            s < 0.18 && v > 0.85 -> Problem.GLARE_OR_WASHED_OUT
            s < 0.18 -> Problem.NOT_A_PAD_COLOUR
            h < chart.first().hueDegrees - 25 || h > chart.last().hueDegrees + 35 -> Problem.NOT_A_PAD_COLOUR
            else -> null
        }
        if (problem != null) return Result(null, 0.0, h, problem, rgb)
        val sorted = chart.sortedBy { abs(it.hueDegrees - h) }
        val best = sorted[0]
        val second = sorted.getOrNull(1)
        val d1 = abs(best.hueDegrees - h)
        val d2 = second?.let { abs(it.hueDegrees - h) } ?: (d1 + 30)
        val confidence = if (d1 + d2 == 0.0) 1.0 else (1 - d1 / (d1 + d2)).coerceIn(0.0, 1.0)
        return Result(best.protein, confidence, h, null, rgb)
    }

    /** Hue in degrees (0 to 360), saturation and value (0 to 1). */
    fun hsv(r: Int, g: Int, b: Int): Triple<Double, Double, Double> {
        val rf = r / 255.0; val gf = g / 255.0; val bf = b / 255.0
        val mx = max(rf, max(gf, bf)); val mn = min(rf, min(gf, bf)); val d = mx - mn
        val h = when {
            d == 0.0 -> 0.0
            mx == rf -> 60 * (((gf - bf) / d) % 6)
            mx == gf -> 60 * ((bf - rf) / d + 2)
            else -> 60 * ((rf - gf) / d + 4)
        }.let { (it + 360) % 360 }
        return Triple(h, if (mx == 0.0) 0.0 else d / mx, mx)
    }
}

/**
 * Lockout after repeated wrong PINs: 5 free attempts, then 5 minutes, doubling with each further failure up to 1 hour.
 */
object PinLockout {
    const val FREE_ATTEMPTS = 5
    const val FIRST_LOCK_MS = 5 * 60 * 1000L
    const val MAX_LOCK_MS = 60 * 60 * 1000L

    data class State(val failures: Int = 0, val lockedUntil: Long = 0)

    fun isLocked(s: State, now: Long) = now < s.lockedUntil
    fun remainingMs(s: State, now: Long) = (s.lockedUntil - now).coerceAtLeast(0)

    fun onFailure(s: State, now: Long): State {
        val failures = s.failures + 1
        if (failures < FREE_ATTEMPTS) return State(failures, 0)
        val extra = failures - FREE_ATTEMPTS
        val lock = (FIRST_LOCK_MS shl extra.coerceAtMost(4)).coerceAtMost(MAX_LOCK_MS)
        return State(failures, now + lock)
    }

    fun onSuccess(): State = State()
}
