package org.mamasignal.core

/**
 * Rules for the details a health worker types at registration: names, phone numbers, identity documents,
 * age and weeks of pregnancy. Pure Kotlin so they are tested on any computer and shared by every screen.
 */

// ---------- Names ----------

object PersonName {
    /** Letters in any alphabet, spaces, hyphens and apostrophes; 1 to 40 characters. */
    private val ALLOWED = Regex("^[\\p{L}][\\p{L}\\p{M} '’-]{0,39}$")

    /** Tidies spaces and capitalises each part: "  nAMATOVU  rose " → "Namatovu Rose". */
    fun tidy(raw: String): String = raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .joinToString(" ") { part -> part.split('-').joinToString("-") { w -> w.lowercase().replaceFirstChar { it.titlecase() } } }

    fun isValid(raw: String): Boolean = tidy(raw).let { it.isNotEmpty() && ALLOWED.matches(it) }

    /** Display name, first name then surname. */
    fun full(first: String, surname: String): String = listOf(tidy(first), tidy(surname)).filter { it.isNotEmpty() }.joinToString(" ")

    /** Best guess for records saved before names were split: first word is the first name, the rest the surname. */
    fun split(full: String): Pair<String, String> {
        val t = full.trim().split(Regex("\\s+"), limit = 2)
        return (t.getOrNull(0) ?: "") to (t.getOrNull(1) ?: "")
    }
}

// ---------- Phone numbers ----------

/**
 * Countries a health worker in Uganda is likely to meet, Uganda first. [example] is the hint shown in the
 * empty box; [digits] the length of the number after the country code; [starts] the first digits a mobile
 * number may begin with (empty means any).
 */
enum class Country(val iso: String, val flag: String, val label: String, val dialCode: String, val digits: Int, val example: String, val starts: List<String>) {
    UGANDA("UG", "🇺🇬", "Uganda", "256", 9, "700000000", listOf("7")),
    KENYA("KE", "🇰🇪", "Kenya", "254", 9, "712345678", listOf("7", "1")),
    TANZANIA("TZ", "🇹🇿", "Tanzania", "255", 9, "712345678", listOf("6", "7")),
    RWANDA("RW", "🇷🇼", "Rwanda", "250", 9, "781234567", listOf("7")),
    SOUTH_SUDAN("SS", "🇸🇸", "South Sudan", "211", 9, "912345678", listOf("9")),
    DR_CONGO("CD", "🇨🇩", "DR Congo", "243", 9, "812345678", listOf("8", "9")),
    BURUNDI("BI", "🇧🇮", "Burundi", "257", 8, "79123456", listOf("6", "7")),
    ETHIOPIA("ET", "🇪🇹", "Ethiopia", "251", 9, "912345678", listOf("7", "9")),
    SOMALIA("SO", "🇸🇴", "Somalia", "252", 9, "612345678", listOf("6", "7", "9"));

    val prefix get() = "+$dialCode"
}

sealed interface PhoneCheck {
    data class Ok(val e164: String) : PhoneCheck
    data object Empty : PhoneCheck
    data class WrongLength(val expected: Int) : PhoneCheck
    data object WrongStart : PhoneCheck
}

object Phone {
    /**
     * Turns what was typed into an international number. Accepts spaces and dashes, a leading 0
     * ("0772 123456"), or the country code typed again ("256772123456", "+256 772…").
     */
    fun check(country: Country, typed: String): PhoneCheck {
        var d = typed.filter { it.isDigit() }
        if (d.isEmpty()) return PhoneCheck.Empty
        if (d.startsWith(country.dialCode) && d.length == country.dialCode.length + country.digits) d = d.drop(country.dialCode.length)
        if (d.startsWith("0") && d.length == country.digits + 1) d = d.drop(1)
        if (d.length != country.digits) return PhoneCheck.WrongLength(country.digits)
        if (country.starts.isNotEmpty() && country.starts.none { d.startsWith(it) }) return PhoneCheck.WrongStart
        return PhoneCheck.Ok(country.prefix + d)
    }

    /** Only the digits the box should hold: no letters, never longer than a national number with a leading 0. */
    fun clean(country: Country, typed: String): String = typed.filter { it.isDigit() }.take(country.digits + country.dialCode.length)

    /** Splits a stored number back into country and local digits, for editing. Unknown codes fall back to Uganda. */
    fun split(stored: String?): Pair<Country, String> {
        val d = stored?.filter { it.isDigit() }.orEmpty()
        val c = Country.entries.firstOrNull { d.startsWith(it.dialCode) && d.length == it.dialCode.length + it.digits }
        return if (c != null) c to d.drop(c.dialCode.length) else Country.UGANDA to d.removePrefix("0")
    }

