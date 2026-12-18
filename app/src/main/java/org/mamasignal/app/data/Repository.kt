package org.mamasignal.app.data

import kotlinx.coroutines.flow.Flow
import org.mamasignal.app.sms.SmsSender
import org.mamasignal.core.Transport
import org.mamasignal.core.Savings
import org.mamasignal.core.Relationship
import org.mamasignal.core.PastProblem
import org.mamasignal.core.Language
import org.mamasignal.core.DecisionMaker
import org.mamasignal.core.Condition
import org.mamasignal.core.BloodGroup
import org.mamasignal.core.AlertEngine
import org.mamasignal.core.AlertLevel
import org.mamasignal.core.Assessment
import org.mamasignal.core.Outcome
import org.mamasignal.core.Reading
import org.mamasignal.core.Referrals
import org.mamasignal.core.Dating
import org.mamasignal.core.MotherProfile
import org.mamasignal.core.ProfileRisk
import org.mamasignal.core.Protein
import org.mamasignal.core.ReadingSource
import org.mamasignal.core.Symptom
import org.mamasignal.core.IdNumber
import org.mamasignal.core.IdType
import org.mamasignal.core.PersonName
import org.mamasignal.core.RiskFactor
import org.mamasignal.core.RiskScreening
import org.mamasignal.core.ScreeningResult

data class CheckResult(val readingId: Long, val assessment: Assessment, val referralId: Long?)

/** All changes mark the record dirty so the next sync sends it to the server. */
class Repository(val dao: MamaDao, private val sms: SmsSender) {

    val mothers: Flow<List<MotherEntity>> = dao.mothers()
    val readings: Flow<List<ReadingEntity>> = dao.readings()
    val referrals: Flow<List<ReferralEntity>> = dao.referrals()
    val facilities: Flow<List<FacilityEntity>> = dao.facilities()
    val outbox: Flow<List<OutboxEntity>> = dao.outbox()

    fun mother(id: Long) = dao.mother(id)
    fun readingsFor(id: Long) = dao.readingsFor(id)
    fun referral(id: Long) = dao.referral(id)

    /** Another mother already saved with this document, if any: used to stop double registration. */
    suspend fun findByIdNumber(type: IdType, number: String?): MotherEntity? =
        if (type == IdType.NONE || number.isNullOrBlank()) null else dao.motherByIdNumber(type.name, number)

    suspend fun register(
        firstName: String, surname: String, ageYears: Int, parish: String, phone: String?,
        gestationalWeeks: Int, ticked: Set<RiskFactor>, echisId: String? = null,
        idType: IdType = IdType.NONE, idNumber: String? = null, dob: Long? = null,
        consentBy: String? = null, photoConsent: Boolean = false, now: Long = System.currentTimeMillis(),
    ): Pair<Long, ScreeningResult> {
        val screening = RiskScreening.screen(ticked, ageYears)
        val first = PersonName.tidy(firstName)
        val last = PersonName.tidy(surname)
        val id = dao.insertMother(
            MotherEntity(
                name = PersonName.full(first, last), firstName = first, surname = last,
                ageYears = ageYears, dob = dob, consentAt = now, consentBy = consentBy, photoConsent = photoConsent, parish = parish.trim(), phone = phone?.trim()?.ifBlank { null },
                gestationalWeeksAtRegistration = gestationalWeeks, registeredAt = now,
                riskFactors = screening.factors.joinToString(",") { it.name }, highRisk = screening.highRisk,
                echisId = echisId?.trim()?.ifBlank { null },
                idType = idType.name, idNumber = if (idType == IdType.NONE) null else idNumber?.let { IdNumber.normalise(it) }?.ifBlank { null },
                updatedAt = now,
            )
        )
        return id to screening
    }

