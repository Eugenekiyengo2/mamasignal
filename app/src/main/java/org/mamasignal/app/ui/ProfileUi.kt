@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package org.mamasignal.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.mamasignal.app.data.MotherEntity
import org.mamasignal.app.data.ProfileJson
import org.mamasignal.core.AlertLevel
import org.mamasignal.core.BloodGroup
import org.mamasignal.core.BmiBand
import org.mamasignal.core.Body
import org.mamasignal.core.Condition
import org.mamasignal.core.Dating
import org.mamasignal.core.DecisionMaker
import org.mamasignal.core.Gestation
import org.mamasignal.core.Language
import org.mamasignal.core.MotherProfile
import org.mamasignal.core.PastProblem
import org.mamasignal.core.PersonName
import org.mamasignal.core.Phone
import org.mamasignal.core.PhoneCheck
import org.mamasignal.core.ProfileCheck
import org.mamasignal.core.ProfilePart
import org.mamasignal.core.ProfileProgress
import org.mamasignal.core.ProfileRisk
import org.mamasignal.core.ProfileRules
import org.mamasignal.core.Relationship
import org.mamasignal.core.Savings
import org.mamasignal.core.Transport
import org.mamasignal.core.Ui
import org.mamasignal.core.initials
import java.util.Locale

// ---------- Labels ----------

fun relText(r: Relationship) = when (r) {
    Relationship.HUSBAND_PARTNER -> t(Ui.REL_HUSBAND_PARTNER); Relationship.MOTHER -> t(Ui.REL_MOTHER)
    Relationship.MOTHER_IN_LAW -> t(Ui.REL_MOTHER_IN_LAW); Relationship.SISTER -> t(Ui.REL_SISTER); Relationship.FATHER -> t(Ui.REL_FATHER)
    Relationship.BROTHER -> t(Ui.REL_BROTHER); Relationship.AUNT -> t(Ui.REL_AUNT); Relationship.FRIEND -> t(Ui.REL_FRIEND)
    Relationship.OTHER -> t(Ui.REL_OTHER)
}
fun decText(d: DecisionMaker) = when (d) {
    DecisionMaker.HERSELF -> t(Ui.DEC_HERSELF); DecisionMaker.HUSBAND_PARTNER -> t(Ui.REL_HUSBAND_PARTNER)
    DecisionMaker.MOTHER_IN_LAW -> t(Ui.REL_MOTHER_IN_LAW); DecisionMaker.MOTHER -> t(Ui.REL_MOTHER)
    DecisionMaker.FATHER -> t(Ui.REL_FATHER); DecisionMaker.OTHER -> t(Ui.REL_OTHER)
}
fun transportText(x: Transport) = when (x) {
    Transport.BODA_BODA -> t(Ui.TR_BODA_BODA); Transport.TAXI -> t(Ui.TR_TAXI); Transport.AMBULANCE -> t(Ui.TR_AMBULANCE)
    Transport.PRIVATE_CAR -> t(Ui.TR_PRIVATE_CAR); Transport.BICYCLE -> t(Ui.TR_BICYCLE); Transport.WALKING -> t(Ui.TR_WALKING)
}
fun savingsText(x: Savings) = when (x) { Savings.YES -> t(Ui.SAV_YES); Savings.PARTLY -> t(Ui.SAV_PARTLY); Savings.NO -> t(Ui.SAV_NO) }
fun pastText(x: PastProblem) = when (x) {
    PastProblem.PRE_ECLAMPSIA -> t(Ui.PP_PRE_ECLAMPSIA); PastProblem.STILLBIRTH -> t(Ui.PP_STILLBIRTH); PastProblem.MISCARRIAGE -> t(Ui.PP_MISCARRIAGE)
    PastProblem.CAESAREAN -> t(Ui.PP_CAESAREAN); PastProblem.NEWBORN_DEATH -> t(Ui.PP_NEWBORN_DEATH)
    PastProblem.HEAVY_BLEEDING -> t(Ui.PP_HEAVY_BLEEDING); PastProblem.PRETERM_BIRTH -> t(Ui.PP_PRETERM_BIRTH)
}
fun conditionText(x: Condition) = when (x) {
    Condition.HYPERTENSION -> t(Ui.CO_HYPERTENSION); Condition.DIABETES -> t(Ui.CO_DIABETES); Condition.KIDNEY_DISEASE -> t(Ui.CO_KIDNEY_DISEASE)
    Condition.AUTOIMMUNE -> t(Ui.CO_AUTOIMMUNE); Condition.SICKLE_CELL -> t(Ui.CO_SICKLE_CELL); Condition.HEART_DISEASE -> t(Ui.CO_HEART_DISEASE)
    Condition.EPILEPSY -> t(Ui.CO_EPILEPSY); Condition.ASTHMA -> t(Ui.CO_ASTHMA)
}
fun bmiText(b: BmiBand) = when (b) {
    BmiBand.UNDERWEIGHT -> t(Ui.BMI_UNDER); BmiBand.NORMAL -> t(Ui.BMI_NORMAL); BmiBand.OVERWEIGHT -> t(Ui.BMI_OVER); BmiBand.OBESE -> t(Ui.BMI_OBESE)
}
fun partText(p: ProfilePart) = when (p) {
    ProfilePart.FAMILY -> t(Ui.PART_FAMILY); ProfilePart.HOME -> t(Ui.PART_HOME); ProfilePart.BIRTH_PLAN -> t(Ui.PART_BIRTH_PLAN)
    ProfilePart.HISTORY -> t(Ui.PART_HISTORY); ProfilePart.BODY -> t(Ui.PART_BODY); ProfilePart.HEALTH -> t(Ui.PART_HEALTH)
    ProfilePart.PREFERENCES -> t(Ui.PART_PREFERENCES)
}
private fun oneDecimal(x: Double) = String.format(Locale.US, "%.1f", x)
private fun kg(x: Double) = if (x % 1.0 == 0.0) x.toInt().toString() else oneDecimal(x)

