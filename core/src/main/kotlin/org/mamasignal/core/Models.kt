package org.mamasignal.core

/** Result of a urine protein dipstick. Only 1+ and above counts as significant proteinuria. */
enum class Protein(val label: String) {
    NEGATIVE("Negative"), TRACE("Trace"), ONE_PLUS("1+"), TWO_PLUS("2+"), THREE_PLUS("3+");

    val isSignificant: Boolean get() = ordinal >= ONE_PLUS.ordinal
}

/** Danger signs asked at every check. [isPreEclampsiaSign] marks the signs of severe pre-eclampsia. */
enum class Symptom(val question: String, val isPreEclampsiaSign: Boolean, val pregnancyOnly: Boolean = false) {
    SEVERE_HEADACHE("Do you have a severe headache that does not go away?", true),
    BLURRED_VISION("Is your vision blurred, or do you see flashing lights?", true),
    UPPER_BELLY_PAIN("Do you have pain under your ribs or in your upper belly?", true),
    SUDDEN_SWELLING("Has your face or hands suddenly swollen?", true),
    HARD_TO_BREATHE("Are you finding it hard to breathe?", true),
    LESS_FETAL_MOVEMENT("Is the baby moving less than usual?", false, pregnancyOnly = true),
    FIT_OR_CONVULSION("Have you had a fit or convulsion?", false);
}

enum class RiskTier { HIGH, MODERATE }

/**
 * Pre-eclampsia risk factors screened at registration.
 * HIGH and MODERATE tiers follow common aspirin-eligibility screening; TEENAGER is a programme rule for Uganda
 * and must be confirmed by the clinical lead.
 */
enum class RiskFactor(val label: String, val tier: RiskTier) {
    PREVIOUS_PRE_ECLAMPSIA("Pre-eclampsia in a past pregnancy", RiskTier.HIGH),
    CHRONIC_HYPERTENSION("High blood pressure before this pregnancy", RiskTier.HIGH),
    DIABETES("Diabetes", RiskTier.HIGH),
    KIDNEY_DISEASE("Kidney disease", RiskTier.HIGH),
    AUTOIMMUNE_DISEASE("Lupus or other autoimmune disease", RiskTier.HIGH),
    MULTIPLE_PREGNANCY("Twins or more", RiskTier.HIGH),
    FIRST_PREGNANCY("First pregnancy", RiskTier.MODERATE),
    TEENAGER("Age under 20", RiskTier.MODERATE),
    AGE_40_OR_OVER("Age 40 or over", RiskTier.MODERATE),
    FAMILY_HISTORY("Mother or sister had pre-eclampsia", RiskTier.MODERATE),
    OBESITY("Very overweight (per clinic)", RiskTier.MODERATE),
    LONG_PREGNANCY_INTERVAL("More than 10 years since last pregnancy", RiskTier.MODERATE);
}

enum class ReadingSource { BLUETOOTH, MANUAL }

enum class AlertLevel { GREEN, YELLOW, RED }

data class Reading(
    val timestampMillis: Long,
    val gestationalWeeks: Int?,
    val systolic: Int,
    val diastolic: Int,
    val protein: Protein,
    val symptoms: Set<Symptom>,
    val postpartum: Boolean,
    val source: ReadingSource,
) {
    init {
        require(systolic in 50..300) { "Systolic out of range: $systolic" }
        require(diastolic in 20..200) { "Diastolic out of range: $diastolic" }
        require(systolic > diastolic) { "Systolic must be higher than diastolic" }
    }
}

enum class ReasonCode {
    FIT_REPORTED,
    SEVERE_HYPERTENSION,
    HYPERTENSION_WITH_PROTEIN,
    HYPERTENSION_WITH_DANGER_SIGN,
    HYPERTENSION,
    HYPERTENSION_BEFORE_20_WEEKS,
    PROTEIN_IN_URINE,
    DANGER_SIGN,
    LESS_FETAL_MOVEMENT,
    RISE_ABOVE_BASELINE,
    STEADY_RISE,
}

/** A reason for an alert. [text] is English; [code] lets the app translate it. */
data class Reason(val code: ReasonCode, val text: String)

data class Assessment(val level: AlertLevel, val reasons: List<Reason>)

data class Facility(
    val id: String,
    val name: String,
    val distanceKm: Double,
    val hasMagnesiumSulfate: Boolean,
    val hasAntihypertensives: Boolean,
    val midwifeOnDuty: Boolean,
) {
    val readyToTreat: Boolean get() = hasMagnesiumSulfate && hasAntihypertensives && midwifeOnDuty
}
