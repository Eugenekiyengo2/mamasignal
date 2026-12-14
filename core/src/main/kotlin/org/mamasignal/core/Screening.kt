package org.mamasignal.core

data class ScreeningResult(
    val factors: Set<RiskFactor>,
    val highRisk: Boolean,
) {
    /** High-risk women are referred so a clinician can consider low-dose aspirin and calcium. The app never prescribes. */
    val recommendPreventionReferral: Boolean get() = highRisk
}

object RiskScreening {
    /**
     * High risk = at least one HIGH factor, or two or more MODERATE factors.
     * Age-based factors are added automatically from [ageYears].
     */
    fun screen(ticked: Set<RiskFactor>, ageYears: Int): ScreeningResult {
        val all = ticked.toMutableSet()
        all.remove(RiskFactor.TEENAGER); all.remove(RiskFactor.AGE_40_OR_OVER)
        if (ageYears < 20) all += RiskFactor.TEENAGER
        if (ageYears >= 40) all += RiskFactor.AGE_40_OR_OVER
        val high = all.count { it.tier == RiskTier.HIGH }
        val moderate = all.count { it.tier == RiskTier.MODERATE }
        return ScreeningResult(all, high >= 1 || moderate >= 2)
    }
}

object Schedule {
    const val DAY_MS = 24L * 60 * 60 * 1000
    val POSTPARTUM_CHECK_DAYS = listOf(3, 7, 14, 28, 42)

    /**
     * When the next check is due, or null when nothing more is scheduled.
     *  - After a yellow or red result: 7 days.
     *  - High-risk women from 20 weeks: every 14 days.
     *  - Everyone else: every 28 days.
     *  - After birth: days 3, 7, 14, 28 and 42 (a check within a day of a planned day counts).
     */
    fun nextDue(
        lastReading: Reading?,
        lastLevel: AlertLevel?,
        highRisk: Boolean,
        deliveredAtMillis: Long?,
        postpartumReadingTimes: List<Long>,
        nowMillis: Long,
    ): Long? {
        if (deliveredAtMillis != null) {
            val doneDays = postpartumReadingTimes.map { ((it - deliveredAtMillis) / DAY_MS).toInt() }
            val next = POSTPARTUM_CHECK_DAYS.firstOrNull { planned -> doneDays.none { kotlin.math.abs(it - planned) <= 1 } }
            return next?.let { deliveredAtMillis + it * DAY_MS }
        }
        if (lastReading == null) return nowMillis
        val days = when {
            lastLevel != null && lastLevel != AlertLevel.GREEN -> 7
            highRisk && (lastReading.gestationalWeeks ?: 0) >= 20 -> 14
            else -> 28
        }
        return lastReading.timestampMillis + days * DAY_MS
    }

    fun isOverdue(dueMillis: Long?, nowMillis: Long): Boolean = dueMillis != null && nowMillis - dueMillis > DAY_MS
}

object Referrals {
    /** Only facilities with magnesium sulfate, blood pressure medicine and a midwife on duty; nearest first. */
    fun eligibleFacilities(all: List<Facility>): List<Facility> =
        all.filter { it.readyToTreat }.sortedBy { it.distanceKm }

    fun redAlertSms(
        firstName: String,
        lastInitial: Char?,
        ageYears: Int,
        gestationalWeeks: Int?,
        postpartum: Boolean,
        reading: Reading,
        vhtName: String,
        vhtPhone: String,
    ): String {
        val who = firstName + (lastInitial?.let { " $it." } ?: "")
        val stage = if (postpartum) "after birth" else gestationalWeeks?.let { "$it wk" } ?: "pregnant"
        val signs = reading.symptoms.joinToString(",") { it.name.lowercase().replace('_', ' ') }
        return buildString {
            append("MAMASIGNAL RED: $who, $ageYears, $stage, BP ${reading.systolic}/${reading.diastolic}, protein ${reading.protein.label}")
            if (signs.isNotEmpty()) append(", $signs")
            append(". Prepare MgSO4. VHT $vhtName $vhtPhone")
        }
    }
}
