package org.mamasignal.core

/**
 * Turns one check-up into a green, yellow or red alert.
 *
 * Thresholds (to be signed off by the clinical lead before field use):
 *  - RED: fit or convulsion; BP >= 160/110; or BP >= 140/90 with protein 1+ or a pre-eclampsia danger sign.
 *  - YELLOW: BP >= 140/90 alone; protein 1+ alone; a danger sign alone; baby moving less;
 *    a rise of 30 systolic or 15 diastolic above her own baseline; or a steady rise over three checks
 *    adding up to 15 systolic or more.
 *  - GREEN: none of the above.
 *
 * The baseline and steady-rise rules are early-warning rules only. They never produce RED by themselves.
 */
object AlertEngine {

    const val SEVERE_SYSTOLIC = 160
    const val SEVERE_DIASTOLIC = 110
    const val HIGH_SYSTOLIC = 140
    const val HIGH_DIASTOLIC = 90
    const val BASELINE_RISE_SYSTOLIC = 30
    const val BASELINE_RISE_DIASTOLIC = 15
    const val STEADY_RISE_SYSTOLIC = 15

    /**
     * @param history earlier readings for the same woman, in any order. [reading] itself must not be included.
     */
    fun assess(history: List<Reading>, reading: Reading): Assessment {
        val reasons = mutableListOf<Reason>()
        var level = AlertLevel.GREEN
        fun raise(to: AlertLevel, code: ReasonCode, text: String) {
            if (to > level) level = to
            reasons += Reason(code, text)
        }

        val sys = reading.systolic
        val dia = reading.diastolic
        val severe = sys >= SEVERE_SYSTOLIC || dia >= SEVERE_DIASTOLIC
        val high = sys >= HIGH_SYSTOLIC || dia >= HIGH_DIASTOLIC
        val protein = reading.protein.isSignificant
        val dangerSigns = reading.symptoms.filter { it.isPreEclampsiaSign }.sortedBy { it.ordinal }

        if (Symptom.FIT_OR_CONVULSION in reading.symptoms) {
            raise(AlertLevel.RED, ReasonCode.FIT_REPORTED, "Fit or convulsion reported: emergency")
        }
        when {
            severe -> raise(AlertLevel.RED, ReasonCode.SEVERE_HYPERTENSION,
                "Severe high blood pressure ($sys/$dia, at or above $SEVERE_SYSTOLIC/$SEVERE_DIASTOLIC)")
            high && protein -> raise(AlertLevel.RED, ReasonCode.HYPERTENSION_WITH_PROTEIN,
                "High blood pressure ($sys/$dia) with protein in urine (${reading.protein.label})")
            high && dangerSigns.isNotEmpty() -> raise(AlertLevel.RED, ReasonCode.HYPERTENSION_WITH_DANGER_SIGN,
                "High blood pressure ($sys/$dia) with danger signs")
            high -> {
                val early = !reading.postpartum && (reading.gestationalWeeks ?: 99) < 20
                if (early) raise(AlertLevel.YELLOW, ReasonCode.HYPERTENSION_BEFORE_20_WEEKS,
                    "High blood pressure ($sys/$dia) before 20 weeks: may be long-standing high blood pressure")
                else raise(AlertLevel.YELLOW, ReasonCode.HYPERTENSION,
                    "High blood pressure ($sys/$dia, at or above $HIGH_SYSTOLIC/$HIGH_DIASTOLIC)")
            }
        }
        if (protein && !high) {
            raise(AlertLevel.YELLOW, ReasonCode.PROTEIN_IN_URINE, "Protein in urine (${reading.protein.label})")
        }
        dangerSigns.forEach { s ->
            raise(if (high) AlertLevel.RED else AlertLevel.YELLOW, ReasonCode.DANGER_SIGN, "Danger sign: ${s.question}")
        }
        if (Symptom.LESS_FETAL_MOVEMENT in reading.symptoms && !reading.postpartum) {
            raise(AlertLevel.YELLOW, ReasonCode.LESS_FETAL_MOVEMENT, "Baby moving less than usual")
        }

        if (!high && !reading.postpartum) {
            val earlier = history
                .filter { !it.postpartum && it.timestampMillis < reading.timestampMillis }
                .sortedBy { it.timestampMillis }
            val base = baseline(earlier)
            if (base != null) {
                val ds = sys - base.systolic
                val dd = dia - base.diastolic
                if (ds >= BASELINE_RISE_SYSTOLIC || dd >= BASELINE_RISE_DIASTOLIC) {
                    raise(AlertLevel.YELLOW, ReasonCode.RISE_ABOVE_BASELINE,
                        "Blood pressure $ds/$dd above her own baseline (${base.systolic}/${base.diastolic})")
                } else {
                    val lastTwo = earlier.takeLast(2)
                    if (lastTwo.size == 2 &&
                        lastTwo[0].systolic < lastTwo[1].systolic &&
                        lastTwo[1].systolic < sys &&
                        sys - lastTwo[0].systolic >= STEADY_RISE_SYSTOLIC
                    ) {
                        raise(AlertLevel.YELLOW, ReasonCode.STEADY_RISE,
                            "Steady rise: ${lastTwo[0].systolic} → ${lastTwo[1].systolic} → $sys systolic over 3 checks")
                    }
                }
            }
        }
        return Assessment(level, reasons)
    }

    /** Her baseline is the first reading before 20 weeks, otherwise her first reading in this pregnancy. */
    fun baseline(pregnancyReadingsOldestFirst: List<Reading>): Reading? =
        pregnancyReadingsOldestFirst.firstOrNull { (it.gestationalWeeks ?: 99) < 20 }
            ?: pregnancyReadingsOldestFirst.firstOrNull()
}
