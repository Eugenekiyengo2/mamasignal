@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package org.mamasignal.app.ui

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.mamasignal.app.BuildConfig
import org.mamasignal.app.auth.HealthWorker
import org.mamasignal.app.auth.PinResult
import org.mamasignal.app.ble.CuffState
import org.mamasignal.app.data.ReferralStatus
import org.mamasignal.app.data.ProfileJson
import org.mamasignal.core.Body
import org.mamasignal.core.AgeRange
import org.mamasignal.core.Country
import org.mamasignal.core.Dob
import org.mamasignal.core.Gestation
import org.mamasignal.core.IdCheck
import org.mamasignal.core.IdNumber
import org.mamasignal.core.IdType
import org.mamasignal.core.MotherSearch
import org.mamasignal.core.initials
import org.mamasignal.core.PersonName
import org.mamasignal.core.Phone
import org.mamasignal.core.PhoneCheck
import org.mamasignal.core.AlertEngine
import org.mamasignal.core.AlertLevel
import org.mamasignal.core.Language
import org.mamasignal.core.Outcome
import org.mamasignal.core.Phrase
import org.mamasignal.core.Protein
import org.mamasignal.core.Reading
import org.mamasignal.core.ReadingSource
import org.mamasignal.core.RiskFactor
import org.mamasignal.core.ScreeningResult
import org.mamasignal.core.StripReader
import org.mamasignal.core.Symptom
import org.mamasignal.core.Ui

internal fun rf(f: RiskFactor) = Tr.book.label(f, Tr.lang)
private fun oc(o: Outcome) = Tr.book.label(o, Tr.lang)
private val muted: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

@Composable
private fun Brand() = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Logo(44)
    Text(t(Ui.APP_NAME), color = Berry, fontWeight = FontWeight.Bold, fontSize = 22.sp)
}

/** Explains why a phone number was not accepted, or null if it was fine or left empty. */
internal fun phoneProblem(c: Country, check: PhoneCheck): String? = when (check) {
    is PhoneCheck.WrongLength -> t(Ui.PHONE_WRONG_LENGTH, c.label, check.expected, c.prefix)
    PhoneCheck.WrongStart -> t(Ui.PHONE_WRONG_START, c.label, c.starts.joinToString(" / "))
    else -> null
}

@Composable
internal fun Section(title: String) = Text(title, style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.padding(top = 14.dp))

@Composable
internal fun Note(text: String, color: Color? = null) = Text(text, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp), color = color ?: InkMuted)

// ---------- Setup and sign-in ----------

