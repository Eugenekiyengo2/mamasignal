package org.mamasignal.core

/**
 * Her full profile, filled in after registration ("Complete her profile"). Everything is optional: a health worker
 * can fill it over several visits. Items that change her pre-eclampsia risk feed [ProfileRisk]; the rest helps the
 * health worker, the facility and the ambulance reach her and get her to care.
 */
data class MotherProfile(
    // Family and support
    val kinName: String? = null,
    val kinRelationship: Relationship? = null,
    val kinPhone: String? = null,
    val decisionMaker: DecisionMaker? = null,
    val decisionMakerName: String? = null,
    val decisionMakerPhone: String? = null,
    // Home and directions
    val landmark: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationAccuracyM: Int? = null,
    // Birth plan
    val plannedFacilityId: String? = null,
    val transport: Transport? = null,
    val transportPhone: String? = null,
    val savings: Savings? = null,
    val companionName: String? = null,
    val companionPhone: String? = null,
    // Pregnancy history
    val gravida: Int? = null,
    val parity: Int? = null,
    val pastProblems: Set<PastProblem> = emptySet(),
    /** True once the health worker has answered the past-problems question, even with "none". */
    val pastProblemsAnswered: Boolean = false,
    val lmp: Long? = null,
    // Body
    val heightCm: Int? = null,
    val weightKg: Double? = null,
    val muacMm: Int? = null,
    // Health and antenatal card
    val conditions: Set<Condition> = emptySet(),
    val conditionsAnswered: Boolean = false,
    val bloodGroup: BloodGroup? = null,
    val hbGdl: Double? = null,
    val ancNumber: String? = null,
    val ancClinic: String? = null,
    // Preferences
    val language: Language? = null,
)

enum class Relationship { HUSBAND_PARTNER, MOTHER, MOTHER_IN_LAW, SISTER, FATHER, BROTHER, AUNT, FRIEND, OTHER }
enum class DecisionMaker { HERSELF, HUSBAND_PARTNER, MOTHER_IN_LAW, MOTHER, FATHER, OTHER }
enum class Transport { BODA_BODA, TAXI, AMBULANCE, PRIVATE_CAR, BICYCLE, WALKING }
enum class Savings { YES, PARTLY, NO }

enum class PastProblem(val risk: RiskFactor?) {
    PRE_ECLAMPSIA(RiskFactor.PREVIOUS_PRE_ECLAMPSIA),
    STILLBIRTH(null), MISCARRIAGE(null), CAESAREAN(null), NEWBORN_DEATH(null), HEAVY_BLEEDING(null), PRETERM_BIRTH(null),
}

enum class Condition(val risk: RiskFactor?) {
    HYPERTENSION(RiskFactor.CHRONIC_HYPERTENSION), DIABETES(RiskFactor.DIABETES), KIDNEY_DISEASE(RiskFactor.KIDNEY_DISEASE),
    AUTOIMMUNE(RiskFactor.AUTOIMMUNE_DISEASE), SICKLE_CELL(null), HEART_DISEASE(null), EPILEPSY(null), ASTHMA(null),
}

enum class BloodGroup(val label: String) {
    A_POS("A+"), A_NEG("A−"), B_POS("B+"), B_NEG("B−"), AB_POS("AB+"), AB_NEG("AB−"), O_POS("O+"), O_NEG("O−");
    val rhesusNegative get() = name.endsWith("NEG")
}

enum class BmiBand { UNDERWEIGHT, NORMAL, OVERWEIGHT, OBESE }

object Body {
    val HEIGHT_CM = 120..200
    val WEIGHT_KG = 30..180
    /** MUAC in millimetres: the wheel shows 15.0 to 45.0 cm. */
    val MUAC_MM = 150..450
    /** Haemoglobin in tenths of g/dL: 3.0 to 20.0. */
    val HB_TENTHS = 30..200

    /** Below 23 cm in pregnancy: poor nutrition, refer for nutrition support. */
    const val MUAC_LOW_MM = 230
    /** Below 11 g/dL in pregnancy: anaemia (WHO). Below 7: severe. */
    const val HB_ANAEMIA = 11.0
    const val HB_SEVERE = 7.0
    /**
     * BMI from which the app adds the "very overweight" risk factor. 35 rather than 30 because her weight is taken
     * during pregnancy, not before it; to be confirmed by the clinical team.
     */
    const val BMI_RISK = 35.0