// ---------- Building blocks ----------

private val chipColors @Composable get() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = Blush, selectedLabelColor = Berry, selectedLeadingIconColor = Berry, labelColor = Ink,
)

/** One choice from a few: tap-chips that wrap onto new lines. Tapping the chosen one again clears it. */
@Composable
fun <T> ChoiceChips(options: List<T>, selected: T?, label: (T) -> String, onPick: (T?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEach { o ->
            val on = o == selected
            FilterChip(
                selected = on, onClick = { onPick(if (on) null else o) },
                label = { Text(label(o), style = MaterialTheme.typography.labelLarge) },
                leadingIcon = if (on) { { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)) } } else null,
                colors = chipColors,
            )
        }
    }
}

/** Several choices, with a "None of these" chip so that "nothing" is a real answer, not a blank. */
@Composable
fun <T> MultiChips(options: List<T>, selected: Set<T>, answered: Boolean, label: (T) -> String, onChange: (Set<T>, Boolean) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEach { o ->
            val on = o in selected
            FilterChip(
                selected = on, onClick = { val next = if (on) selected - o else selected + o; onChange(next, true) },
                label = { Text(label(o), style = MaterialTheme.typography.labelLarge) },
                leadingIcon = if (on) { { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)) } } else null,
                colors = chipColors,
            )
        }
        val none = answered && selected.isEmpty()
        FilterChip(
            selected = none, onClick = { onChange(emptySet(), !none) },
            label = { Text(t(Ui.NONE_OF_THESE), style = MaterialTheme.typography.labelLarge) },
            leadingIcon = if (none) { { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)) } } else null,
            colors = chipColors,
        )
    }
}

/** A small label above its control, used inside the profile cards. */
@Composable
fun FieldLabel(text: String) = Text(text, style = MaterialTheme.typography.labelLarge, color = InkMuted)

/** A whole number with − and + buttons: for counts such as times pregnant. */
@Composable
fun Stepper(label: String, value: Int?, range: IntRange, onValue: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraSmall).border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.extraSmall)
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Ink, modifier = Modifier.weight(1f))
        FilledTonalIconButton(onClick = { onValue(((value ?: range.first + 1) - 1).coerceIn(range)) }, enabled = value == null || value > range.first, modifier = Modifier.size(40.dp)) {
            Text("−", fontSize = 22.sp)
        }
        Text(value?.toString() ?: "–", style = MaterialTheme.typography.titleLarge, color = if (value == null) InkMuted else Berry,
            textAlign = TextAlign.Center, modifier = Modifier.width(44.dp))
        FilledTonalIconButton(onClick = { onValue(((value ?: range.first - 1) + 1).coerceIn(range)) }, enabled = value == null || value < range.last, modifier = Modifier.size(40.dp)) {
            Text("+", fontSize = 22.sp)
        }
    }
}