    /**
     * Corrects her details after registration. Weeks are given as weeks pregnant today; the registration weeks are
     * worked back from that. A new age can change the age risk factors, so she is screened again.
     */
    suspend fun updateDetails(
        motherId: Long, firstName: String, surname: String, ageYears: Int, weeksNow: Int?, parish: String, phone: String?,
        echisId: String?, idType: IdType, idNumber: String?, dob: Long? = null, now: Long = System.currentTimeMillis(),
    ): MotherEntity? {
        val m = dao.motherOnce(motherId) ?: return null
        val first = PersonName.tidy(firstName)
        val last = PersonName.tidy(surname)
        val screening = RiskScreening.screen(m.factors, ageYears)
        val updated = m.copy(
            name = PersonName.full(first, last), firstName = first, surname = last, ageYears = ageYears, dob = dob,
            gestationalWeeksAtRegistration = if (weeksNow != null && m.deliveredAt == null) Dating.weeksAtRegistration(weeksNow, m.registeredAt, now) else m.gestationalWeeksAtRegistration,
            parish = parish.trim(), phone = phone?.trim()?.ifBlank { null }, echisId = echisId?.trim()?.ifBlank { null },
            idType = idType.name, idNumber = if (idType == IdType.NONE) null else idNumber?.let { IdNumber.normalise(it) }?.ifBlank { null },
            riskFactors = screening.factors.joinToString(",") { it.name }, highRisk = screening.highRisk,
            updatedAt = now, dirty = true,
        )
        dao.updateMother(updated)
        return updated
    }

    // ---------- Sample mothers for demonstrations ----------

    val demoCount: Flow<Int> get() = dao.demoCount()

    /**
     * Five sample mothers showing every state: green, a steady rise (yellow), red with a referral on its way, treated,
     * and after birth. They are marked demo: they never sync and never send SMS.
     */
    suspend fun loadDemo(now: Long = System.currentTimeMillis()) {
        removeDemo()
        val day = 24L * 60 * 60 * 1000
        data class S(val first: String, val last: String, val age: Int, val parish: String, val weeksNow: Int, val factors: Set<RiskFactor>,
                     val bp: List<Pair<Int, Int>>, val protein: Protein = Protein.NEGATIVE, val symptoms: Set<Symptom> = emptySet(),
                     val referral: String? = null, val deliveredDaysAgo: Int? = null)
        val samples = listOf(
            S("Grace", "Nakato", 26, "Kituntu", 24, emptySet(), listOf(112 to 72, 114 to 74, 110 to 70)),
            S("Aisha", "Namubiru", 19, "Buikwe", 30, setOf(RiskFactor.FIRST_PREGNANCY), listOf(110 to 70, 118 to 76, 126 to 82, 134 to 86)),
            S("Rose", "Namatovu", 31, "Ssi", 32, setOf(RiskFactor.CHRONIC_HYPERTENSION), listOf(124 to 80, 132 to 84, 152 to 98),
                Protein.TWO_PLUS, setOf(Symptom.SEVERE_HEADACHE), referral = "open"),
            S("Florence", "Achieng", 41, "Najja", 35, setOf(RiskFactor.MULTIPLE_PREGNANCY), listOf(118 to 76, 128 to 84, 146 to 94),
                Protein.ONE_PLUS, referral = "treated"),
            S("Joy", "Atim", 23, "Ngogwe", 40, emptySet(), listOf(110 to 70, 116 to 74, 120 to 78), deliveredDaysAgo = 5),
        )
        val facility = Referrals.eligibleFacilities(dao.facilitiesOnce().map { it.toCore() }).firstOrNull()
        for (x in samples) {
            val n = x.bp.size
            val registeredAt = now - (n * 21L) * day
            val screening = RiskScreening.screen(x.factors + (demoProfiles[x.first]?.let { ProfileRisk.derived(it) } ?: emptySet()), x.age)
            val id = dao.insertMother(
                MotherEntity(
                    name = PersonName.full(x.first, x.last), firstName = x.first, surname = x.last, ageYears = x.age, parish = x.parish,
                    phone = "+2567000000" + (10 + samples.indexOf(x)), gestationalWeeksAtRegistration = x.weeksNow - n * 3, registeredAt = registeredAt,
                    riskFactors = screening.factors.joinToString(",") { it.name }, highRisk = screening.highRisk,
                    preventionReferred = screening.highRisk, idType = IdType.NONE.name,
                    deliveredAt = x.deliveredDaysAgo?.let { now - it * day },
                    outcomes = x.deliveredDaysAgo?.let { Outcome.encode(setOf(Outcome.LIVE_BIRTH_WELL)) },
                    outcomeRecordedAt = x.deliveredDaysAgo?.let { now - it * day },
                    profile = demoProfiles[x.first]?.let { ProfileJson.encodeString(it) },
                    consentAt = registeredAt, consentBy = "SAMPLE",
                    updatedAt = now, dirty = false, demo = true,
                )
            )
            val history = mutableListOf<Reading>()
            x.bp.forEachIndexed { i, (sys, dia) ->
                val last = i == n - 1
                val at = registeredAt + (i * 21L) * day + if (last) 20L * day else 0
                val reading = Reading(
                    timestampMillis = at, gestationalWeeks = x.weeksNow - n * 3 + i * 3, systolic = sys, diastolic = dia,
                    protein = if (last) x.protein else Protein.NEGATIVE, symptoms = if (last) x.symptoms else emptySet(),
                    postpartum = false, source = ReadingSource.BLUETOOTH,
                )
                val a = AlertEngine.assess(history, reading)
                history += reading
                val readingId = dao.insertReading(
                    ReadingEntity(
                        motherId = id, timestamp = at, gestationalWeeks = reading.gestationalWeeks, systolic = sys, diastolic = dia,
                        protein = reading.protein.name, symptoms = reading.symptoms.joinToString(",") { it.name }, postpartum = false,
                        source = reading.source.name, level = a.level.name, reasons = a.reasons.joinToString("\n") { it.text }, dirty = false,
                    )
                )
                if (last && x.referral != null && a.level == AlertLevel.RED) {
                    val sent = at + 5 * 60 * 1000
                    val base = ReferralEntity(motherId = id, readingId = readingId, facilityId = facility?.id, createdAt = at, alertSentAt = sent,
                        transportBookedAt = sent + 10 * 60 * 1000, updatedAt = now, dirty = false)
                    val r = if (x.referral == "treated") base.copy(arrivedAt = sent + 70 * 60 * 1000, treatedAt = sent + 95 * 60 * 1000,
                        treatment = "Magnesium sulfate given", confirmedBy = "facility") else base
                    dao.insertReferral(r.copy(status = ReferralStatus.of(r)))
                }
            }
        }
    }

