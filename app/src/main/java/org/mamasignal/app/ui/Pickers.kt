@file:OptIn(ExperimentalMaterial3Api::class)

package org.mamasignal.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import org.mamasignal.core.Dob
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.mamasignal.core.AgeRange
import org.mamasignal.core.Country
import org.mamasignal.core.Dating
import org.mamasignal.core.Gestation
import org.mamasignal.core.IdType
import org.mamasignal.core.Phone
import org.mamasignal.core.Trimester
import org.mamasignal.core.Ui

// ---------- First name and surname ----------

@Composable
fun NameFields(first: String, onFirst: (String) -> Unit, surname: String, onSurname: (String) -> Unit) {
    val opts = KeyboardOptions(capitalization = KeyboardCapitalization.Words, keyboardType = KeyboardType.Text)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(first, { onFirst(it.take(40)) }, label = { Text(t(Ui.FIRST_NAME)) }, singleLine = true, keyboardOptions = opts, modifier = Modifier.weight(1f))
        OutlinedTextField(surname, { onSurname(it.take(40)) }, label = { Text(t(Ui.SURNAME)) }, singleLine = true, keyboardOptions = opts, modifier = Modifier.weight(1f))
    }
}

// ---------- Phone number with country code ----------

@Composable
fun PhoneField(label: String, country: Country, onCountry: (Country) -> Unit, number: String, onNumber: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedTextField(
        number, { onNumber(Phone.clean(country, it)) },
        label = { Text(label) },
        placeholder = { Text(country.example, color = InkMuted.copy(alpha = .6f)) },
        supportingText = { Text(t(Ui.EXAMPLE, country.example)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        // The country code sits inside the same box, as a small menu, so the two read as one field.
        leadingIcon = {
            Box {
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable { open = true }
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                        .semantics { contentDescription = "${t(Ui.CHOOSE_COUNTRY)}: ${country.label} ${country.prefix}" },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(country.flag, fontSize = 18.sp)
                    Text(" ${country.prefix}", style = MaterialTheme.typography.bodyLarge, color = Ink)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = InkMuted)
                    Box(Modifier.padding(start = 6.dp).width(1.dp).height(24.dp).background(LineColor))
                }
                DropdownMenu(open, { open = false }) {
                    Text(t(Ui.CHOOSE_COUNTRY), style = MaterialTheme.typography.labelMedium, color = InkMuted,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    Country.entries.forEach { c ->
                        DropdownMenuItem(
                            text = { Text("${c.flag}   ${c.label}") },
                            trailingIcon = { Text(c.prefix, color = InkMuted) },
                            onClick = { onCountry(c); open = false },
                        )
                    }
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

// ---------- Number wheel ----------

/**
 * A scrolling wheel of whole numbers with − and + buttons either side. Flick to move fast, tap −/+ for one step.
 * The middle row is the chosen value.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NumberWheel(range: IntRange, value: Int, onValue: (Int) -> Unit, label: (Int) -> String) {
    val rowHeight = 48.dp
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (value - range.first).coerceIn(0, range.count() - 1))
    val fling = rememberSnapFlingBehavior(state)
    val scope = rememberCoroutineScope()
    val centred by remember {
        derivedStateOf {
            val i = state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0
            (range.first + i).coerceIn(range.first, range.last)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { centred }.distinctUntilChanged().collect { onValue(it) }
    }
    LaunchedEffect(value) {
        if (!state.isScrollInProgress && centred != value) state.animateScrollToItem(value - range.first)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalIconButton(
            onClick = { if (value > range.first) scope.launch { state.animateScrollToItem(value - 1 - range.first) } },
            enabled = value > range.first, modifier = Modifier.size(56.dp),
        ) { Text("−", fontSize = 28.sp, modifier = Modifier.semantics { contentDescription = t(Ui.MINUS_ONE) }) }
        Box(Modifier.width(150.dp).height(rowHeight * 5), contentAlignment = Alignment.Center) {
            Box(
                Modifier.fillMaxWidth().height(rowHeight).clip(RoundedCornerShape(12.dp))
                    .background(Blush).border(BorderStroke(2.dp, Berry), RoundedCornerShape(12.dp)),
            )
            LazyColumn(
                state = state, flingBehavior = fling,
                contentPadding = PaddingValues(vertical = rowHeight * 2),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().height(rowHeight * 5),
            ) {
                items(range.count()) { i ->
                    val v = range.first + i
                    val chosen = v == centred
                    Box(Modifier.height(rowHeight).fillMaxWidth().clickable { scope.launch { state.animateScrollToItem(i) } }, contentAlignment = Alignment.Center) {
                        Text(
                            label(v),
                            fontSize = if (chosen) 26.sp else 19.sp,
                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                            color = if (chosen) Berry else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .7f),
                        )
                    }
                }
            }
        }
        FilledTonalIconButton(
            onClick = { if (value < range.last) scope.launch { state.animateScrollToItem(value + 1 - range.first) } },
            enabled = value < range.last, modifier = Modifier.size(56.dp),
        ) { Text("+", fontSize = 28.sp, modifier = Modifier.semantics { contentDescription = t(Ui.PLUS_ONE) }) }
    }
}

/** A normal-looking text field that opens a picker when tapped, so every box on the form looks the same. */
@Composable
fun PickerField(label: String, shown: String?, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector = Icons.Filled.ArrowDropDown) {
    Box(modifier) {
        OutlinedTextField(
            value = shown ?: "", onValueChange = {}, readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(icon, contentDescription = null, tint = Berry) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.fillMaxWidth(),
        )
        // Catches the tap: a read-only field would otherwise just place a cursor.
        Box(
            Modifier.matchParentSize().padding(top = 8.dp).clip(MaterialTheme.shapes.extraSmall)
                .clickable(onClickLabel = label, onClick = onClick),
        )
    }
}

// ---------- Date of birth ----------

private val dobFormat get() = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("UTC") }
fun fmtDob(millis: Long): String = dobFormat.format(Date(millis))
private fun utcYear(millis: Long): Int = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }.get(Calendar.YEAR)

/**
 * Her date of birth from a calendar. It opens about 24 years back; tapping the month and year at the top jumps
 * straight to her birth year, and the pencil switches to typing the date. Only dates that make her 10 to 55 can be chosen.
 */
@Composable
fun DobField(dob: Long?, onDob: (Long) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val now = remember { System.currentTimeMillis() }
    PickerField(
        t(Ui.DATE_OF_BIRTH), dob?.let { t(Ui.DOB_SHOWN, fmtDob(it), Dob.ageOn(it, now)) }, { open = true }, modifier, Icons.Filled.DateRange,
    )
    if (open) {
        val earliest = Dob.earliestAllowed(now)
        val latest = Dob.latestAllowed(now)
        val state = rememberDatePickerState(
            initialSelectedDateMillis = dob,
            initialDisplayedMonthMillis = dob ?: Dob.defaultShown(now),
            yearRange = IntRange(utcYear(earliest), utcYear(latest)),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis in earliest..latest
                override fun isSelectableYear(year: Int) = year in utcYear(earliest)..utcYear(latest)
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(enabled = state.selectedDateMillis != null, onClick = {
                    state.selectedDateMillis?.let(onDob)
                    open = false
                }) { Text(t(Ui.DONE)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(t(Ui.CANCEL)) } },
        ) {
            DatePicker(
                state,
                title = {
                    Column(Modifier.padding(start = 24.dp, end = 16.dp, top = 20.dp)) {
                        Text(t(Ui.DOB_PICKER_TITLE), style = MaterialTheme.typography.labelLarge, color = InkMuted)
                        Text(t(Ui.DOB_HINT), style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                },
                showModeToggle = true,
            )
        }
    }
}

// ---------- Age ----------

@Composable
fun AgePicker(age: Int?, onAge: (Int) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    PickerField(t(Ui.AGE), age?.let { t(Ui.AGE_YEARS, it) }, { open = true }, modifier)
    if (open) {
        var v by remember { mutableIntStateOf(age ?: AgeRange.DEFAULT) }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(t(Ui.HOW_OLD)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    NumberWheel(AgeRange.MIN..AgeRange.MAX, v, { v = it }) { it.toString() }
                    when {
                        v < 20 -> Text(t(Ui.AGE_TEEN_NOTE), color = Amber, fontWeight = FontWeight.SemiBold)
                        v >= 40 -> Text(t(Ui.AGE_40_NOTE), color = Amber, fontWeight = FontWeight.SemiBold)
                        else -> Text(" ")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onAge(v); open = false }) { Text(t(Ui.DONE)) } },
            dismissButton = { TextButton(onClick = { open = false }) { Text(t(Ui.CANCEL)) } },
        )
    }
}

// ---------- Weeks pregnant ----------

fun trimesterText(tr: Trimester) = when (tr) {
    Trimester.FIRST -> t(Ui.TRIMESTER_FIRST); Trimester.SECOND -> t(Ui.TRIMESTER_SECOND); Trimester.THIRD -> t(Ui.TRIMESTER_THIRD)
}

fun stageText(w: Int) = when (Gestation.stage(w)) {
    Gestation.Stage.BEST_FOR_ASPIRIN -> t(Ui.STAGE_BEST_FOR_ASPIRIN)
    Gestation.Stage.ASPIRIN_STILL_POSSIBLE -> t(Ui.STAGE_ASPIRIN_POSSIBLE)
    Gestation.Stage.WATCH -> t(Ui.STAGE_WATCH)
    Gestation.Stage.TERM -> t(Ui.STAGE_TERM)
    Gestation.Stage.OVERDUE -> t(Ui.STAGE_OVERDUE)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeksPicker(weeks: Int?, onWeeks: (Int) -> Unit, modifier: Modifier = Modifier, label: String = t(Ui.WEEKS_PREGNANT)) {
    var open by remember { mutableStateOf(false) }
    PickerField(label, weeks?.let { t(Ui.WEEKS, it) + " · " + trimesterText(Gestation.trimester(it)).substringBefore(" ·") }, { open = true }, modifier)
    if (open) {
        var v by remember { mutableIntStateOf(weeks ?: Gestation.DEFAULT) }
        var lmpOpen by remember { mutableStateOf(false) }
        var lmpNote by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
        if (lmpOpen) {
            val now = remember { System.currentTimeMillis() }
            val picker = rememberDatePickerState(
                initialSelectedDateMillis = now - (v * 7L) * 86_400_000L,
                selectableDates = object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= now
                },
            )
            DatePickerDialog(
                onDismissRequest = { lmpOpen = false },
                confirmButton = {
                    TextButton(onClick = {
                        val chosen = picker.selectedDateMillis
                        val d = chosen?.let { Dating.fromLmp(it, now) }
                        if (d != null) {
                            if (d.inRange) {
                                v = d.weeks
                                lmpNote = true to t(Ui.LMP_RESULT, d.weeks, d.days, fmtDate(d.dueMillis))
                            } else lmpNote = false to t(Ui.LMP_OUT_OF_RANGE, d.weeks)
                        }
                        lmpOpen = false
                    }) { Text(t(Ui.OK)) }
                },
                dismissButton = { TextButton(onClick = { lmpOpen = false }) { Text(t(Ui.CANCEL)) } },
            ) {
                DatePicker(picker, title = { Text(t(Ui.LAST_PERIOD_TITLE), modifier = Modifier.padding(start = 24.dp, top = 16.dp)) })
            }
        }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(t(Ui.HOW_MANY_WEEKS)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    // Jump straight to a trimester, then fine-tune on the wheel.
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                        Trimester.entries.forEach { tr ->
                            FilterChip(
                                selected = Gestation.trimester(v) == tr,
                                onClick = { v = when (tr) { Trimester.FIRST -> 10; Trimester.SECOND -> 20; Trimester.THIRD -> 32 } },
                                label = { Text(trimesterText(tr).substringBefore(" ·")) },
                            )
                        }
                    }
                    NumberWheel(Gestation.MIN..Gestation.MAX, v, { v = it }) { t(Ui.N_WEEKS_SHORT, it) }
                    Text(trimesterText(Gestation.trimester(v)), color = Berry, fontWeight = FontWeight.Bold)
                    Text(t(Ui.ABOUT_MONTHS, Gestation.months(v), Gestation.weeksToDue(v)))
                    Text(stageText(v), color = if (Gestation.stage(v) == Gestation.Stage.OVERDUE) Red else MaterialTheme.colorScheme.onSurface)
                    OutlinedButton(onClick = { lmpOpen = true }, modifier = Modifier.fillMaxWidth()) { Text(t(Ui.USE_LAST_PERIOD)) }
                    lmpNote?.let { (ok, text) -> Text(text, color = if (ok) Green else Red, fontWeight = FontWeight.SemiBold) }
                    Note(t(Ui.WEEKS_UNSURE))
                }
            },
            confirmButton = { TextButton(onClick = { onWeeks(v); open = false }) { Text(t(Ui.DONE)) } },
            dismissButton = { TextButton(onClick = { open = false }) { Text(t(Ui.CANCEL)) } },
        )
    }
}

// ---------- Identity document ----------

fun idTypeText(type: IdType) = when (type) {
    IdType.NATIONAL_ID -> t(Ui.ID_TYPE_NIN); IdType.PASSPORT -> t(Ui.ID_TYPE_PASSPORT)
    IdType.REFUGEE -> t(Ui.ID_TYPE_REFUGEE); IdType.NONE -> t(Ui.ID_TYPE_NONE)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdDocumentFields(type: IdType?, onType: (IdType) -> Unit, number: String, onNumber: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp), modifier = Modifier.fillMaxWidth()) {
        IdType.entries.forEach { ty ->
            val on = type == ty
            FilterChip(
                selected = on, onClick = { onType(ty) },
                label = { Text(idTypeText(ty), style = MaterialTheme.typography.labelLarge) },
                leadingIcon = if (on) { { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) } } else null,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Blush, selectedLabelColor = Berry, selectedLeadingIconColor = Berry,
                    labelColor = Ink,
                ),
            )
        }
    }
    when (type) {
        null -> {}
        IdType.NONE -> Note(t(Ui.ID_NONE_HELP))
        else -> {
            val label = when (type) { IdType.NATIONAL_ID -> t(Ui.NIN_NUMBER); IdType.PASSPORT -> t(Ui.PASSPORT_NUMBER); else -> t(Ui.REFUGEE_NUMBER) }
            OutlinedTextField(
                number, { onNumber(it.uppercase().filter { c -> c.isLetterOrDigit() || c == '-' || c == '/' || c == ' ' }.take(24)) },
                label = { Text(label) },
                placeholder = { Text(type.hint, color = InkMuted.copy(alpha = .6f)) },
                supportingText = { Text(t(Ui.EXAMPLE, type.hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