/** A field that opens a scrolling wheel: for height, weight, MUAC, haemoglobin. Values are whole units of [fmt]'s scale. */
@Composable
fun WheelField(
    label: String, title: String, value: Int?, range: IntRange, default: Int, fmt: (Int) -> String,
    onValue: (Int?) -> Unit, modifier: Modifier = Modifier, help: String? = null,
) {
    var open by remember { mutableStateOf(false) }
    PickerField(label, value?.let(fmt), { open = true }, modifier)
    if (open) {
        var v by remember { mutableIntStateOf(value ?: default) }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    NumberWheel(range, v, { v = it }, fmt)
                    help?.let { Note(it) }
                }
            },
            confirmButton = { TextButton(onClick = { onValue(v); open = false }) { Text(t(Ui.DONE)) } },
            dismissButton = {
                Row {
                    if (value != null) TextButton(onClick = { onValue(null); open = false }) { Text(t(Ui.CLEAR)) }
                    TextButton(onClick = { open = false }) { Text(t(Ui.CANCEL)) }
                }
            },
        )
    }
}

/** A date from a calendar, limited to [earliest]..[latest] (UTC midnight millis, as the date picker works). */
@Composable
fun DateField(label: String, value: Long?, earliest: Long, latest: Long, shown: (Long) -> String, onValue: (Long?) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    PickerField(label, value?.let(shown), { open = true }, modifier, Icons.Filled.DateRange)
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = value, initialDisplayedMonthMillis = value ?: latest,
            selectableDates = object : SelectableDates { override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis in earliest..latest },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(enabled = state.selectedDateMillis != null, onClick = { onValue(state.selectedDateMillis); open = false }) { Text(t(Ui.DONE)) } },
            dismissButton = { TextButton(onClick = { open = false }) { Text(t(Ui.CANCEL)) } },
        ) {
            DatePicker(state, title = { Text(label, style = MaterialTheme.typography.labelLarge, color = InkMuted, modifier = Modifier.padding(start = 24.dp, end = 16.dp, top = 20.dp)) })
        }
    }
}

/** A phone number being typed: country and digits, turned into +256… on save. */
class PhoneInput(stored: String?) {
    private val split = Phone.split(stored)
    var country by mutableStateOf(split.first)
    var digits by mutableStateOf(split.second)
    /** The international number, null when empty, or throws [IllegalArgumentException] with the message to show. */
    fun value(): String? = when (val c = Phone.check(country, digits)) {
        is PhoneCheck.Ok -> c.e164
        PhoneCheck.Empty -> null
        else -> throw IllegalArgumentException(phoneProblem(country, c))
    }
}

@Composable
fun PhoneInputField(label: String, input: PhoneInput) =
    PhoneField(label, input.country, { input.country = it }, input.digits, { input.digits = it })

@Composable
fun NameInput(label: String, value: String, onValue: (String) -> Unit) = OutlinedTextField(
    value, { onValue(it.take(60)) }, label = { Text(label) }, singleLine = true,
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth(),
)