    /** "+256772123456" → "+256 772 123 456" for reading aloud or on screen. */
    fun pretty(e164: String?): String {
        if (e164.isNullOrBlank()) return ""
        val (c, local) = split(e164)
        return if (local.length == c.digits) "${c.prefix} ${local.chunked(3).joinToString(" ")}" else e164
    }
}

// ---------- Identity documents ----------

enum class IdType(val label: String, val numberLabel: String, val hint: String) {
    NATIONAL_ID("National ID (NIN)", "NIN", "CF12345678ABCD"),
    PASSPORT("Passport", "Passport number", "A01234567"),
    REFUGEE("Refugee ID", "Refugee number", "RN1-1234567"),
    NONE("No ID yet", "", "");
}

sealed interface IdCheck {
    data class Ok(val number: String?) : IdCheck
    data object Empty : IdCheck
    data object BadNin : IdCheck
    data object BadPassport : IdCheck
    data object BadRefugee : IdCheck
}

object IdNumber {
    /** Ugandan NIN: 14 letters and digits, beginning with two letters (C for citizen, then M or F). */
    private val NIN = Regex("^[A-Z]{2}[A-Z0-9]{12}$")
    /** Passports: 6 to 12 letters and digits (Ugandan: one letter and 8 digits). */
    private val PASSPORT = Regex("^[A-Z0-9]{6,12}$")
    /** Refugee numbers in Uganda come in several formats (OPM, UNHCR ProGres): letters, digits, - and /, 4 to 24 long. */
    private val REFUGEE = Regex("^[A-Z0-9][A-Z0-9/-]{3,23}$")

    /** Upper case, no spaces: what is stored and compared. */
    fun normalise(raw: String): String = raw.uppercase().filter { !it.isWhitespace() }

    fun check(type: IdType, raw: String): IdCheck {
        if (type == IdType.NONE) return IdCheck.Ok(null)
        val n = normalise(raw)
        if (n.isEmpty()) return IdCheck.Empty
        return when (type) {
            IdType.NATIONAL_ID -> if (NIN.matches(n)) IdCheck.Ok(n) else IdCheck.BadNin
            IdType.PASSPORT -> if (PASSPORT.matches(n)) IdCheck.Ok(n) else IdCheck.BadPassport
            IdType.REFUGEE -> if (REFUGEE.matches(n)) IdCheck.Ok(n) else IdCheck.BadRefugee
            IdType.NONE -> IdCheck.Ok(null)
        }
    }

    /** In a Ugandan NIN the second letter is M for a man and F for a woman, so "CM…" for a mother is probably a typing slip. */
    fun ninLooksMale(number: String): Boolean = normalise(number).let { it.length == 14 && it[1] == 'M' }

    /** Shows only the last 4 characters, for lists and SMS: "CF12345678ABCD" → "••••ABCD". */
    fun masked(number: String?): String = if (number.isNullOrBlank()) "" else "••••" + number.takeLast(4)
}

// ---------- Age and stage of pregnancy ----------

object AgeRange {
    const val MIN = 10
    const val MAX = 55
    const val DEFAULT = 24
    fun valid(a: Int?) = a != null && a in MIN..MAX
}

enum class Trimester(val label: String, val weeks: IntRange) {
    FIRST("1st trimester", 4..13), SECOND("2nd trimester", 14..27), THIRD("3rd trimester", 28..42);
}

object Gestation {
    const val MIN = 4
    const val MAX = 42
    const val DEFAULT = 16

    fun valid(w: Int?) = w != null && w in MIN..MAX

    fun trimester(weeks: Int): Trimester = Trimester.entries.first { weeks <= it.weeks.last }

    /** About how many months pregnant, as mothers often say it (4 weeks ≈ 1 month; 40 weeks ≈ 9 months). */
    fun months(weeks: Int): Int = ((weeks * 9 + 20) / 40).coerceIn(1, 10)

    /** Weeks left until the due date at 40 weeks; 0 once due. */
    fun weeksToDue(weeks: Int): Int = (40 - weeks).coerceAtLeast(0)

    enum class Stage { BEST_FOR_ASPIRIN, ASPIRIN_STILL_POSSIBLE, WATCH, TERM, OVERDUE }

    /**
     * What the stage means for pre-eclampsia care. Aspirin works best started before 16 weeks and is offered up to
     * 20; pre-eclampsia is diagnosed from 20 weeks; 37 weeks is term; past 41 weeks needs the facility.
     */
    fun stage(weeks: Int): Stage = when {
        weeks < 16 -> Stage.BEST_FOR_ASPIRIN
        weeks < 20 -> Stage.ASPIRIN_STILL_POSSIBLE
        weeks < 37 -> Stage.WATCH
        weeks <= 41 -> Stage.TERM
        else -> Stage.OVERDUE
    }
}