    /** Filled-in profiles for some sample mothers, so a demonstration shows every part of the profile. */
    private val demoProfiles = mapOf(
        "Rose" to MotherProfile(
            kinName = "Paul Ssemanda", kinRelationship = Relationship.HUSBAND_PARTNER, kinPhone = "+256700000021",
            decisionMaker = DecisionMaker.MOTHER_IN_LAW, decisionMakerName = "Sarah Nakimuli", decisionMakerPhone = "+256700000022",
            landmark = "Ssi trading centre, behind St Paul church, blue door", latitude = 0.3612, longitude = 32.7531, locationAccuracyM = 8,
            transport = Transport.BODA_BODA, transportPhone = "+256700000023", savings = Savings.PARTLY, companionName = "Ruth Nansubuga",
            gravida = 3, parity = 2, pastProblems = setOf(PastProblem.PRE_ECLAMPSIA), pastProblemsAnswered = true,
            heightCm = 160, weightKg = 68.5, muacMm = 245, conditions = setOf(Condition.HYPERTENSION), conditionsAnswered = true,
            bloodGroup = BloodGroup.O_POS, hbGdl = 10.4, ancNumber = "ANC-2026-0418", ancClinic = "Mukono HC IV", language = Language.LUGANDA,
        ),
        "Grace" to MotherProfile(
            kinName = "Joseph Mukasa", kinRelationship = Relationship.HUSBAND_PARTNER, kinPhone = "+256700000031", decisionMaker = DecisionMaker.HERSELF,
            landmark = "Kituntu, next to the borehole", gravida = 2, parity = 1, pastProblemsAnswered = true,
            heightCm = 163, weightKg = 61.0, muacMm = 262, conditionsAnswered = true, bloodGroup = BloodGroup.A_NEG, hbGdl = 11.8,
        ),
        "Aisha" to MotherProfile(gravida = 1, parity = 0, heightCm = 155, weightKg = 52.0, muacMm = 218, hbGdl = 9.6, language = Language.LUGANDA),
    )