/** Circular progress with the percentage in the middle. */
@Composable
fun ProgressRing(percent: Int, size: Int = 56) {
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = this.size.width * 0.11f
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(LineColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(if (percent >= 100) Green else Berry, -90f, 360f * percent.coerceIn(0, 100) / 100f, false, Offset(inset, inset), arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text("$percent%", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Ink)
    }
}

/** Her photo in a circle, or her initials on blush, with an optional ring in her alert colour. */
@Composable
fun Avatar(photo: Bitmap?, letters: String, size: Int, ring: Color? = null) {
    val m = Modifier.size(size.dp).let { if (ring != null) it.border(2.5.dp, ring, CircleShape).padding(3.5.dp) else it }.clip(CircleShape)
    if (photo != null) Image(photo.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = m)
    else Box(m.background(Blush), contentAlignment = Alignment.Center) {
        Text(letters, style = MaterialTheme.typography.titleLarge.copy(fontSize = (size * 0.36).sp), color = Berry)
    }
}

/** A titled profile card with a green tick once that part is done. */
@Composable
fun PartCard(part: ProfilePart, done: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Color.White)
            .border(1.dp, if (done) Green.copy(alpha = .35f) else LineColor, MaterialTheme.shapes.medium).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(partText(part), style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f))
            if (done) Box(Modifier.size(24.dp).clip(CircleShape).background(Green), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        content()
    }
}

// ---------- Location ----------

@Composable
fun LocationCapture(lat: Double?, lng: Double?, accuracy: Int?, onLocation: (Double, Double, Int) -> Unit) {
    val ctx = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    fun fetch() {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val provider = if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
        busy = true; msg = null
        val done = { loc: Location? ->
            busy = false
            if (loc != null) onLocation(loc.latitude, loc.longitude, loc.accuracy.toInt()) else msg = t(Ui.LOCATION_FAILED)
        }
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                lm.getCurrentLocation(provider, null, ContextCompat.getMainExecutor(ctx)) { done(it) }
            } else {
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, object : LocationListener {
                    override fun onLocationChanged(location: Location) { done(location) }
                    @Deprecated("Required on older Android") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
                    override fun onProviderEnabled(p: String) {}
                    override fun onProviderDisabled(p: String) { done(null) }
                }, Looper.getMainLooper())
            }
        } catch (e: SecurityException) { busy = false; msg = t(Ui.LOCATION_DENIED) } catch (e: IllegalArgumentException) { busy = false; msg = t(Ui.LOCATION_FAILED) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) fetch() else msg = t(Ui.LOCATION_DENIED) }
    Note(t(Ui.LOCATION_HELP))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(enabled = !busy, onClick = {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) fetch()
            else permission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }) {
            Icon(Icons.Filled.LocationOn, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
            Text(if (busy) t(Ui.LOCATING) else if (lat == null) t(Ui.SAVE_LOCATION) else t(Ui.UPDATE_LOCATION))
        }
        if (lat != null && lng != null) TextButton(onClick = { openMap(ctx, lat, lng) }) { Text(t(Ui.OPEN_MAP)) }
    }
    if (lat != null) Text(t(Ui.LOCATION_SAVED, accuracy ?: 0), style = MaterialTheme.typography.bodySmall, color = Green)
    msg?.let { Note(it, Red) }
}

