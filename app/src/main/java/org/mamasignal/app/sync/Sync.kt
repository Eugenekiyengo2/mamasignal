package org.mamasignal.app.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mamasignal.app.data.ProfileJson
import org.mamasignal.core.Dob
import org.json.JSONArray
import org.json.JSONObject
import org.mamasignal.app.data.FacilityEntity
import org.mamasignal.app.data.MamaDao
import org.mamasignal.app.data.MamaDatabase
import org.mamasignal.app.data.ReferralStatus
import org.mamasignal.app.security.KeyVault
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/** Server address, device token (encrypted) and sync bookmarks. */
class SyncSettings(context: Context) {
    private val prefs = context.getSharedPreferences("mamasignal_sync", Context.MODE_PRIVATE)
    private val vault = KeyVault(context)

    var serverUrl: String
        get() = prefs.getString("url", "") ?: ""
        set(v) = prefs.edit().putString("url", v.trim().trimEnd('/')).apply()
    var token: String?
        get() = vault.getString("device_token")
        set(v) { if (v.isNullOrBlank()) vault.remove("device_token") else vault.putString("device_token", v.trim()) }
    var lastSeq: Int
        get() = prefs.getInt("seq", 0)
        set(v) = prefs.edit().putInt("seq", v).apply()
    var lastSyncAt: Long
        get() = prefs.getLong("at", 0)
        set(v) = prefs.edit().putLong("at", v).apply()
    var lastError: String?
        get() = prefs.getString("err", null)
        set(v) = prefs.edit().putString("err", v).apply()

    val configured: Boolean get() = serverUrl.startsWith("http") && !token.isNullOrBlank()
}

sealed interface SyncOutcome {
    data class Ok(val sent: Int, val receivedReferrals: Int, val facilities: Int) : SyncOutcome
    data class Failed(val message: String) : SyncOutcome
    data object NotConfigured : SyncOutcome
}

class SyncClient(private val dao: MamaDao, private val settings: SyncSettings) {