@Composable
fun SetupScreen(vm: AppViewModel) {
    var id by remember { mutableStateOf("") }
    var first by remember { mutableStateOf("") }
    var surname by remember { mutableStateOf("") }
    var country by remember { mutableStateOf(Country.UGANDA) }
    var phone by remember { mutableStateOf("") }
    var supCountry by remember { mutableStateOf(Country.UGANDA) }
    var supervisor by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Brand()
        Text(t(Ui.SETUP_TITLE), fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(t(Ui.SETUP_INTRO))
        LanguagePicker(t(Ui.LANGUAGE_FOR_WORKER), Tr.lang, { vm.chooseWorkerLanguage(it) }) { l -> vm.uiCoverage(l) }
        OutlinedTextField(id, { id = it }, label = { Text(t(Ui.WORKER_ID)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        NameFields(first, { first = it }, surname, { surname = it })
        PhoneField(t(Ui.YOUR_PHONE), country, { country = it }, phone, { phone = it })
        PhoneField(t(Ui.SUPERVISOR_PHONE), supCountry, { supCountry = it }, supervisor, { supervisor = it })
        OutlinedTextField(pin, { v -> if (v.length <= 4 && v.all { it.isDigit() }) pin = v }, label = { Text(t(Ui.CHOOSE_PIN)) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(pin2, { v -> if (v.length <= 4 && v.all { it.isDigit() }) pin2 = v }, label = { Text(t(Ui.REPEAT_PIN)) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = Red) }
        Button(onClick = {
            val mine = Phone.check(country, phone)
            val sup = Phone.check(supCountry, supervisor)
            error = when {
                id.isBlank() || first.isBlank() || surname.isBlank() -> t(Ui.FILL_EVERY_FIELD)
                !PersonName.isValid(first) || !PersonName.isValid(surname) -> t(Ui.NAME_LETTERS_ONLY)
                mine == PhoneCheck.Empty || sup == PhoneCheck.Empty -> t(Ui.PHONE_REQUIRED)
                mine !is PhoneCheck.Ok -> phoneProblem(country, mine)
                sup !is PhoneCheck.Ok -> phoneProblem(supCountry, sup)
                pin.length != 4 -> t(Ui.PIN_FOUR_DIGITS)
                pin != pin2 -> t(Ui.PINS_DIFFER)
                else -> null
            }
            if (error == null && mine is PhoneCheck.Ok && sup is PhoneCheck.Ok) {
                vm.pins.setUp(HealthWorker(id.trim(), PersonName.full(first, surname), mine.e164, sup.e164), pin)
                vm.signedIn = true
            }
        }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(t(Ui.SAVE_AND_START)) }
    }
}

@Composable
fun SignInScreen(vm: AppViewModel) {
    val worker = vm.pins.worker
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Brand()
        Spacer(Modifier.height(24.dp))
        Text(t(Ui.SIGN_IN), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("${worker?.name ?: ""} · ${worker?.id ?: ""}", color = muted)
        Spacer(Modifier.height(24.dp))
        Text(t(Ui.ENTER_PIN), fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterHorizontally))
        Row(Modifier.align(Alignment.CenterHorizontally).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(4) { i -> Text(if (i < pin.length) "●" else "○", color = Berry, fontSize = 24.sp) }
        }
        error?.let { Text(it, color = Red, modifier = Modifier.align(Alignment.CenterHorizontally)) }
        Spacer(Modifier.weight(1f))
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫").chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { k ->
                    if (k.isEmpty()) Spacer(Modifier.weight(1f)) else FilledTonalButton(
                        onClick = {
                            error = null
                            if (k == "⌫") pin = pin.dropLast(1)
                            else if (pin.length < 4) {
                                pin += k
                                if (pin.length == 4) {
                                    when (val r = vm.pins.verify(pin)) {
                                        PinResult.Ok -> vm.signedIn = true
                                        is PinResult.Wrong -> error = if (r.attemptsBeforeLock > 0) t(Ui.WRONG_PIN_TRIES_LEFT, r.attemptsBeforeLock) else t(Ui.WRONG_PIN)
                                        is PinResult.Locked -> error = t(Ui.LOCKED_MINUTES, r.minutes)
                                    }
                                    pin = ""
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text(k, fontSize = 22.sp) }
                }
            }
        }
    }
}

// ---------- Mothers list ----------

@Composable
fun MothersScreen(vm: AppViewModel, onOpen: (Long) -> Unit, onRegister: () -> Unit, onFacilities: () -> Unit, onSettings: () -> Unit) {
    val all by vm.summaries.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val list = remember(all, query) {
        all.filter { s -> MotherSearch.matches(query, s.mother.name, s.mother.parish, s.mother.phone, s.mother.idNumber, s.mother.echisId) }
    }
    Scaffold(topBar = {
        Bar(t(Ui.APP_NAME), actions = {
            TextButton(onClick = onFacilities) { Text(t(Ui.FACILITIES)) }
            TextButton(onClick = onSettings) { Text(t(Ui.SETTINGS)) }
        })
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(t(Ui.WORKER_ROLE, vm.pins.worker?.name ?: ""), color = muted)
                Text(t(Ui.MY_MOTHERS), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    Pill(t(Ui.COUNT_RED, all.count { it.level == AlertLevel.RED }), Red, AlertLevel.RED.tint())
                    Pill(t(Ui.COUNT_YELLOW, all.count { it.level == AlertLevel.YELLOW }), Amber, AlertLevel.YELLOW.tint())
                    Pill(t(Ui.COUNT_GREEN, all.count { it.level == AlertLevel.GREEN }), Green, AlertLevel.GREEN.tint())
                    Pill(t(Ui.COUNT_OVERDUE, all.count { it.overdue }), Berry, Blush)
                }
                Button(onClick = onRegister, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(t(Ui.REGISTER_MOTHER)) }
                if (all.isNotEmpty()) OutlinedTextField(
                    query, { query = it.take(40) },
                    label = { Text(t(Ui.SEARCH_MOTHERS)) }, singleLine = true,
                    trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text(t(Ui.CLEAR)) } },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            if (all.isEmpty()) item { Text(t(Ui.NO_MOTHERS), modifier = Modifier.padding(top = 24.dp)) }
            else if (list.isEmpty()) item { Text(t(Ui.NO_MATCHES, query.trim()), modifier = Modifier.padding(top = 16.dp)) }
            items(list, key = { it.mother.id }) { s ->
                OutlinedCard(onClick = { onOpen(s.mother.id) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Avatar(null, initials(s.mother.firstName, s.mother.surname, s.mother.name), 46, ring = s.level.color())
                        Column(Modifier.weight(1f)) {
                            Text(s.mother.name, style = MaterialTheme.typography.titleMedium, color = Ink)
                            val stage = s.daysSinceBirth?.let { t(Ui.DAY_AFTER_BIRTH, it) } ?: t(Ui.WEEKS, s.gestationalWeeksNow)
                            val next = s.nextDue?.let { " · " + t(Ui.NEXT_CHECK, fmtDate(it)) } ?: ""
                            Text("$stage · ${s.mother.parish}$next", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (s.mother.demo) Pill(t(Ui.SAMPLE_TAG), Berry, Blush)
                            if (s.mother.highRisk) Pill(t(Ui.HIGH_RISK_TAG), Red, AlertLevel.RED.tint())
                            if (s.overdue) Pill(t(Ui.OVERDUE_TAG), Amber, AlertLevel.YELLOW.tint())
                        }
                    }
                }
            }
        }
    }
}

// ---------- Registration ----------

private val TICKABLE = RiskFactor.entries.filter { it != RiskFactor.TEENAGER && it != RiskFactor.AGE_40_OR_OVER }

@Composable
fun RegisterScreen(vm: AppViewModel, onBack: () -> Unit, onOpen: (Long) -> Unit, onCheck: (Long) -> Unit) {
    val scope = rememberCoroutineScope()
    val form = remember { MotherForm() }
    var consent by remember { mutableStateOf(false) }
    var ticked by remember { mutableStateOf(setOf<RiskFactor>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<Pair<Long, ScreeningResult>?>(null) }
    var referred by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    Scaffold(topBar = { Bar(t(Ui.REGISTER_MOTHER), onBack) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val done = result
            if (done != null) {
                val (id, s) = done
                LevelBanner(
                    if (s.highRisk) AlertLevel.RED else AlertLevel.GREEN,
                    if (s.highRisk) t(Ui.HIGH_RISK_TITLE) else t(Ui.STANDARD_RISK_TITLE),
                    if (s.highRisk) listOf(t(Ui.RISK_FACTORS_LIST, s.factors.joinToString { rf(it) }), t(Ui.PREVENTION_ADVICE), t(Ui.HIGH_RISK_SCHEDULE))
                    else listOf(t(Ui.STANDARD_SCHEDULE)),
                )
                if (s.highRisk) {
                    TellHer(vm, Phrase.PREVENTION_REFERRAL)
                    Button(enabled = !referred, onClick = { scope.launch { vm.repo.setPrevention(id, referred = true); referred = true } }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (referred) t(Ui.PREVENTION_RECORDED) else t(Ui.RECORD_PREVENTION))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { onOpen(id) }, modifier = Modifier.weight(1f)) { Text(t(Ui.OPEN_RECORD)) }
                    Button(onClick = { onCheck(id) }, modifier = Modifier.weight(1f)) { Text(t(Ui.FIRST_CHECK_NOW)) }
                }
            } else {
                FormCard(t(Ui.CONSENT_TITLE)) {
                    Text(t(Ui.CONSENT_SCRIPT), style = MaterialTheme.typography.bodyMedium, color = Ink,
                        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(CanvasBg).padding(12.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { consent = !consent },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(consent, { consent = it })
                        Text(t(Ui.CONSENT_AGREED), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
                MotherFormFields(form)
                FormCard(t(Ui.RISK_SCREENING)) {
                    Note(t(Ui.TICK_ALL))
                    Column {
                        TICKABLE.forEach { f ->
                            Row(
                                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                                    .clickable { ticked = if (f in ticked) ticked - f else ticked + f }.padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(f in ticked, { on -> ticked = if (on) ticked + f else ticked - f })
                                Text(rf(f), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                error?.let { Text(it, color = Red) }
                Button(enabled = !saving, onClick = {
                    error = if (!consent) t(Ui.CONSENT_NEEDED) else form.problem()
                    if (error == null) {
                        val c = form.checked()
                        val w = c.weeks
                        // One tap, one mother: the button stays off until saving has finished.
                        if (w != null) { saving = true; scope.launch {
                            try {
                                val twin = vm.repo.findByIdNumber(c.idType, c.idNumber)
                                if (twin != null) error = t(Ui.ID_ALREADY_REGISTERED, twin.name)
                                else result = vm.repo.register(form.first, form.surname, c.age, form.parish, c.phone, w, ticked, form.echis, c.idType, c.idNumber, dob = c.dob, consentBy = vm.pins.worker?.id)
                            } finally { saving = false }
                        } }
                    }
                }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(t(Ui.SAVE_AND_SCREEN)) }
            }
        }
    }
}

// ---------- Edit her details ----------

@Composable
fun EditMotherScreen(vm: AppViewModel, id: Long, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val mother by remember(id) { vm.repo.mother(id) }.collectAsStateWithLifecycle(null)
    val m = mother ?: return
    val now = remember { System.currentTimeMillis() }
    val pregnant = m.deliveredAt == null
    val form = remember(m.id) { MotherForm(m, if (pregnant) m.gestationalWeeksAt(now).coerceIn(Gestation.MIN, Gestation.MAX) else null) }
    var error by remember { mutableStateOf<String?>(null) }
    Scaffold(topBar = { Bar(t(Ui.EDIT_DETAILS), onDone) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MotherFormFields(form, showWeeks = pregnant, weeksLabel = t(Ui.WEEKS_PREGNANT_NOW))
            error?.let { Text(it, color = Red) }
            Button(onClick = {
                error = form.problem(needWeeks = pregnant)
                if (error == null) {
                    val c = form.checked()
                    scope.launch {
                        val twin = vm.repo.findByIdNumber(c.idType, c.idNumber)
                        if (twin != null && twin.id != m.id) error = t(Ui.ID_ALREADY_REGISTERED, twin.name)
                        else {
                            vm.repo.updateDetails(m.id, form.first, form.surname, c.age, c.weeks, form.parish, c.phone, form.echis, c.idType, c.idNumber, dob = c.dob)
                            onDone()
                        }
                    }
                }
            }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(t(Ui.SAVE_CHANGES)) }
        }
    }
}

// ---------- Mother record ----------

@Composable
fun MotherScreen(vm: AppViewModel, id: Long, onBack: () -> Unit, onCheck: () -> Unit, onReferral: (Long) -> Unit, onEdit: () -> Unit, onProfile: () -> Unit) {
    val scope = rememberCoroutineScope()
    val mother by remember(id) { vm.repo.mother(id) }.collectAsStateWithLifecycle(null)
    val readings by remember(id) { vm.repo.readingsFor(id) }.collectAsStateWithLifecycle(emptyList())
    val referrals by vm.repo.referrals.collectAsStateWithLifecycle(emptyList())
    var outcomeOpen by remember { mutableStateOf(false) }
    val m = mother ?: return
    val s = AppViewModel.summarise(m, readings, referrals.filter { it.motherId == id }, System.currentTimeMillis())
    val outcomes = Outcome.parse(m.outcomes)

    Scaffold(topBar = { Bar(m.name, onBack, actions = { TextButton(onClick = onEdit) { Text(t(Ui.EDIT_DETAILS)) } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val stage = s.daysSinceBirth?.let { t(Ui.GAVE_BIRTH_DAYS_AGO, it) } ?: t(Ui.WEEKS_PREGNANT_N, s.gestationalWeeksNow)
            val ageText = m.dob?.let { t(Ui.BORN_SHOWN, fmtDob(it), Dob.ageOn(it, System.currentTimeMillis())) } ?: t(Ui.AGE_YEARS, m.ageYears)
            MotherHeader(vm, m, s.level, stage, ageText, onProfile)
            m.echisId?.let { Note(t(Ui.ECHIS_ID_SHOWN, it)) }
            m.phone?.let { Note(t(Ui.PHONE_SHOWN, Phone.pretty(it))) }
            m.consentAt?.let { Note(t(Ui.CONSENT_SHOWN, fmtDate(it))) }
            val idType = m.idType?.let { n -> IdType.entries.find { it.name == n } }
            if (idType != null && idType != IdType.NONE && m.idNumber != null) Note(t(Ui.ID_SHOWN, idTypeText(idType), m.idNumber))
            else if (idType == IdType.NONE) Note(idTypeText(IdType.NONE))
            val title = when {
                s.openReferral != null -> t(Ui.STATUS_REFERRAL_OPEN)
                s.treatedAfterLatest && s.level == AlertLevel.YELLOW -> t(Ui.STATUS_TREATED)
                s.level == AlertLevel.RED -> t(Ui.STATUS_RED)
                s.level == AlertLevel.YELLOW -> t(Ui.STATUS_YELLOW)
                else -> t(Ui.STATUS_GREEN)
            }
            val l = s.latest
            LevelBanner(
                s.level, title, l?.reasonList ?: emptyList(),
                l?.let { t(Ui.LAST_CHECK, fmtDate(it.timestamp), "${it.systolic}/${it.diastolic}", Protein.valueOf(it.protein).label) },
            )
            if (l != null && l.reasonList.isNotEmpty() && Tr.lang != Language.ENGLISH) Note(t(Ui.REASONS_IN_ENGLISH))
            s.openReferral?.let { r -> Button(onClick = { onReferral(r.id) }, modifier = Modifier.fillMaxWidth()) { Text(t(Ui.FOLLOW_REFERRAL)) } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onCheck, modifier = Modifier.weight(1f).height(50.dp)) { Text(if (m.deliveredAt != null) t(Ui.AFTER_BIRTH_CHECK) else t(Ui.NEW_CHECK)) }
                OutlinedButton(onClick = { outcomeOpen = true }, modifier = Modifier.weight(1f).height(50.dp)) {
                    Text(if (m.deliveredAt == null) t(Ui.RECORD_BIRTH) else t(Ui.RECORD_OUTCOME))
                }
            }
            s.nextDue?.let { due ->
                Text(
                    t(Ui.NEXT_CHECK_DUE, fmtDate(due)) + if (s.overdue) " " + t(Ui.OVERDUE_SUFFIX) else "",
                    fontWeight = FontWeight.SemiBold, color = if (s.overdue) Amber else MaterialTheme.colorScheme.onSurface,
                )
            }

            if (m.deliveredAt != null) {
                Section(t(Ui.OUTCOME))
                if (outcomes.isEmpty()) Text(t(Ui.OUTCOME_NOT_RECORDED), color = Amber) else outcomes.forEach { Text("• " + oc(it)) }
                Section(t(Ui.AFTER_BIRTH_CHECKS))
                Text(t(Ui.AFTER_BIRTH_CHECKS_TEXT))
            }

            Section(t(Ui.BP_TREND))
            TrendChart(readings)

            Section(t(Ui.PREVENTION))
            if (m.highRisk) {
                Text(t(Ui.HIGH_RISK_FACTORS, m.factors.joinToString { rf(it) }))
                PreventionRow(t(Ui.REFERRED_ASPIRIN_CALCIUM), m.preventionReferred) { v -> scope.launch { vm.repo.setPrevention(id, referred = v) } }
                PreventionRow(t(Ui.ASPIRIN_STARTED), m.aspirinStarted) { v -> scope.launch { vm.repo.setPrevention(id, aspirin = v) } }
                PreventionRow(t(Ui.CALCIUM_STARTED), m.calciumStarted) { v -> scope.launch { vm.repo.setPrevention(id, calcium = v) } }
                Note(t(Ui.NEVER_PRESCRIBES))
            } else {
                Text(t(Ui.STANDARD_RISK_NO_MEDICINE))
            }

            Section(t(Ui.CHECK_HISTORY))
            readings.reversed().forEach { r ->
                Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Dot(AlertLevel.valueOf(r.level), 12)
                    Column {
                        val stageText = if (r.postpartum) t(Ui.AFTER_BIRTH) else t(Ui.WEEKS, r.gestationalWeeks)
                        Text("${r.systolic}/${r.diastolic} · ${t(Ui.URINE, Protein.valueOf(r.protein).label)} · $stageText · ${fmtDate(r.timestamp)}")
                        Note(if (r.source == ReadingSource.BLUETOOTH.name) t(Ui.FROM_CUFF) else t(Ui.BY_HAND))
                    }
                }
            }
        }
    }
    if (outcomeOpen) OutcomeDialog(
        title = if (m.deliveredAt == null) t(Ui.RECORD_BIRTH_TITLE) else t(Ui.RECORD_OUTCOME),
        already = outcomes,
        onDismiss = { outcomeOpen = false },
    ) { chosen ->
        outcomeOpen = false
        scope.launch { vm.repo.recordBirthAndOutcome(id, chosen); vm.syncSoon() }
    }
}

@Composable
private fun PreventionRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, { onChange(it) })
        Text(label)
    }
}

@Composable
private fun OutcomeDialog(title: String, already: Set<Outcome>, onDismiss: () -> Unit, onSave: (Set<Outcome>) -> Unit) {
    var chosen by remember { mutableStateOf(already) }
    var err by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(t(Ui.RECORD_BIRTH_TEXT))
                Outcome.entries.forEach { o ->
                    Row(Modifier.fillMaxWidth().clickable { chosen = if (o in chosen) chosen - o else chosen + o }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(o in chosen, { on -> chosen = if (on) chosen + o else chosen - o })
                        Text(oc(o))
                    }
                }
                if (err) Text(t(Ui.PICK_ONE_OUTCOME), color = Red)
            }
        },
        confirmButton = { TextButton(onClick = { if (chosen.isEmpty()) err = true else onSave(chosen) }) { Text(t(Ui.SAVE)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t(Ui.CANCEL)) } },
    )
}

// ---------- Check-up ----------

@Composable
fun CheckScreen(vm: AppViewModel, motherId: Long, onBack: () -> Unit, onDone: (Long?) -> Unit) {
    val scope = rememberCoroutineScope()
    val mother by remember(motherId) { vm.repo.mother(motherId) }.collectAsStateWithLifecycle(null)
    val history by remember(motherId) { vm.repo.readingsFor(motherId) }.collectAsStateWithLifecycle(emptyList())
    val cuffState by vm.cuff.state.collectAsStateWithLifecycle()
    val measured by vm.cuff.measurements.collectAsStateWithLifecycle()
    var step by remember { mutableIntStateOf(0) }
    var manual by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var showManual by remember { mutableStateOf(false) }
    var protein by remember { mutableStateOf<Protein?>(null) }
    var strip by remember { mutableStateOf<StripReader.Result?>(null) }
    var symptoms by remember { mutableStateOf(setOf<Symptom>()) }
    var saving by remember { mutableStateOf(false) }
    var weightHalfKg by remember { mutableStateOf<Int?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        if (bmp != null) {
            val px = IntArray(bmp.width * bmp.height)
            bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
            val r = StripReader.read(px, bmp.width, bmp.height)
            strip = r
            if (r.suggestion != null && protein == null) protein = r.suggestion
        }
    }
    DisposableEffect(Unit) {
        vm.cuff.clearMeasurement()
        onDispose { vm.cuff.disconnect() }
    }
    val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) vm.cuff.connect()
    }
    val m = mother ?: return
    val speak = vm.languageFor(m)
    val lastWeight = history.lastOrNull { it.weightKg != null }?.weightKg ?: ProfileJson.decode(m.profile).weightKg
    val postpartum = m.deliveredAt != null
    val fromCuff = measured
    val bp: Pair<Int, Int>? = if (fromCuff != null) fromCuff.systolic to fromCuff.diastolic else manual
    val source = if (fromCuff != null) ReadingSource.BLUETOOTH else ReadingSource.MANUAL
    val titles = listOf(t(Ui.STEP_BP), t(Ui.STEP_URINE), t(Ui.STEP_DANGER), t(Ui.STEP_RESULT))

    Scaffold(topBar = { Bar(titles[step], onBack) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LinearProgressIndicator(progress = { (step + 1) / 4f }, modifier = Modifier.fillMaxWidth())
            Text(m.name, fontWeight = FontWeight.SemiBold)
            when (step) {
                0 -> {
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(t(Ui.FROM_CUFF), fontWeight = FontWeight.Bold)
                            Text(
                                when (val c = cuffState) {
                                    CuffState.Idle -> t(Ui.CUFF_IDLE)
                                    CuffState.Scanning -> t(Ui.CUFF_SCANNING)
                                    is CuffState.Connecting -> t(Ui.CUFF_CONNECTING, c.name)
                                    is CuffState.Ready -> t(Ui.CUFF_READY, c.name)
                                    is CuffState.Error -> c.message
                                }
                            )
                            Button(onClick = { permLauncher.launch(perms) }, modifier = Modifier.fillMaxWidth()) { Text(t(Ui.CONNECT_CUFF)) }
                            if (BuildConfig.DEBUG) OutlinedButton(onClick = { vm.cuff.simulate(146, 95) }, modifier = Modifier.fillMaxWidth()) { Text(t(Ui.SIMULATE_READING)) }
                        }
                    }
                    if (bp != null) {
                        Text(t(Ui.MMHG, "${bp.first}/${bp.second}"), fontSize = 44.sp, fontWeight = FontWeight.Bold)
                        Text(if (source == ReadingSource.BLUETOOTH) t(Ui.RECEIVED_FROM_CUFF) else t(Ui.MANUAL_UNVERIFIED), color = muted)
                        if (fromCuff != null && (fromCuff.bodyMovement || fromCuff.irregularPulse)) Text(t(Ui.CUFF_MOVEMENT), color = Amber)
                    }
                    TextButton(onClick = { showManual = true }) { Text(t(Ui.CUFF_NOT_WORKING)) }
                    Button(enabled = bp != null, onClick = { step = 1 }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(t(Ui.NEXT_URINE)) }
                }
                1 -> {
                    Text(t(Ui.STRIP_INSTRUCTIONS))
                    OutlinedButton(onClick = { runCatching { camera.launch(null) } }, modifier = Modifier.fillMaxWidth()) { Text(t(Ui.PHOTOGRAPH_STRIP)) }
                    Note(t(Ui.PHOTO_TIPS))
                    strip?.let { r ->
                        val (cr, cg, cb) = r.averageRgb
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Canvas(Modifier.size(44.dp)) { drawRect(Color(cr, cg, cb)) }
                            Text(
                                when (r.problem) {
                                    StripReader.Problem.TOO_DARK -> t(Ui.STRIP_TOO_DARK)
                                    StripReader.Problem.GLARE_OR_WASHED_OUT -> t(Ui.STRIP_GLARE)
                                    StripReader.Problem.NOT_A_PAD_COLOUR -> t(Ui.STRIP_NOT_PAD)
                                    null -> t(Ui.STRIP_SUGGESTION, r.suggestion?.label ?: "", (r.confidence * 100).toInt())
                                },
                                color = if (r.problem != null) Red else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Protein.entries.forEach { p -> FilterChip(selected = protein == p, onClick = { protein = p }, label = { Text(p.label, fontSize = 16.sp) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { step = 0 }, modifier = Modifier.weight(1f)) { Text(t(Ui.BACK)) }
                        Button(enabled = protein != null, onClick = { step = 2 }, modifier = Modifier.weight(1f)) { Text(t(Ui.NEXT_DANGER)) }
                    }
                }
                2 -> {
                    Text(t(Ui.ASK_EACH_QUESTION, speak.displayName))
                    Symptom.entries.filter { !(it.pregnancyOnly && postpartum) }.forEach { s ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            val pt = vm.voice.text(Phrase.forSymptom(s), speak)
                            Text(pt.text)
                            if (pt.language != Language.ENGLISH) Note(s.question)
                            if (pt.isFallback) Note(t(Ui.NOT_TRANSLATED, speak.displayName), Amber)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { vm.voice.say(Phrase.forSymptom(s), speak) }) { Text(t(Ui.PLAY)) }
                                Spacer(Modifier.weight(1f))
                                FilterChip(selected = s in symptoms, onClick = { symptoms = symptoms + s }, label = { Text(t(Ui.YES)) })
                                FilterChip(selected = s !in symptoms, onClick = { symptoms = symptoms - s }, label = { Text(t(Ui.NO)) })
                            }
                            HorizontalDivider()
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { step = 1 }, modifier = Modifier.weight(1f)) { Text(t(Ui.BACK)) }
                        Button(onClick = { step = 3 }, modifier = Modifier.weight(1f)) { Text(t(Ui.SEE_RESULT)) }
                    }
                }
                else -> {
                    if (bp != null) {
                        val now = System.currentTimeMillis()
                        val reading = Reading(now, if (postpartum) null else m.gestationalWeeksAt(now), bp.first, bp.second, protein ?: Protein.NEGATIVE, symptoms, postpartum, source)
                        val a = AlertEngine.assess(history.map { it.toCore() }, reading)
                        val action = when (a.level) {
                            AlertLevel.RED -> t(Ui.ACTION_RED)
                            AlertLevel.YELLOW -> t(Ui.ACTION_YELLOW)
                            AlertLevel.GREEN -> t(Ui.ACTION_GREEN)
                        }
                        val heading = when (a.level) {
                            AlertLevel.RED -> t(Ui.RESULT_RED_TITLE)
                            AlertLevel.YELLOW -> t(Ui.RESULT_YELLOW_TITLE)
                            AlertLevel.GREEN -> t(Ui.RESULT_GREEN_TITLE)
                        }
                        Text("${bp.first}/${bp.second} · ${t(Ui.URINE, reading.protein.label)}", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        LevelBanner(a.level, heading, a.reasons.map { it.text }, t(Ui.WHAT_TO_DO, action))
                        if (a.reasons.isNotEmpty() && Tr.lang != Language.ENGLISH) Note(t(Ui.REASONS_IN_ENGLISH))
                        TellHer(vm, Phrase.forResult(a.level), speak)
                        if (a.level != AlertLevel.GREEN) TellHer(vm, Phrase.DANGER_SIGNS_ADVICE, speak)
                        WheelField(
                            t(Ui.WEIGHT_TODAY), t(Ui.HOW_HEAVY), weightHalfKg, (Body.WEIGHT_KG.first * 2)..(Body.WEIGHT_KG.last * 2),
                            ((lastWeight ?: 60.0) * 2).toInt(), { t(Ui.KG_N, if (it % 2 == 0) (it / 2).toString() else (it / 2.0).toString()) },
                            { weightHalfKg = it }, Modifier.fillMaxWidth(), help = t(Ui.SCALE_ONLY),
                        )
                        val w = weightHalfKg?.let { it / 2.0 }
                        if (w != null && lastWeight != null && w != lastWeight) {
                            val diff = w - lastWeight
                            Note(t(Ui.WEIGHT_CHANGE, (if (diff > 0) "+" else "") + String.format(java.util.Locale.US, "%.1f", diff)))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { step = 2 }, modifier = Modifier.weight(1f)) { Text(t(Ui.BACK)) }
                            Button(enabled = !saving, onClick = {
                                saving = true
                                scope.launch {
                                    val res = vm.repo.saveCheck(motherId, reading, weightHalfKg?.let { it / 2.0 })
                                    vm.syncSoon()
                                    onDone(res.referralId)
                                }
                            }, modifier = Modifier.weight(1f)) { Text(if (a.level == AlertLevel.RED) t(Ui.SAVE_AND_REFER) else t(Ui.SAVE_CHECK)) }
                        }
                    }
                }
            }
        }
    }
    if (showManual) ManualBpDialog(onDismiss = { showManual = false }, onSave = { v -> manual = v; vm.cuff.clearMeasurement(); showManual = false })
}

@Composable
private fun ManualBpDialog(onDismiss: () -> Unit, onSave: (Pair<Int, Int>) -> Unit) {
    var sys by remember { mutableStateOf("") }
    var dia by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t(Ui.ENTER_BY_HAND)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t(Ui.MANUAL_WARNING))
                OutlinedTextField(sys, { v -> sys = v.filter { it.isDigit() }.take(3) }, label = { Text(t(Ui.SYSTOLIC)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(dia, { v -> dia = v.filter { it.isDigit() }.take(3) }, label = { Text(t(Ui.DIASTOLIC)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                err?.let { Text(it, color = Red) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val s = sys.toIntOrNull()
                val d = dia.toIntOrNull()
                if (s == null || d == null || s !in 50..300 || d !in 20..200 || s <= d) err = t(Ui.CHECK_NUMBERS) else onSave(s to d)
            }) { Text(t(Ui.USE_READING)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t(Ui.CANCEL)) } },
    )
}

// ---------- Referral ----------

@Composable
fun ReferralScreen(vm: AppViewModel, referralId: Long, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val referral by remember(referralId) { vm.repo.referral(referralId) }.collectAsStateWithLifecycle(null)
    val facilities by vm.repo.facilities.collectAsStateWithLifecycle(emptyList())
    var treatOpen by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        val w = vm.pins.worker
        scope.launch { try { vm.repo.sendAlert(referralId, w?.name ?: "", w?.phone ?: ""); vm.syncSoon() } finally { sending = false } }
    }
    val r = referral ?: return
    val mother by remember(r.motherId) { vm.repo.mother(r.motherId) }.collectAsStateWithLifecycle(null)

    Scaffold(topBar = { Bar(t(Ui.REFERRAL), onBack) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LevelBanner(AlertLevel.RED, t(Ui.RED_ALERT), listOfNotNull(mother?.name))
            if (r.alertSentAt == null) {
                Section(t(Ui.CHOOSE_FACILITY))
                Note(t(Ui.ONLY_READY_FACILITIES))
                facilities.forEach { f ->
                    val ready = f.toCore().readyToTreat
                    Row(Modifier.fillMaxWidth().clickable(enabled = ready) { scope.launch { vm.repo.chooseFacility(r.id, f.id) } }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = r.facilityId == f.id, enabled = ready, onClick = { scope.launch { vm.repo.chooseFacility(r.id, f.id) } })
                        Column {
                            Text("${f.name} · ${t(Ui.KM, f.distanceKm.toInt())}", fontWeight = FontWeight.SemiBold)
                            Text(
                                listOf(
                                    if (f.hasMagnesiumSulfate) t(Ui.HAS_MGSO4) else t(Ui.NO_MGSO4),
                                    if (f.hasAntihypertensives) t(Ui.HAS_BP_MEDICINE) else t(Ui.NO_BP_MEDICINE),
                                    if (f.midwifeOnDuty) t(Ui.MIDWIFE_ON_DUTY) else t(Ui.NO_MIDWIFE),
                                ).joinToString(" · "),
                                fontSize = 13.sp, color = if (ready) Green else Red,
                            )
                        }
                    }
                }
                Button(enabled = r.facilityId != null && !sending, onClick = { sending = true; smsLauncher.launch(Manifest.permission.SEND_SMS) }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(t(Ui.SEND_ALERT)) }
            } else {
                val f = facilities.find { it.id == r.facilityId }
                Text(t(Ui.GOING_TO, f?.name ?: ""), fontWeight = FontWeight.SemiBold)
                f?.let { Text(t(Ui.FACILITY_PHONE, it.phone)) }
            }

            Section(t(Ui.PROGRESS))
            listOf(
                t(Ui.ALERT_SENT) to r.alertSentAt,
                t(Ui.TRANSPORT_BOOKED) to r.transportBookedAt,
                t(Ui.ARRIVED) to r.arrivedAt,
                t(Ui.TREATMENT_CONFIRMED) to r.treatedAt,
            ).forEach { (label, time) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Dot(if (time != null) AlertLevel.GREEN else AlertLevel.YELLOW, 12)
                    Text(label + (time?.let { " · ${fmtTime(it)}" } ?: ""))
                }
            }
            r.escalatedAt?.let { Text(t(Ui.ESCALATED_AT, fmtTime(it)), color = Red, fontWeight = FontWeight.SemiBold) }

            if (r.alertSentAt != null && r.status != ReferralStatus.TREATED) {
                if (r.transportBookedAt == null) Button(onClick = { scope.launch { vm.repo.markTransport(r.id); vm.syncSoon() } }, modifier = Modifier.fillMaxWidth()) { Text(t(Ui.TRANSPORT_BOOKED)) }
                if (r.arrivedAt == null) OutlinedButton(onClick = { scope.launch { vm.repo.markArrived(r.id); vm.syncSoon() } }, modifier = Modifier.fillMaxWidth()) { Text(t(Ui.FACILITY_CONFIRMED_ARRIVAL)) }
                else Button(onClick = { treatOpen = true }, modifier = Modifier.fillMaxWidth()) { Text(t(Ui.FACILITY_CONFIRMED_TREATMENT)) }
                if (r.escalatedAt == null) OutlinedButton(enabled = !sending, onClick = { sending = true; scope.launch { try { vm.repo.escalate(r.id, vm.pins.worker?.supervisorPhone ?: ""); vm.syncSoon() } finally { sending = false } } }, modifier = Modifier.fillMaxWidth()) { Text(t(Ui.ALERT_SUPERVISOR)) }
                Note(t(Ui.FACILITY_CONFIRMS_HELP))
            }
            r.treatment?.let { tx ->
                val by = when (r.confirmedBy) { "facility" -> t(Ui.CONFIRMED_BY_FACILITY); null -> null; else -> t(Ui.RECORDED_BY_WORKER) }
                LevelBanner(AlertLevel.GREEN, t(Ui.TREATED), listOf(tx), by)
            }
        }
    }
    if (treatOpen) TreatmentDialog(onDismiss = { treatOpen = false }) { tx ->
        treatOpen = false
        scope.launch { vm.repo.markTreated(r.id, tx); vm.syncSoon() }
    }
}

/** Treatment is stored in English so the facility and district read the same words. */
@Composable
private fun TreatmentDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val options = listOf(Ui.TX_MGSO4, Ui.TX_BP, Ui.TX_DELIVERY)
    var chosen by remember { mutableStateOf(setOf<Ui>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t(Ui.WHAT_TREATMENT)) },
        text = {
            Column {
                options.forEach { o ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(o in chosen, { on -> chosen = if (on) chosen + o else chosen - o })
                        Text(t(o))
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = chosen.isNotEmpty(), onClick = { onSave(options.filter { it in chosen }.joinToString(", ") { it.en }) }) { Text(t(Ui.SAVE)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t(Ui.CANCEL)) } },
    )
}

// ---------- Facility readiness ----------

@Composable
fun FacilitiesScreen(vm: AppViewModel, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val facilities by vm.repo.facilities.collectAsStateWithLifecycle(emptyList())
    Scaffold(topBar = { Bar(t(Ui.FACILITY_READINESS), onBack) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text(t(Ui.READINESS_HELP), color = muted) }
            items(facilities, key = { it.id }) { f ->
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("${f.name} · ${t(Ui.KM, f.distanceKm.toInt())}", fontWeight = FontWeight.Bold)
                        ReadinessRow(t(Ui.MGSO4_IN_STOCK), f.hasMagnesiumSulfate) { v -> scope.launch { vm.repo.setFacilityReadiness(f.copy(hasMagnesiumSulfate = v)) } }
                        ReadinessRow(t(Ui.BP_MEDICINE_IN_STOCK), f.hasAntihypertensives) { v -> scope.launch { vm.repo.setFacilityReadiness(f.copy(hasAntihypertensives = v)) } }
                        ReadinessRow(t(Ui.MIDWIFE_ON_DUTY), f.midwifeOnDuty) { v -> scope.launch { vm.repo.setFacilityReadiness(f.copy(midwifeOnDuty = v)) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadinessRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, { onChange(it) })
    }
}

// ---------- Speaking to the mother ----------

@Composable
fun TellHer(vm: AppViewModel, phrase: Phrase, language: Language = vm.language) {
    val p = vm.voice.text(phrase, language)
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(t(Ui.TELL_HER), fontWeight = FontWeight.Bold, color = Berry)
            Text(p.text)
            if (p.isFallback) Note(t(Ui.NOT_TRANSLATED, language.displayName), Amber)
            TextButton(onClick = { vm.voice.say(phrase, language) }) { Text(t(Ui.PLAY_ALOUD)) }
        }
    }
}

// ---------- Settings ----------

@Composable
private fun LanguagePicker(title: String, selected: Language, onPick: (Language) -> Unit, coverage: (Language) -> Double) {
    Section(title)
    Language.entries.forEach { l ->
        Row(Modifier.fillMaxWidth().clickable { onPick(l) }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected == l, onClick = { onPick(l) })
            Text(l.displayName, Modifier.weight(1f))
            val pct = (coverage(l) * 100).toInt()
            Text(if (pct == 100) t(Ui.LANGUAGE_READY) else t(Ui.PERCENT_TRANSLATED, pct), fontSize = 13.sp, color = if (pct == 100) Green else Amber)
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    var url by remember { mutableStateOf(vm.sync.serverUrl) }
    var token by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    Scaffold(topBar = { Bar(t(Ui.SETTINGS), onBack) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LanguagePicker(t(Ui.LANGUAGE_FOR_WORKER), Tr.lang, { vm.chooseWorkerLanguage(it) }) { l -> vm.uiCoverage(l) }
            LanguagePicker(t(Ui.LANGUAGE_FOR_MOTHERS), vm.language, { vm.chooseLanguage(it) }) { l -> vm.voice.book.coverage(l) }
            Note(t(Ui.LANGUAGE_FOR_MOTHERS_HELP))

            Section(t(Ui.SYNC_TITLE))
            Note(t(Ui.SYNC_HELP))
            OutlinedTextField(url, { url = it }, label = { Text(t(Ui.SERVER_ADDRESS)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(token, { token = it.trim() }, label = { Text(if (vm.sync.token.isNullOrBlank()) t(Ui.PHONE_TOKEN) else t(Ui.PHONE_TOKEN_SAVED)) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            saved?.let { (ok, msg) -> Text(msg, color = if (ok) Green else Red) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = {
                    saved = when {
                        !(url.startsWith("https://") || url.startsWith("http://")) -> false to t(Ui.ADDRESS_MUST_START)
                        token.isNotEmpty() && !Regex("^[0-9a-fA-F]{64}$").matches(token) -> false to t(Ui.TOKEN_FORMAT)
                        else -> {
                            vm.sync.serverUrl = url
                            if (token.isNotEmpty()) vm.sync.token = token
                            token = ""
                            true to t(Ui.SAVED)
                        }
                    }
                }, modifier = Modifier.weight(1f)) { Text(t(Ui.SAVE)) }
                Button(onClick = { vm.syncNow() }, modifier = Modifier.weight(1f)) { Text(t(Ui.SYNC_NOW)) }
            }
            vm.syncStatus?.let { Text(it) }
            val last = vm.sync.lastSyncAt
            Note(if (last > 0) t(Ui.LAST_SYNCED, "${fmtDate(last)} ${fmtTime(last)}") else t(Ui.NOT_SYNCED))
            vm.sync.lastError?.let { Note(t(Ui.LAST_PROBLEM, it), Amber) }

            Section(t(Ui.DEMO_TITLE))
            Note(t(Ui.DEMO_HELP))
            val demoCount by vm.repo.demoCount.collectAsStateWithLifecycle(0)
            val demoScope = rememberCoroutineScope()
            if (demoCount > 0) Text(t(Ui.DEMO_IN_LIST, demoCount), color = Berry, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { demoScope.launch { vm.repo.loadDemo() } }, modifier = Modifier.weight(1f)) { Text(t(Ui.LOAD_DEMO)) }
                OutlinedButton(enabled = demoCount > 0, onClick = { demoScope.launch { vm.repo.removeDemo() } }, modifier = Modifier.weight(1f)) { Text(t(Ui.REMOVE_DEMO)) }
            }

            Section(t(Ui.SECURITY))
            Text(t(Ui.SECURITY_TEXT), fontSize = 14.sp)
            OutlinedButton(onClick = { vm.signedIn = false }, modifier = Modifier.fillMaxWidth()) { Text(t(Ui.LOCK_NOW)) }
        }
    }
}