fun openMap(ctx: Context, lat: Double, lng: Double) {
    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng")
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        .onFailure { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lng"))) } }
}

fun dial(ctx: Context, phone: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
}

// ---------- Photo ----------

@Composable
fun PhotoBlock(vm: AppViewModel, m: MotherEntity) {
    val scope = rememberCoroutineScope()
    var file by remember(m.id) { mutableStateOf(m.photoFile) }
    val photo = remember(file) { vm.photos.load(file) }
    var askConsent by remember { mutableStateOf(false) }
    var agreed by remember { mutableStateOf(m.photoConsent) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        if (bmp != null) {
            val name = vm.photos.save(bmp)
            vm.photos.delete(file)
            file = name
            scope.launch { vm.repo.setPhoto(m.id, true, name) }
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.clip(CircleShape).clickable { if (agreed) runCatching { camera.launch(null) } else askConsent = true }) {
            Avatar(photo, initials(m.firstName, m.surname, m.name), 96)
        }
        Row {
            TextButton(onClick = { if (agreed) runCatching { camera.launch(null) } else askConsent = true }) { Text(if (photo == null) t(Ui.ADD_PHOTO) else t(Ui.CHANGE_PHOTO)) }
            if (photo != null) TextButton(onClick = {
                vm.photos.delete(file); file = null; agreed = false
                scope.launch { vm.repo.setPhoto(m.id, false, null) }
            }) { Text(t(Ui.REMOVE_PHOTO), color = Red) }
        }
        if (photo != null) Text(t(Ui.PHOTO_ONLY_HERE), style = MaterialTheme.typography.labelSmall, color = InkMuted)
    }
    if (askConsent) {
        var tick by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { askConsent = false },
            icon = { Icon(Icons.Filled.Person, null, tint = Berry) },
            title = { Text(t(Ui.PHOTO_CONSENT_TITLE)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t(Ui.PHOTO_CONSENT_TEXT))
                    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { tick = !tick }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(tick, { tick = it }); Text(t(Ui.PHOTO_SHE_AGREES), fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = { Button(enabled = tick, onClick = { agreed = true; askConsent = false; runCatching { camera.launch(null) } }) { Text(t(Ui.ADD_PHOTO)) } },
            dismissButton = { TextButton(onClick = { askConsent = false }) { Text(t(Ui.CANCEL)) } },
        )
    }
}

// ---------- Her profile ----------

@Composable
fun ProfileScreen(vm: AppViewModel, id: Long, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val mother by remember(id) { vm.repo.mother(id) }.collectAsStateWithLifecycle(null)
    val facilities by vm.repo.facilities.collectAsStateWithLifecycle(emptyList())
    val m = mother ?: return
    val now = remember { System.currentTimeMillis() }
    var p by remember(m.id) { mutableStateOf(ProfileJson.decode(m.profile)) }
    val kinPhone = remember(m.id) { PhoneInput(p.kinPhone) }
    val deciderPhone = remember(m.id) { PhoneInput(p.decisionMakerPhone) }
    val transportPhone = remember(m.id) { PhoneInput(p.transportPhone) }
    val companionPhone = remember(m.id) { PhoneInput(p.companionPhone) }
    var error by remember { mutableStateOf<String?>(null) }
    var newRisk by remember { mutableStateOf<String?>(null) }
    var lmpWarned by remember { mutableStateOf(false) }
    val weeksNow = if (m.deliveredAt == null) m.gestationalWeeksAt(now) else null
    val done = ProfileProgress.done(p)
    val day = 86_400_000L

    Scaffold(
        topBar = { Bar(t(Ui.PROFILE_TITLE), onDone) },
        bottomBar = {
            Surface(color = Color.White, shadowElevation = 8.dp) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    error?.let { Text(it, color = Red, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp)) }
                    Button(onClick = {
                        error = null
                        val filled = try {
                            p.copy(
                                kinName = p.kinName?.let(PersonName::tidy)?.ifBlank { null }, kinPhone = kinPhone.value(),
                                decisionMakerName = p.decisionMakerName?.let(PersonName::tidy)?.ifBlank { null }, decisionMakerPhone = deciderPhone.value(),
                                landmark = p.landmark?.trim()?.ifBlank { null }, transportPhone = transportPhone.value(),
                                companionName = p.companionName?.let(PersonName::tidy)?.ifBlank { null }, companionPhone = companionPhone.value(),
                                ancNumber = p.ancNumber?.trim()?.ifBlank { null }, ancClinic = p.ancClinic?.trim()?.ifBlank { null },
                            )
                        } catch (e: IllegalArgumentException) { error = e.message; null } ?: return@Button
                        when (val c = ProfileRules.check(filled, weeksNow, now)) {
                            ProfileCheck.ParityTooHigh -> { error = t(Ui.PARITY_TOO_HIGH); return@Button }
                            ProfileCheck.LmpDoesNotMatchWeeks -> {
                                // Warned once; saving again keeps both values.
                                val lw = filled.lmp?.let { Dating.fromLmp(it, now)?.weeks } ?: 0
                                if (!lmpWarned) { lmpWarned = true; error = t(Ui.LMP_MISMATCH, lw, weeksNow ?: 0); return@Button }
                            }
                            ProfileCheck.Ok -> {}
                        }
                        val wasHigh = m.highRisk
                        val before = m.factors
                        scope.launch {
                            val s = vm.repo.saveProfile(m.id, filled)
                            vm.syncSoon()
                            val added = s?.factors?.minus(before).orEmpty()
                            if (s != null && s.highRisk && !wasHigh && added.isNotEmpty()) newRisk = t(Ui.PROFILE_NEW_RISK, added.joinToString { rf(it) })
                            else onDone()
                        }
                    }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(t(Ui.SAVE_PROFILE)) }
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header: photo, name, progress
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Color.White).border(1.dp, LineColor, MaterialTheme.shapes.large).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PhotoBlock(vm, m)
                Text(m.name, style = MaterialTheme.typography.headlineSmall, color = Ink)
                val pct = ProfileProgress.percent(p)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProgressRing(pct, 44)
                    Text(if (pct >= 100) t(Ui.PROFILE_COMPLETE) else t(Ui.PROFILE_PERCENT, pct), style = MaterialTheme.typography.titleSmall, color = InkMuted)
                }
            }

            PartCard(ProfilePart.FAMILY, done[ProfilePart.FAMILY] == true) {
                NameInput(t(Ui.KIN_NAME), p.kinName ?: "") { p = p.copy(kinName = it) }
                FieldLabel(t(Ui.KIN_RELATIONSHIP))
                ChoiceChips(Relationship.entries, p.kinRelationship, ::relText) { p = p.copy(kinRelationship = it) }
                PhoneInputField(t(Ui.KIN_PHONE), kinPhone)
                FieldLabel(t(Ui.DECIDER))
                ChoiceChips(DecisionMaker.entries, p.decisionMaker, ::decText) { p = p.copy(decisionMaker = it) }
                if (p.decisionMaker != null && p.decisionMaker != DecisionMaker.HERSELF) {
                    NameInput(t(Ui.DECIDER_NAME), p.decisionMakerName ?: "") { p = p.copy(decisionMakerName = it) }
                    PhoneInputField(t(Ui.DECIDER_PHONE), deciderPhone)
                    Note(t(Ui.DECIDER_HELP))
                }
            }

            PartCard(ProfilePart.HOME, done[ProfilePart.HOME] == true) {
                OutlinedTextField(
                    p.landmark ?: "", { p = p.copy(landmark = it.take(200)) }, label = { Text(t(Ui.LANDMARK)) },
                    placeholder = { Text(t(Ui.LANDMARK_HINT), color = InkMuted.copy(alpha = .6f)) }, minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth(),
                )
                LocationCapture(p.latitude, p.longitude, p.locationAccuracyM) { la, lo, acc -> p = p.copy(latitude = la, longitude = lo, locationAccuracyM = acc) }
            }

            PartCard(ProfilePart.BIRTH_PLAN, done[ProfilePart.BIRTH_PLAN] == true) {
                FieldLabel(t(Ui.PLANNED_FACILITY))
                if (facilities.isEmpty()) Note(t(Ui.NO_FACILITIES_YET))
                else ChoiceChips(facilities.map { it.id }, p.plannedFacilityId, { fid -> facilities.firstOrNull { it.id == fid }?.name ?: fid }) {
                    p = p.copy(plannedFacilityId = it)
                }
                FieldLabel(t(Ui.TRANSPORT))
                ChoiceChips(Transport.entries, p.transport, ::transportText) { p = p.copy(transport = it) }
                if (p.transport != null && p.transport != Transport.WALKING) PhoneInputField(t(Ui.TRANSPORT_PHONE), transportPhone)
                FieldLabel(t(Ui.SAVINGS))
                ChoiceChips(Savings.entries, p.savings, ::savingsText) { p = p.copy(savings = it) }
                NameInput(t(Ui.COMPANION_NAME), p.companionName ?: "") { p = p.copy(companionName = it) }
                PhoneInputField(t(Ui.COMPANION_PHONE), companionPhone)
            }

            PartCard(ProfilePart.HISTORY, done[ProfilePart.HISTORY] == true) {
                Stepper(t(Ui.GRAVIDA), p.gravida, 1..20) { p = p.copy(gravida = it, parity = p.parity?.coerceAtMost(it - 1)) }
                if (p.gravida == 1) Note(t(Ui.FIRST_PREGNANCY_NOTE), Amber)
                if ((p.gravida ?: 0) > 1) {
                    Stepper(t(Ui.PARITY), p.parity, 0..((p.gravida ?: 2) - 1)) { p = p.copy(parity = it) }
                    FieldLabel(t(Ui.PAST_PROBLEMS))
                    MultiChips(PastProblem.entries, p.pastProblems, p.pastProblemsAnswered, ::pastText) { s, a -> p = p.copy(pastProblems = s, pastProblemsAnswered = a) }
                }
                if (m.deliveredAt == null) {
                    DateField(
                        t(Ui.LMP), p.lmp, earliest = now - 45 * 7 * day, latest = now - 2 * 7 * day,
                        shown = { l -> t(Ui.LMP_SHOWN, fmtDob(l), Dating.fromLmp(l, now)?.dueMillis?.let(::fmtDob) ?: "") },
                        onValue = { p = p.copy(lmp = it) }, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            PartCard(ProfilePart.BODY, done[ProfilePart.BODY] == true) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WheelField(t(Ui.HEIGHT), t(Ui.HOW_TALL), p.heightCm, Body.HEIGHT_CM, 158, { t(Ui.CM_N, it) }, { p = p.copy(heightCm = it) }, Modifier.weight(1f))
                    WheelField(
                        t(Ui.WEIGHT), t(Ui.HOW_HEAVY), p.weightKg?.let { (it * 2).toInt() }, (Body.WEIGHT_KG.first * 2)..(Body.WEIGHT_KG.last * 2), 120,
                        { t(Ui.KG_N, kg(it / 2.0)) }, { p = p.copy(weightKg = it?.let { v -> v / 2.0 }) }, Modifier.weight(1f), help = t(Ui.SCALE_ONLY),
                    )
                }
                Body.bmi(p.heightCm, p.weightKg)?.let { b ->
                    val band = Body.band(b)
                    Text(t(Ui.BMI_SHOWN, oneDecimal(b), bmiText(band)), style = MaterialTheme.typography.titleSmall,
                        color = if (band == BmiBand.NORMAL) Green else Amber)
                    if (b >= Body.BMI_RISK) Note(t(Ui.BMI_RISK_NOTE), Amber)
                }
                WheelField(
                    t(Ui.MUAC), t(Ui.MUAC_TITLE), p.muacMm, Body.MUAC_MM, 250, { t(Ui.CM_N, oneDecimal(it / 10.0)) },
                    { p = p.copy(muacMm = it) }, Modifier.fillMaxWidth(), help = t(Ui.MUAC_HELP),
                )
                if (Body.muacLow(p.muacMm)) Note(t(Ui.MUAC_LOW_NOTE), Red)
            }

            PartCard(ProfilePart.HEALTH, done[ProfilePart.HEALTH] == true) {
                FieldLabel(t(Ui.CONDITIONS))
                MultiChips(Condition.entries, p.conditions, p.conditionsAnswered, ::conditionText) { s, a -> p = p.copy(conditions = s, conditionsAnswered = a) }
                FieldLabel(t(Ui.BLOOD_GROUP))
                ChoiceChips(BloodGroup.entries, p.bloodGroup, { it.label }) { p = p.copy(bloodGroup = it) }
                if (p.bloodGroup?.rhesusNegative == true) Note(t(Ui.RH_NEG_NOTE), Amber)
                WheelField(
                    t(Ui.HB), t(Ui.HB_TITLE), p.hbGdl?.let { (it * 10).toInt() }, Body.HB_TENTHS, 110, { t(Ui.HB_N, oneDecimal(it / 10.0)) },
                    { p = p.copy(hbGdl = it?.let { v -> v / 10.0 }) }, Modifier.fillMaxWidth(),
                )
                if (Body.severelyAnaemic(p.hbGdl)) Note(t(Ui.HB_SEVERE_NOTE), Red) else if (Body.anaemic(p.hbGdl)) Note(t(Ui.HB_ANAEMIA_NOTE), Amber)
                OutlinedTextField(p.ancNumber ?: "", { p = p.copy(ancNumber = it.take(40)) }, label = { Text(t(Ui.ANC_NUMBER)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    p.ancClinic ?: "", { p = p.copy(ancClinic = it.take(80)) }, label = { Text(t(Ui.ANC_CLINIC)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth(),
                )
            }

            PartCard(ProfilePart.PREFERENCES, done[ProfilePart.PREFERENCES] == true) {
                FieldLabel(t(Ui.SPEAK_TO_HER_IN))
                ChoiceChips(Language.entries, p.language, { it.displayName }) { p = p.copy(language = it) }
                if (p.language == null) Note(t(Ui.SAME_AS_APP))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    newRisk?.let { msg ->
        AlertDialog(
            onDismissRequest = { newRisk = null; onDone() },
            title = { Text(t(Ui.HIGH_RISK_TITLE), color = Red) },
            text = { Text(msg) },
            confirmButton = { Button(onClick = { newRisk = null; onDone() }) { Text(t(Ui.OK)) } },
        )
    }
}

// ---------- Header on her record ----------

@Composable
fun MotherHeader(vm: AppViewModel, m: MotherEntity, level: AlertLevel, stage: String, ageText: String, onProfile: () -> Unit) {
    val ctx = LocalContext.current
    val p = remember(m.profile) { ProfileJson.decode(m.profile) }
    val photo = remember(m.photoFile) { vm.photos.load(m.photoFile) }
    val pct = ProfileProgress.percent(p)
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Color.White).border(1.dp, LineColor, MaterialTheme.shapes.large).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Avatar(photo, initials(m.firstName, m.surname, m.name), 64, ring = level.color())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(m.name, style = MaterialTheme.typography.titleLarge, color = Ink)
                Text(ageText, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                Text("$stage · ${m.parish}", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (m.demo) Pill(t(Ui.SAMPLE_TAG), Berry, Blush)
            if (m.highRisk) Pill(t(Ui.HIGH_RISK_TAG), Red, AlertLevel.RED.tint())
            if (m.deliveredAt == null) Pill(trimesterText(Gestation.trimester(m.gestationalWeeksAt(System.currentTimeMillis()).coerceIn(Gestation.MIN, Gestation.MAX))).substringBefore(" ·"), Ink, CanvasBg)
            if (Body.muacLow(p.muacMm)) Pill(t(Ui.MUAC) + " ↓", Amber, AlertLevel.YELLOW.tint())
            if (Body.anaemic(p.hbGdl)) Pill(t(Ui.HB_TITLE) + " " + p.hbGdl, if (Body.severelyAnaemic(p.hbGdl)) Red else Amber, AlertLevel.YELLOW.tint())
            if (p.bloodGroup?.rhesusNegative == true) Pill(p.bloodGroup!!.label, Amber, AlertLevel.YELLOW.tint())
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            m.phone?.let { ph ->
                FilledTonalButton(onClick = { dial(ctx, ph) }, contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Icon(Icons.Filled.Call, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(t(Ui.CALL), maxLines = 1)
                }
            }
            p.kinPhone?.let { ph ->
                OutlinedButton(onClick = { dial(ctx, ph) }, contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Icon(Icons.Filled.Call, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                    Text(t(Ui.CALL_NAMED, p.kinRelationship?.let(::relText) ?: (p.kinName ?: "")), maxLines = 1)
                }
            }
            if (p.latitude != null && p.longitude != null) OutlinedButton(onClick = { openMap(ctx, p.latitude!!, p.longitude!!) }, contentPadding = PaddingValues(horizontal = 14.dp)) {
                Icon(Icons.Filled.LocationOn, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(t(Ui.DIRECTIONS), maxLines = 1)
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(if (pct >= 100) AlertLevel.GREEN.tint() else Blush)
                .clickable(onClick = onProfile).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProgressRing(pct, 40)
            Column(Modifier.weight(1f)) {
                Text(if (pct >= 100) t(Ui.PROFILE_TITLE) else t(Ui.COMPLETE_PROFILE), style = MaterialTheme.typography.titleSmall, color = if (pct >= 100) Green else Berry)
                Text(if (pct >= 100) t(Ui.PROFILE_COMPLETE) else t(Ui.PROFILE_PERCENT, pct), style = MaterialTheme.typography.bodySmall, color = InkMuted)
            }
            Text("›", style = MaterialTheme.typography.headlineSmall, color = Berry)
        }
    }
}

/** The language to speak to this mother in: hers if set on her profile, otherwise the app's. */
fun AppViewModel.languageFor(m: MotherEntity?): Language = m?.profile?.let { ProfileJson.decode(it).language } ?: language