    fun bmi(heightCm: Int?, weightKg: Double?): Double? {
        if (heightCm == null || weightKg == null || heightCm !in HEIGHT_CM) return null
        val m = heightCm / 100.0
        return Math.round(weightKg / (m * m) * 10) / 10.0
    }

    fun band(bmi: Double): BmiBand = when {
        bmi < 18.5 -> BmiBand.UNDERWEIGHT
        bmi < 25.0 -> BmiBand.NORMAL
        bmi < 30.0 -> BmiBand.OVERWEIGHT
        else -> BmiBand.OBESE
    }

    fun muacLow(mm: Int?) = mm != null && mm < MUAC_LOW_MM
    fun anaemic(hb: Double?) = hb != null && hb < HB_ANAEMIA
    fun severelyAnaemic(hb: Double?) = hb != null && hb < HB_SEVERE
}

sealed interface ProfileCheck {
    data object Ok : ProfileCheck
    data object ParityTooHigh : ProfileCheck
    data object LmpDoesNotMatchWeeks : ProfileCheck
}

object ProfileRules {
    /**
     * Gravida counts every pregnancy including this one; parity counts births before this one, so parity is at most
     * gravida − 1. A last period that puts her more than 3 weeks away from the weeks recorded is flagged for a second look.
     */
    fun check(p: MotherProfile, weeksNow: Int?, nowMillis: Long): ProfileCheck {
        val g = p.gravida; val para = p.parity
        if (g != null && para != null && para > g - 1) return ProfileCheck.ParityTooHigh
        val lmpWeeks = p.lmp?.let { Dating.fromLmp(it, nowMillis)?.weeks }
        if (lmpWeeks != null && weeksNow != null && kotlin.math.abs(lmpWeeks - weeksNow) > 3) return ProfileCheck.LmpDoesNotMatchWeeks
        return ProfileCheck.Ok
    }
}

object ProfileRisk {
    /** Risk factors that follow from her profile, added to the ones ticked at registration. */
    fun derived(p: MotherProfile): Set<RiskFactor> = buildSet {
        p.pastProblems.mapNotNullTo(this) { it.risk }
        p.conditions.mapNotNullTo(this) { it.risk }
        if (p.gravida == 1) add(RiskFactor.FIRST_PREGNANCY)
        Body.bmi(p.heightCm, p.weightKg)?.let { if (it >= Body.BMI_RISK) add(RiskFactor.OBESITY) }
    }
}

/** The parts of the profile, in the order the screen shows them, with whether each is done. */
enum class ProfilePart { FAMILY, HOME, BIRTH_PLAN, HISTORY, BODY, HEALTH, PREFERENCES }

object ProfileProgress {
    fun done(p: MotherProfile): Map<ProfilePart, Boolean> = mapOf(
        ProfilePart.FAMILY to (!p.kinName.isNullOrBlank() && !p.kinPhone.isNullOrBlank() && p.decisionMaker != null),
        ProfilePart.HOME to (!p.landmark.isNullOrBlank() || p.latitude != null),
        ProfilePart.BIRTH_PLAN to (p.plannedFacilityId != null && p.transport != null && p.savings != null),
        ProfilePart.HISTORY to (p.gravida != null && p.parity != null && (p.pastProblemsAnswered || p.gravida == 1)),
        ProfilePart.BODY to (p.heightCm != null && p.weightKg != null && p.muacMm != null),
        ProfilePart.HEALTH to (p.conditionsAnswered && p.ancNumber?.isNotBlank() == true),
        ProfilePart.PREFERENCES to (p.language != null),
    )

    /** Whole percent of parts done. */
    fun percent(p: MotherProfile): Int = done(p).values.count { it } * 100 / ProfilePart.entries.size
}

/** Two letters for her avatar when there is no photo: "Rose Namatovu" → "RN". */
fun initials(first: String, surname: String, fullName: String): String {
    val a = first.trim().firstOrNull() ?: fullName.trim().firstOrNull() ?: '?'
    val b = surname.trim().firstOrNull() ?: fullName.trim().split(Regex("\\s+")).getOrNull(1)?.firstOrNull()
    return listOfNotNull(a, b).joinToString("").uppercase()
}
