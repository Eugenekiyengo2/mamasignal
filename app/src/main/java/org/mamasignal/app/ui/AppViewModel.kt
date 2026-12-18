package org.mamasignal.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.mamasignal.app.security.PhotoStore
import org.mamasignal.app.auth.PinStore
import org.mamasignal.app.ble.BleCuffClient
import org.mamasignal.app.data.MamaDatabase
import org.mamasignal.app.data.MotherEntity
import org.mamasignal.app.data.ReadingEntity
import org.mamasignal.app.data.ReferralEntity
import org.mamasignal.app.data.ReferralStatus
import org.mamasignal.app.data.Repository
import org.mamasignal.app.sms.SmsSender
import org.mamasignal.app.sync.SyncClient
import org.mamasignal.app.sync.SyncOutcome
import org.mamasignal.app.sync.SyncSettings
import org.mamasignal.app.sync.SyncWorker
import org.mamasignal.app.voice.Voice
import org.mamasignal.core.AlertLevel
import org.mamasignal.core.Language
import org.mamasignal.core.Schedule
import org.mamasignal.core.Ui
import org.mamasignal.core.UiBook

data class MotherSummary(
    val mother: MotherEntity,
    val latest: ReadingEntity?,
    val level: AlertLevel,
    val treatedAfterLatest: Boolean,
    val gestationalWeeksNow: Int?,
    val daysSinceBirth: Int?,
    val nextDue: Long?,
    val overdue: Boolean,
    val openReferral: ReferralEntity?,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val db = MamaDatabase.get(app)
    val repo = Repository(db.dao(), SmsSender(app))
    val pins = PinStore(app)
    val cuff = BleCuffClient(app)
    val voice = Voice(app)
    val photos = PhotoStore(app)
    val sync = SyncSettings(app)
    private val prefs = app.getSharedPreferences("mamasignal_ui", 0)

    var signedIn by mutableStateOf(false)
    var language by mutableStateOf(Language.entries.find { it.code == prefs.getString("lang", "en") } ?: Language.ENGLISH)
        private set
    var syncStatus by mutableStateOf<String?>(null)
        private set

    fun chooseLanguage(l: Language) { language = l; prefs.edit().putString("lang", l.code).apply() }

    fun chooseWorkerLanguage(l: Language) { Tr.lang = l; prefs.edit().putString("ui_lang", l.code).apply() }

    fun uiCoverage(l: Language): Double = Tr.book.coverage(l)

    init {
        Tr.book = runCatching { app.assets.open("ui_translations.csv").bufferedReader().use { UiBook.fromCsv(it.readText()) } }.getOrDefault(UiBook())
        Tr.lang = Language.entries.find { it.code == prefs.getString("ui_lang", "en") } ?: Language.ENGLISH
        SyncWorker.schedule(app)
    }

    /** Sync now on screen (Settings). Background sync also runs every 15 minutes. */
    fun syncNow() = viewModelScope.launch {
        syncStatus = t(Ui.SYNCING)
        syncStatus = when (val r = SyncClient(db.dao(), sync).run()) {
            is SyncOutcome.Ok -> t(Ui.SYNC_OK, r.sent, r.receivedReferrals, r.facilities)
            is SyncOutcome.Failed -> t(Ui.SYNC_FAILED, r.message)
            SyncOutcome.NotConfigured -> t(Ui.SYNC_NOT_CONFIGURED)
        }
    }

    /** Push changes as soon as there is signal, e.g. after a red alert. */
    fun syncSoon() = SyncWorker.now(getApplication())

    val summaries: StateFlow<List<MotherSummary>> =
        combine(repo.mothers, repo.readings, repo.referrals) { mothers, readings, referrals ->
            val now = System.currentTimeMillis()
            mothers.map { m -> summarise(m, readings.filter { it.motherId == m.id }, referrals.filter { it.motherId == m.id }, now) }
                .sortedWith(compareBy<MotherSummary>({ -it.level.ordinal }, { !it.overdue }, { it.mother.name }))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    override fun onCleared() {
        voice.shutdown()
        cuff.disconnect()
    }

    companion object {
        fun summarise(m: MotherEntity, readings: List<ReadingEntity>, referrals: List<ReferralEntity>, now: Long): MotherSummary {
            val latest = readings.maxByOrNull { it.timestamp }
            val open = referrals.firstOrNull { it.isOpen }
            val treatedAfter = latest != null && referrals.any { it.status == ReferralStatus.TREATED && (it.treatedAt ?: 0) >= latest.timestamp }
            val latestLevel = latest?.let { AlertLevel.valueOf(it.level) }
            val level = when {
                open != null -> AlertLevel.RED
                latestLevel == AlertLevel.RED && treatedAfter -> AlertLevel.YELLOW
                else -> latestLevel ?: AlertLevel.GREEN
            }
            val due = Schedule.nextDue(
                lastReading = latest?.toCore(), lastLevel = latestLevel, highRisk = m.highRisk,
                deliveredAtMillis = m.deliveredAt,
                postpartumReadingTimes = readings.filter { it.postpartum }.map { it.timestamp }, nowMillis = now,
            )
            return MotherSummary(
                mother = m, latest = latest, level = level, treatedAfterLatest = treatedAfter,
                gestationalWeeksNow = if (m.deliveredAt == null) m.gestationalWeeksAt(now) else null,
                daysSinceBirth = m.deliveredAt?.let { ((now - it) / Schedule.DAY_MS).toInt() },
                nextDue = due, overdue = Schedule.isOverdue(due, now), openReferral = open,
            )
        }
    }
}