// ---------- Dating from the last menstrual period ----------

/** [weeks] and [days] pregnant on the day asked; [dueMillis] is 280 days after the first day of the last period. */
data class LmpDating(val weeks: Int, val days: Int, val dueMillis: Long) {
    val inRange: Boolean get() = Gestation.valid(weeks)
}

object Dating {
    private const val DAY = 24L * 60 * 60 * 1000

    /** Null when the date is in the future. Uses whole days, so the time of day does not matter. */
    fun fromLmp(lmpMillis: Long, nowMillis: Long): LmpDating? {
        val daysSince = Math.floorDiv(nowMillis, DAY) - Math.floorDiv(lmpMillis, DAY)
        if (daysSince < 0) return null
        return LmpDating((daysSince / 7).toInt(), (daysSince % 7).toInt(), Math.floorDiv(lmpMillis, DAY) * DAY + 280 * DAY)
    }

    /** The weeks she was at registration, given how many weeks she is now: used when a health worker corrects her weeks. */
    fun weeksAtRegistration(weeksNow: Int, registeredAt: Long, nowMillis: Long): Int =
        weeksNow - ((nowMillis - registeredAt) / (7 * DAY)).toInt()
}

// ---------- Searching the mothers list ----------

object MotherSearch {
    /**
     * True when [query] matches her name (any order, any case, part of a word), parish, phone number
     * (3 or more digits, with or without the leading 0 or country code), ID number or eCHIS ID.
     */
    fun matches(query: String, name: String, parish: String, phone: String?, idNumber: String?, echisId: String?): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        val words = q.lowercase().split(Regex("\\s+"))
        val text = "$name $parish".lowercase()
        if (words.all { text.contains(it) }) return true
        val digits = q.filter { it.isDigit() }
        if (digits.length >= 3 && digits.length == q.count { !it.isWhitespace() && it != '-' && it != '+' }) {
            val p = phone?.filter { it.isDigit() }.orEmpty()
            if (p.contains(digits) || p.contains(digits.removePrefix("0"))) return true
        }
        val compact = IdNumber.normalise(q)
        if (compact.length >= 3) {
            if (idNumber?.contains(compact) == true) return true
            if (echisId?.uppercase()?.contains(compact) == true) return true
        }
        return false
    }
}

// ---------- Date of birth ----------

object Dob {
    private val UTC = java.time.ZoneOffset.UTC

    /** Whole years old on [nowMillis]. Dates are compared as calendar days in UTC, the way the date picker returns them. */
    fun ageOn(dobMillis: Long, nowMillis: Long): Int {
        val dob = java.time.Instant.ofEpochMilli(dobMillis).atZone(UTC).toLocalDate()
        val now = java.time.Instant.ofEpochMilli(nowMillis).atZone(UTC).toLocalDate()
        return java.time.Period.between(dob, now).years
    }

    /** Latest and earliest birth dates the picker allows, so that her age is within [AgeRange]. */
    fun latestAllowed(nowMillis: Long): Long = shiftYears(nowMillis, -AgeRange.MIN)
    fun earliestAllowed(nowMillis: Long): Long = shiftYears(nowMillis, -(AgeRange.MAX + 1)) + DAY

    fun valid(dobMillis: Long?, nowMillis: Long): Boolean =
        dobMillis != null && dobMillis in earliestAllowed(nowMillis)..latestAllowed(nowMillis)

    /** Where the calendar opens when nothing is chosen yet: the same day, [AgeRange.DEFAULT] years ago. */
    fun defaultShown(nowMillis: Long): Long = shiftYears(nowMillis, -AgeRange.DEFAULT)

    /** "2004-03-12": how it is sent to the server and to FHIR. */
    fun iso(dobMillis: Long): String = java.time.Instant.ofEpochMilli(dobMillis).atZone(UTC).toLocalDate().toString()

    fun fromIso(text: String): Long? = runCatching { java.time.LocalDate.parse(text).atStartOfDay(UTC).toInstant().toEpochMilli() }.getOrNull()

    private const val DAY = 24L * 60 * 60 * 1000
    private fun shiftYears(millis: Long, years: Int): Long {
        val d = java.time.Instant.ofEpochMilli(millis).atZone(UTC).toLocalDate().plusYears(years.toLong())
        return d.atStartOfDay(UTC).toInstant().toEpochMilli()
    }
}