    suspend fun removeDemo() {
        dao.deleteDemoReferrals(); dao.deleteDemoReadings(); dao.deleteDemoMothers()
    }

    /** Assess a reading against her history, save it, and open a referral when the result is red. */
    /**
     * Saves her profile. Risk factors that follow from it (past pre-eclampsia, diabetes, first pregnancy, a high BMI…)
     * are added to the ones ticked at registration and she is screened again.
     */
    suspend fun saveProfile(motherId: Long, profile: MotherProfile, now: Long = System.currentTimeMillis()): ScreeningResult? {
        val m = dao.motherOnce(motherId) ?: return null
        val screening = RiskScreening.screen(m.factors + ProfileRisk.derived(profile), m.ageYears)
        dao.updateMother(
            m.copy(
                profile = ProfileJson.encodeString(profile),
                riskFactors = screening.factors.joinToString(",") { it.name }, highRisk = screening.highRisk,
                updatedAt = now, dirty = true,
            )
        )
        return screening
    }

    /** Records (or withdraws) her agreement to a photo, and the photo file. Withdrawing deletes the photo. */
    suspend fun setPhoto(motherId: Long, consent: Boolean, file: String?) {
        val m = dao.motherOnce(motherId) ?: return
        dao.updateMother(m.copy(photoConsent = consent, photoFile = if (consent) file else null))
    }

    suspend fun saveCheck(motherId: Long, reading: Reading, weightKg: Double? = null): CheckResult {
        val history = dao.readingsForOnce(motherId).map { it.toCore() }
        val assessment = AlertEngine.assess(history, reading)
        val readingId = dao.insertReading(
            ReadingEntity(
                motherId = motherId, timestamp = reading.timestampMillis, gestationalWeeks = reading.gestationalWeeks,
                systolic = reading.systolic, diastolic = reading.diastolic, protein = reading.protein.name,
                symptoms = reading.symptoms.joinToString(",") { it.name }, postpartum = reading.postpartum,
                source = reading.source.name, level = assessment.level.name,
                reasons = assessment.reasons.joinToString("\n") { it.text }, weightKg = weightKg,
            )
        )
        var referralId: Long? = null
        if (assessment.level == AlertLevel.RED) {
            val nearest = Referrals.eligibleFacilities(dao.facilitiesOnce().map { it.toCore() }).firstOrNull()
            referralId = dao.insertReferral(
                ReferralEntity(motherId = motherId, readingId = readingId, facilityId = nearest?.id, createdAt = reading.timestampMillis)
            )
        }
        return CheckResult(readingId, assessment, referralId)
    }

    suspend fun chooseFacility(referralId: Long, facilityId: String) = updateReferral(referralId) { it.copy(facilityId = facilityId) }

    /** Sends the red alert SMS to the facility. Returns false if no facility is chosen. */
    suspend fun sendAlert(referralId: Long, vhtName: String, vhtPhone: String, now: Long = System.currentTimeMillis()): Boolean {
        val r = dao.referralOnce(referralId) ?: return false
        val facility = r.facilityId?.let { dao.facilityOnce(it) } ?: return false
        val mother = dao.motherOnce(r.motherId) ?: return false
        val reading = dao.readingOnce(r.readingId)?.toCore() ?: return false
        val (first, last) = if (mother.firstName.isNotBlank()) mother.firstName to mother.surname else PersonName.split(mother.name)
        val body = Referrals.redAlertSms(
            firstName = first, lastInitial = last.firstOrNull(), ageYears = mother.ageYears,
            gestationalWeeks = reading.gestationalWeeks, postpartum = reading.postpartum, reading = reading,
            vhtName = vhtName, vhtPhone = vhtPhone,
        )
        queueSms(facility.phone, body, now, demo = mother.demo)
        updateReferral(referralId, now) { it.copy(alertSentAt = it.alertSentAt ?: now) }
        return true
    }

