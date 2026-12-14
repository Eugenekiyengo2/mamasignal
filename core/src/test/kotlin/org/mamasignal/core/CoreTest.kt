package org.mamasignal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val DAY = Schedule.DAY_MS

private fun r(
    day: Int, ga: Int?, sys: Int, dia: Int,
    protein: Protein = Protein.NEGATIVE,
    symptoms: Set<Symptom> = emptySet(),
    postpartum: Boolean = false,
) = Reading(day * DAY, ga, sys, dia, protein, symptoms, postpartum, ReadingSource.BLUETOOTH)

class AlertEngineTest {

    private fun codes(a: Assessment) = a.reasons.map { it.code }

    @Test fun normalReadingIsGreen() {
        val a = AlertEngine.assess(emptyList(), r(0, 24, 118, 76))
        assertEquals(AlertLevel.GREEN, a.level)
        assertTrue(a.reasons.isEmpty())
    }

    @Test fun severeHypertensionIsRed() {
        assertEquals(AlertLevel.RED, AlertEngine.assess(emptyList(), r(0, 30, 162, 98)).level)
        assertEquals(AlertLevel.RED, AlertEngine.assess(emptyList(), r(0, 30, 150, 110)).level)
    }

    @Test fun hypertensionAloneIsYellow() {
        val a = AlertEngine.assess(emptyList(), r(0, 30, 142, 88))
        assertEquals(AlertLevel.YELLOW, a.level)
        assertEquals(listOf(ReasonCode.HYPERTENSION), codes(a))
    }

    @Test fun hypertensionBefore20WeeksIsFlaggedAsPossiblyChronic() {
        val a = AlertEngine.assess(emptyList(), r(0, 14, 144, 92))
        assertEquals(AlertLevel.YELLOW, a.level)
        assertEquals(listOf(ReasonCode.HYPERTENSION_BEFORE_20_WEEKS), codes(a))
    }

    @Test fun hypertensionWithProteinIsRed() {
        val a = AlertEngine.assess(emptyList(), r(0, 31, 146, 95, Protein.ONE_PLUS))
        assertEquals(AlertLevel.RED, a.level)
        assertEquals(ReasonCode.HYPERTENSION_WITH_PROTEIN, a.reasons.first().code)
    }

    @Test fun traceProteinDoesNotCount() {
        assertEquals(AlertLevel.YELLOW, AlertEngine.assess(emptyList(), r(0, 31, 146, 95, Protein.TRACE)).level)
        assertEquals(AlertLevel.GREEN, AlertEngine.assess(emptyList(), r(0, 31, 120, 80, Protein.TRACE)).level)
    }

    @Test fun hypertensionWithDangerSignIsRedAndListsTheSign() {
        val a = AlertEngine.assess(emptyList(), r(0, 31, 146, 95, symptoms = setOf(Symptom.SEVERE_HEADACHE)))
        assertEquals(AlertLevel.RED, a.level)
        assertTrue(ReasonCode.HYPERTENSION_WITH_DANGER_SIGN in codes(a))
        assertTrue(ReasonCode.DANGER_SIGN in codes(a))
    }

    @Test fun dangerSignWithNormalPressureIsYellow() {
        val a = AlertEngine.assess(emptyList(), r(0, 31, 118, 76, symptoms = setOf(Symptom.BLURRED_VISION)))
        assertEquals(AlertLevel.YELLOW, a.level)
    }

    @Test fun fitIsAlwaysRed() {
        val a = AlertEngine.assess(emptyList(), r(0, 31, 118, 76, symptoms = setOf(Symptom.FIT_OR_CONVULSION)))
        assertEquals(AlertLevel.RED, a.level)
        assertEquals(ReasonCode.FIT_REPORTED, a.reasons.first().code)
    }

    @Test fun riseAboveBaselineIsYellowEvenBelow140() {
        val history = listOf(r(0, 12, 104, 66), r(28, 16, 110, 70))
        val a = AlertEngine.assess(history, r(84, 28, 134, 80))
        assertEquals(AlertLevel.YELLOW, a.level)
        assertEquals(listOf(ReasonCode.RISE_ABOVE_BASELINE), codes(a))
    }