    suspend fun run(now: Long = System.currentTimeMillis()): SyncOutcome = withContext(Dispatchers.IO) {
        if (!settings.configured) return@withContext SyncOutcome.NotConfigured
        try {
            val mothers = dao.dirtyMothers()
            val readings = dao.dirtyReadings()
            val referrals = dao.dirtyReferrals()
            val all = dao.allMothers().associateBy { it.id }
            val readingUuid = dao.readingUuids().associate { it.id to it.uuid }

            val body = JSONObject()
                .put("since", settings.lastSeq)
                .put("mothers", JSONArray(mothers.map { m ->
                    JSONObject().put("uuid", m.uuid).put("name", m.name).put("firstName", m.firstName).put("surname", m.surname)
                        .put("idType", m.idType ?: JSONObject.NULL).put("idNumber", m.idNumber ?: JSONObject.NULL)
                        .put("age", m.ageYears).put("dob", m.dob?.let { Dob.iso(it) } ?: JSONObject.NULL).put("parish", m.parish)
                        .put("profile", m.profile?.let { ProfileJson.decode(it) }?.let { ProfileJson.encode(it) } ?: JSONObject.NULL)
                        .put("consentAt", m.consentAt ?: JSONObject.NULL)
                        .put("phone", m.phone ?: JSONObject.NULL).put("gaAtReg", m.gestationalWeeksAtRegistration)
                        .put("registeredAt", m.registeredAt).put("riskFactors", m.riskFactors).put("highRisk", m.highRisk)
                        .put("deliveredAt", m.deliveredAt ?: JSONObject.NULL).put("preventionReferred", m.preventionReferred)
                        .put("aspirin", m.aspirinStarted).put("calcium", m.calciumStarted)
                        .put("echisId", m.echisId ?: JSONObject.NULL).put("outcomes", m.outcomes ?: JSONObject.NULL)
                        .put("outcomeRecordedAt", m.outcomeRecordedAt ?: JSONObject.NULL).put("updatedAt", m.updatedAt)
                }))
                .put("readings", JSONArray(readings.mapNotNull { r ->
                    val mu = all[r.motherId]?.uuid ?: return@mapNotNull null
                    JSONObject().put("uuid", r.uuid).put("motherUuid", mu).put("timestamp", r.timestamp)
                        .put("ga", r.gestationalWeeks ?: JSONObject.NULL).put("sys", r.systolic).put("dia", r.diastolic)
                        .put("protein", r.protein).put("symptoms", r.symptoms).put("postpartum", r.postpartum)
                        .put("weightKg", r.weightKg ?: JSONObject.NULL)
                        .put("source", r.source).put("level", r.level).put("reasons", r.reasons).put("updatedAt", r.timestamp)
                }))
                .put("referrals", JSONArray(referrals.mapNotNull { f ->
                    val mu = all[f.motherId]?.uuid ?: return@mapNotNull null
                    val ru = readingUuid[f.readingId] ?: return@mapNotNull null
                    JSONObject().put("uuid", f.uuid).put("motherUuid", mu).put("readingUuid", ru)
                        .put("facilityId", f.facilityId ?: JSONObject.NULL).put("createdAt", f.createdAt)
                        .put("alertSentAt", f.alertSentAt ?: JSONObject.NULL).put("transportAt", f.transportBookedAt ?: JSONObject.NULL)
                        .put("arrivedAt", f.arrivedAt ?: JSONObject.NULL).put("treatedAt", f.treatedAt ?: JSONObject.NULL)
                        .put("escalatedAt", f.escalatedAt ?: JSONObject.NULL).put("treatment", f.treatment ?: JSONObject.NULL)
                        .put("updatedAt", f.updatedAt)
                }))

            val res = post("${settings.serverUrl}/api/sync", body.toString())

            mothers.forEach { dao.markMotherClean(it.uuid, it.updatedAt) }
            readings.forEach { dao.markReadingClean(it.uuid) }
            referrals.forEach { dao.markReferralClean(it.uuid, it.updatedAt) }

            val facilities = res.getJSONArray("facilities")
            if (facilities.length() > 0) {
                dao.upsertFacilities((0 until facilities.length()).map { i ->
                    val f = facilities.getJSONObject(i)
                    FacilityEntity(
                        f.getString("id"), f.getString("name"), f.getString("phone"), f.optDouble("distanceKm", 0.0),
                        f.getBoolean("hasMagnesiumSulfate"), f.getBoolean("hasAntihypertensives"), f.getBoolean("midwifeOnDuty"),
                    )
                })
            }
            val incoming = res.getJSONArray("referrals")
            for (i in 0 until incoming.length()) {
                val s = incoming.getJSONObject(i)
                val local = dao.referralByUuid(s.getString("uuid")) ?: continue
                fun t(k: String): Long? = if (s.isNull(k)) null else s.getLong(k)
                val merged = local.copy(
                    alertSentAt = local.alertSentAt ?: t("alertSentAt"),
                    transportBookedAt = local.transportBookedAt ?: t("transportAt"),
                    arrivedAt = local.arrivedAt ?: t("arrivedAt"),
                    treatedAt = local.treatedAt ?: t("treatedAt"),
                    escalatedAt = local.escalatedAt ?: t("escalatedAt"),
                    treatment = local.treatment ?: if (s.isNull("treatment")) null else s.getString("treatment"),
                    confirmedBy = if (s.isNull("confirmedBy")) local.confirmedBy else s.getString("confirmedBy"),
                )
                if (merged != local) dao.updateReferral(merged.copy(status = ReferralStatus.of(merged)))
            }
            settings.lastSeq = res.getInt("serverSeq")
            settings.lastSyncAt = now
            settings.lastError = null
            SyncOutcome.Ok(mothers.size + readings.size + referrals.size, incoming.length(), facilities.length())
        } catch (e: Exception) {
            val msg = e.message ?: e.javaClass.simpleName
            settings.lastError = msg
            SyncOutcome.Failed(msg)
        }
    }

    private fun post(url: String, json: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Authorization", "Bearer ${settings.token}")
            c.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val err = runCatching { JSONObject(text).getString("error") }.getOrDefault("HTTP $code")
                throw IllegalStateException(if (code == 401) "The server did not accept this phone's token." else err)
            }
            return JSONObject(text)
        } finally {
            c.disconnect()
        }
    }
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val client = SyncClient(MamaDatabase.get(applicationContext).dao(), SyncSettings(applicationContext))
        return when (client.run()) {
            is SyncOutcome.Ok, SyncOutcome.NotConfigured -> Result.success()
            is SyncOutcome.Failed -> Result.retry()
        }
    }

    companion object {
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** Every 15 minutes whenever the phone has a connection. */
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "mamasignal-sync", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(online).build(),
            )
        }

        /** As soon as there is a connection, e.g. right after a red alert. */
        fun now(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "mamasignal-sync-now", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online).build(),
            )
        }
    }
}
