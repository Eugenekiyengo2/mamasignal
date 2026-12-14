package org.mamasignal.app.data

import kotlinx.coroutines.flow.Flow
import org.mamasignal.app.sms.SmsSender
import org.mamasignal.core.AlertEngine
import org.mamasignal.core.AlertLevel
import org.mamasignal.core.Assessment
import org.mamasignal.core.Outcome
import org.mamasignal.core.Reading
import org.mamasignal.core.Referrals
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
        idType: IdType = IdType.NONE, idNumber: String? = null, now: Long = System.currentTimeMillis(),
    ): Pair<Long, ScreeningResult> {
        val screening = RiskScreening.screen(ticked, ageYears)
        val first = PersonName.tidy(firstName)
        val last = PersonName.tidy(surname)
        val id = dao.insertMother(
            MotherEntity(
                name = PersonName.full(first, last), firstName = first, surname = last,
                ageYears = ageYears, parish = parish.trim(), phone = phone?.trim()?.ifBlank { null },
                gestationalWeeksAtRegistration = gestationalWeeks, registeredAt = now,
                riskFactors = screening.factors.joinToString(",") { it.name }, highRisk = screening.highRisk,
                echisId = echisId?.trim()?.ifBlank { null },
                idType = idType.name, idNumber = if (idType == IdType.NONE) null else idNumber?.let { IdNumber.normalise(it) }?.ifBlank { null },
                updatedAt = now,
            )
        )
        return id to screening
    }

    /** Assess a reading against her history, save it, and open a referral when the result is red. */
    suspend fun saveCheck(motherId: Long, reading: Reading): CheckResult {
        val history = dao.readingsForOnce(motherId).map { it.toCore() }
        val assessment = AlertEngine.assess(history, reading)
        val readingId = dao.insertReading(
            ReadingEntity(
                motherId = motherId, timestamp = reading.timestampMillis, gestationalWeeks = reading.gestationalWeeks,
                systolic = reading.systolic, diastolic = reading.diastolic, protein = reading.protein.name,
                symptoms = reading.symptoms.joinToString(",") { it.name }, postpartum = reading.postpartum,
                source = reading.source.name, level = assessment.level.name,
                reasons = assessment.reasons.joinToString("\n") { it.text },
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
        val parts = mother.name.trim().split(Regex("\\s+"))
        val body = Referrals.redAlertSms(
            firstName = parts.first(), lastInitial = parts.getOrNull(1)?.firstOrNull(), ageYears = mother.ageYears,
            gestationalWeeks = reading.gestationalWeeks, postpartum = reading.postpartum, reading = reading,
            vhtName = vhtName, vhtPhone = vhtPhone,
        )
        queueSms(facility.phone, body, now)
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
        queueSms(supervisorPhone, "MAMASIGNAL ESCALATION: no arrival confirmed for ${mother.name} after red alert. Please call the family and facility now.", now)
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

    private suspend fun queueSms(to: String, body: String, now: Long) {
        val id = dao.insertOutbox(OutboxEntity(recipient = to, body = body, createdAt = now))
        val status = sms.send(to, body)
        dao.updateOutbox(OutboxEntity(id = id, recipient = to, body = body, createdAt = now, sentAt = System.currentTimeMillis(), status = status))
    }
}