    @Test fun aishaSteadyRiseIsYellow() {
        // The concept paper's example: 110/70 baseline, readings creeping up, still under 140/90.
        val history = listOf(r(0, 12, 110, 70), r(28, 16, 112, 72), r(56, 20, 114, 72), r(84, 24, 118, 76))
        val a = AlertEngine.assess(history, r(112, 28, 132, 84))
        assertEquals(AlertLevel.YELLOW, a.level)
        assertEquals(listOf(ReasonCode.STEADY_RISE), codes(a))
    }

    @Test fun smallWobbleIsGreen() {
        val history = listOf(r(0, 12, 110, 70), r(28, 16, 114, 72))
        assertEquals(AlertLevel.GREEN, AlertEngine.assess(history, r(56, 20, 116, 74)).level)
    }

    @Test fun postpartumReadingsIgnorePregnancyBaseline() {
        val history = listOf(r(0, 12, 100, 60))
        val a = AlertEngine.assess(history, r(200, null, 135, 85, postpartum = true))
        assertEquals(AlertLevel.GREEN, a.level)
        assertEquals(AlertLevel.RED, AlertEngine.assess(history, r(200, null, 165, 100, postpartum = true)).level)
    }

    @Test fun baselinePrefersFirstReadingBefore20Weeks() {
        val readings = listOf(r(0, 22, 120, 80), r(10, 24, 118, 78))
        assertEquals(120, AlertEngine.baseline(readings)!!.systolic)
        val withEarly = listOf(r(0, 10, 104, 64), r(10, 22, 120, 80))
        assertEquals(104, AlertEngine.baseline(withEarly)!!.systolic)
    }
}

class ScreeningTest {
    @Test fun oneHighFactorIsHighRisk() {
        assertTrue(RiskScreening.screen(setOf(RiskFactor.CHRONIC_HYPERTENSION), 30).highRisk)
    }

    @Test fun teenFirstPregnancyIsHighRisk() {
        val s = RiskScreening.screen(setOf(RiskFactor.FIRST_PREGNANCY), 19)
        assertTrue(s.highRisk)
        assertTrue(RiskFactor.TEENAGER in s.factors)
        assertTrue(s.recommendPreventionReferral)
    }

    @Test fun oneModerateFactorIsStandardRisk() {
        assertFalse(RiskScreening.screen(setOf(RiskFactor.FIRST_PREGNANCY), 25).highRisk)
    }

    @Test fun ageFactorsComeFromAgeNotTicks() {
        val s = RiskScreening.screen(setOf(RiskFactor.TEENAGER), 30)
        assertFalse(RiskFactor.TEENAGER in s.factors)
        assertTrue(RiskFactor.AGE_40_OR_OVER in RiskScreening.screen(emptySet(), 41).factors)
    }
}

class ScheduleTest {
    @Test fun intervals() {
        val last = r(10, 24, 118, 76)
        assertEquals(10 * DAY + 28 * DAY, Schedule.nextDue(last, AlertLevel.GREEN, false, null, emptyList(), 0))
        assertEquals(10 * DAY + 14 * DAY, Schedule.nextDue(last, AlertLevel.GREEN, true, null, emptyList(), 0))
        assertEquals(10 * DAY + 7 * DAY, Schedule.nextDue(last, AlertLevel.YELLOW, false, null, emptyList(), 0))
        val early = r(10, 16, 118, 76)
        assertEquals(10 * DAY + 28 * DAY, Schedule.nextDue(early, AlertLevel.GREEN, true, null, emptyList(), 0))
    }

    @Test fun newMotherIsDueNow() {
        assertEquals(500L, Schedule.nextDue(null, null, false, null, emptyList(), 500L))
    }