    suspend fun markTransport(referralId: Long, now: Long = System.currentTimeMillis()) =
        updateReferral(referralId, now) { it.copy(transportBookedAt = it.transportBookedAt ?: now) }

    suspend fun markArrived(referralId: Long, now: Long = System.currentTimeMillis()) =
        updateReferral(referralId, now) { it.copy(arrivedAt = it.arrivedAt ?: now, confirmedBy = it.confirmedBy ?: "vht") }

    suspend fun markTreated(referralId: Long, treatment: String, now: Long = System.currentTimeMillis()) =
        updateReferral(referralId, now) {
            it.copy(arrivedAt = it.arrivedAt ?: now, treatedAt = it.treatedAt ?: now, treatment = it.treatment ?: treatment, confirmedBy = it.confirmedBy ?: "vht")
        }

    suspend fun escalate(referralId: Long, supervisorPhone: String, now: Long = System.currentTimeMillis()) {
        val r = dao.referralOnce(referralId) ?: return
        val mother = dao.motherOnce(r.motherId) ?: return
        queueSms(supervisorPhone, "MAMASIGNAL ESCALATION: no arrival confirmed for ${mother.name} after red alert. Please call the family and facility now.", now, demo = mother.demo)
        updateReferral(referralId, now) { it.copy(escalatedAt = it.escalatedAt ?: now) }
    }

    /** Records the birth (if not already) and the outcome. Outcomes can be recorded again later, e.g. a newborn death in week 2. */
    suspend fun recordBirthAndOutcome(motherId: Long, outcomes: Set<Outcome>, now: Long = System.currentTimeMillis()) {
        val m = dao.motherOnce(motherId) ?: return
        val delivered = m.deliveredAt ?: if (outcomes.any { it != Outcome.MOVED_AWAY }) now else null
        dao.updateMother(
            m.copy(
                deliveredAt = delivered,
                outcomes = if (outcomes.isEmpty()) m.outcomes else Outcome.encode(Outcome.parse(m.outcomes) + outcomes),
                outcomeRecordedAt = if (outcomes.isEmpty()) m.outcomeRecordedAt else now,
                updatedAt = now, dirty = true,
            )
        )
    }

    suspend fun setPrevention(motherId: Long, referred: Boolean? = null, aspirin: Boolean? = null, calcium: Boolean? = null) {
        val m = dao.motherOnce(motherId) ?: return
        dao.updateMother(
            m.copy(
                preventionReferred = referred ?: m.preventionReferred,
                aspirinStarted = aspirin ?: m.aspirinStarted,
                calciumStarted = calcium ?: m.calciumStarted,
                updatedAt = System.currentTimeMillis(), dirty = true,
            )
        )
    }

    /** Local change only; the facility's own update through the server replaces it at the next sync. */
    suspend fun setFacilityReadiness(f: FacilityEntity) = dao.upsertFacilities(listOf(f))

    private suspend fun updateReferral(referralId: Long, now: Long = System.currentTimeMillis(), change: (ReferralEntity) -> ReferralEntity) {
        val r = dao.referralOnce(referralId) ?: return
        val next = change(r)
        dao.updateReferral(next.copy(status = ReferralStatus.of(next), updatedAt = now, dirty = true))
    }

    /** Sample mothers never send a real SMS: the message is kept in the outbox marked as a demonstration. */
    private suspend fun queueSms(to: String, body: String, now: Long, demo: Boolean = false) {
        val id = dao.insertOutbox(OutboxEntity(recipient = to, body = body, createdAt = now))
        val status = if (demo) "DEMO: not sent" else sms.send(to, body)
        dao.updateOutbox(OutboxEntity(id = id, recipient = to, body = body, createdAt = now, sentAt = System.currentTimeMillis(), status = status))
    }
}
