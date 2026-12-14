package org.mamasignal.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import org.mamasignal.app.data.MotherEntity
import org.mamasignal.core.AgeRange
import org.mamasignal.core.Country
import org.mamasignal.core.Gestation
import org.mamasignal.core.IdCheck
import org.mamasignal.core.IdNumber
import org.mamasignal.core.IdType
import org.mamasignal.core.PersonName
import org.mamasignal.core.Phone
import org.mamasignal.core.PhoneCheck
import org.mamasignal.core.Ui

/** Her details as typed, shared by the registration and edit screens. */
class MotherForm(existing: MotherEntity? = null, weeksNow: Int? = null) {
    private val split = existing?.let { if (it.firstName.isNotBlank()) it.firstName to it.surname else PersonName.split(it.name) }
    private val phoneSplit = Phone.split(existing?.phone)

    var first by mutableStateOf(split?.first ?: "")
    var surname by mutableStateOf(split?.second ?: "")
    var age by mutableStateOf(existing?.ageYears)
    var weeks by mutableStateOf(weeksNow)
    var parish by mutableStateOf(existing?.parish ?: "")
    var country by mutableStateOf(phoneSplit.first)
    var phone by mutableStateOf(phoneSplit.second)
    var echis by mutableStateOf(existing?.echisId ?: "")
    var idType by mutableStateOf(existing?.idType?.let { n -> IdType.entries.find { it.name == n } })
    var idNumber by mutableStateOf(existing?.idNumber ?: "")
    var ninWarned by mutableStateOf(false)

    /** What will be saved, once [problem] returns null. */
    data class Checked(val age: Int, val weeks: Int?, val phone: String?, val idType: IdType, val idNumber: String?)

    /**
     * The first thing to fix, or null when everything is fine. [needWeeks] is false after the birth, when weeks no
     * longer apply. A NIN that looks like a man's is flagged once; saving again keeps it.
     */
    fun problem(needWeeks: Boolean = true): String? {
        val phoneCheck: PhoneCheck = Phone.check(country, phone)
        val type = idType
        val idCheck: IdCheck? = type?.let { IdNumber.check(it, idNumber) }
        return when {
            first.isBlank() -> t(Ui.ENTER_FIRST_NAME)
            surname.isBlank() -> t(Ui.ENTER_SURNAME)
            !PersonName.isValid(first) || !PersonName.isValid(surname) -> t(Ui.NAME_LETTERS_ONLY)
            !AgeRange.valid(age) -> t(Ui.ENTER_AGE)
            needWeeks && !Gestation.valid(weeks) -> t(Ui.ENTER_WEEKS)
            parish.isBlank() -> t(Ui.ENTER_PARISH)
            phoneCheck != PhoneCheck.Empty && phoneCheck !is PhoneCheck.Ok -> phoneProblem(country, phoneCheck)
            else -> null
        } ?: when (idCheck) {
            null -> t(Ui.CHOOSE_ID_TYPE)
            IdCheck.Empty -> t(Ui.ENTER_ID_NUMBER)
            IdCheck.BadNin -> t(Ui.BAD_NIN)
            IdCheck.BadPassport -> t(Ui.BAD_PASSPORT)
            IdCheck.BadRefugee -> t(Ui.BAD_REFUGEE)
            is IdCheck.Ok -> if (type == IdType.NATIONAL_ID && !ninWarned && IdNumber.ninLooksMale(idNumber)) {
                ninWarned = true
                t(Ui.NIN_LOOKS_MALE)
            } else null
        }
    }

    /** Call only after [problem] returned null. */
    fun checked(): Checked = Checked(
        age = age ?: AgeRange.DEFAULT,
        weeks = weeks,
        phone = (Phone.check(country, phone) as? PhoneCheck.Ok)?.e164,
        idType = idType ?: IdType.NONE,
        idNumber = (idType?.let { IdNumber.check(it, idNumber) } as? IdCheck.Ok)?.number,
    )
}

@Composable
fun MotherFormFields(f: MotherForm, showWeeks: Boolean = true, weeksLabel: String = t(Ui.WEEKS_PREGNANT)) {
    NameFields(f.first, { f.first = it }, f.surname, { f.surname = it })
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AgePicker(f.age, { f.age = it }, Modifier.weight(1f))
        if (showWeeks) WeeksPicker(f.weeks, { f.weeks = it }, Modifier.weight(1.4f), weeksLabel)
    }
    if (showWeeks) f.weeks?.let { w -> Note(stageText(w)) }
    OutlinedTextField(
        f.parish, { f.parish = it }, label = { Text(t(Ui.PARISH)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth(),
    )
    PhoneField(t(Ui.HER_PHONE), f.country, { f.country = it }, f.phone, { f.phone = it })
    IdDocumentFields(f.idType, { f.idType = it; f.ninWarned = false }, f.idNumber, { f.idNumber = it; f.ninWarned = false })
    OutlinedTextField(f.echis, { f.echis = it.take(64) }, label = { Text(t(Ui.ECHIS_ID)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Note(t(Ui.ECHIS_ID_HELP))
}