    @Test fun postpartumChecks() {
        val delivered = 100 * DAY
        assertEquals(delivered + 3 * DAY, Schedule.nextDue(null, null, false, delivered, emptyList(), 0))
        val doneDay3 = listOf(delivered + 3 * DAY + 3_600_000)
        assertEquals(delivered + 7 * DAY, Schedule.nextDue(null, null, false, delivered, doneDay3, 0))
        val all = Schedule.POSTPARTUM_CHECK_DAYS.map { delivered + it * DAY }
        assertNull(Schedule.nextDue(null, null, false, delivered, all, 0))
    }

    @Test fun overdueAfterOneDayGrace() {
        assertFalse(Schedule.isOverdue(10 * DAY, 10 * DAY + DAY))
        assertTrue(Schedule.isOverdue(10 * DAY, 10 * DAY + DAY + 1))
        assertFalse(Schedule.isOverdue(null, 0))
    }
}

class ReferralTest {
    @Test fun onlyReadyFacilitiesNearestFirst() {
        val list = listOf(
            Facility("a", "Far ready", 30.0, true, true, true),
            Facility("b", "Near not ready", 2.0, false, true, true),
            Facility("c", "Near ready", 6.0, true, true, true),
        )
        assertEquals(listOf("c", "a"), Referrals.eligibleFacilities(list).map { it.id })
    }

    @Test fun smsFitsTwoMessagesAndHasKeyFacts() {
        val reading = r(0, 31, 146, 95, Protein.ONE_PLUS, setOf(Symptom.SEVERE_HEADACHE))
        val sms = Referrals.redAlertSms("Aisha", 'N', 19, 31, false, reading, "Joyce", "0700000000")
        assertTrue("146/95" in sms && "1+" in sms && "31 wk" in sms && "severe headache" in sms)
        assertTrue(sms.length <= 306, "SMS too long: ${sms.length}")
    }
}

class BloodPressureParserTest {
    @Test fun roundTripMmHg() {
        val m = BloodPressureParser.parse(BloodPressureParser.encode(146, 95, 112, pulse = 88))
        assertNotNull(m)
        assertEquals(146, m.systolic); assertEquals(95, m.diastolic); assertEquals(112, m.meanArterial); assertEquals(88, m.pulse)
    }

    @Test fun kpaIsConverted() {
        // 16.0 kPa systolic (mantissa 160, exponent -1), 10.0 kPa diastolic, 12.0 kPa mean, unit flag set.
        fun sf(m: Int, e: Int) = listOf((m and 0xFF).toByte(), (((e and 0x0F) shl 4) or ((m shr 8) and 0x0F)).toByte())
        val bytes = (listOf(0x01.toByte()) + sf(160, -1) + sf(100, -1) + sf(120, -1)).toByteArray()
        val m = BloodPressureParser.parse(bytes)!!
        assertEquals(120, m.systolic); assertEquals(75, m.diastolic)
    }

    @Test fun timestampAndStatusAreSkippedAndRead() {
        val base = BloodPressureParser.encode(130, 85, 100)
        val flags = (0x02 or 0x04 or 0x10).toByte()
        val time = ByteArray(7) { 1 }
        val pulse = byteArrayOf(72, 0)
        val status = byteArrayOf(0x05, 0x00) // body movement + irregular pulse
        val bytes = byteArrayOf(flags) + base.copyOfRange(1, 7) + time + pulse + status
        val m = BloodPressureParser.parse(bytes)!!
        assertEquals(130, m.systolic); assertEquals(72, m.pulse)
        assertTrue(m.irregularPulse); assertTrue(m.bodyMovement)
    }

    @Test fun invalidPacketsAreRejected() {
        assertNull(BloodPressureParser.parse(byteArrayOf(0, 1, 2)))
        assertNull(BloodPressureParser.parse(BloodPressureParser.encode(80, 90, 85)))
        val nan = byteArrayOf(0, 0xFF.toByte(), 0x07, 0x50, 0x00, 0x60, 0x00)
        assertNull(BloodPressureParser.parse(nan))
    }
}
