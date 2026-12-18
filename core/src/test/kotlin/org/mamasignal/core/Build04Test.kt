package org.mamasignal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IdentityTest {
    @Test fun namesAreTidiedAndJoinedFirstThenSurname() {
        assertEquals("Rose Namatovu", PersonName.full("  rOSE ", "namatovu"))
        assertEquals("Mary-Jane Achieng", PersonName.full("mary-jane", "ACHIENG"))
        assertEquals("Rose" to "Namatovu Nakato", PersonName.split("Rose Namatovu Nakato"))
        assertEquals("Rose" to "", PersonName.split("Rose"))
    }

    @Test fun namesRejectDigitsAndEmpty() {
        assertTrue(PersonName.isValid("Nakato"))
        assertTrue(PersonName.isValid("O'Neil"))
        assertTrue(PersonName.isValid("Àdùkẹ́"))
        assertFalse(PersonName.isValid("Rose2"))
        assertFalse(PersonName.isValid("   "))
    }

    @Test fun ugandanNumbersAcceptEveryCommonWayOfTypingThem() {
        val want = PhoneCheck.Ok("+256772123456")
        assertEquals(want, Phone.check(Country.UGANDA, "772123456"))
        assertEquals(want, Phone.check(Country.UGANDA, "0772 123 456"))
        assertEquals(want, Phone.check(Country.UGANDA, "256772123456"))
        assertEquals(want, Phone.check(Country.UGANDA, "+256-772-123-456"))
    }

    @Test fun badNumbersSayWhatIsWrong() {
        assertEquals(PhoneCheck.Empty, Phone.check(Country.UGANDA, ""))
        assertEquals(PhoneCheck.WrongLength(9), Phone.check(Country.UGANDA, "77212345"))
        assertEquals(PhoneCheck.WrongStart, Phone.check(Country.UGANDA, "412123456"))
        assertEquals(PhoneCheck.Ok("+25779123456"), Phone.check(Country.BURUNDI, "79123456"))
    }

    @Test fun storedNumbersSplitBackForEditing() {
        assertEquals(Country.KENYA to "712345678", Phone.split("+254712345678"))
        assertEquals(Country.UGANDA to "772123456", Phone.split("0772123456"))
        assertEquals("+256 772 123 456", Phone.pretty("+256772123456"))
        assertEquals("700000000", Country.UGANDA.example)
    }

    @Test fun ninPassportAndRefugeeNumbersAreChecked() {
        assertEquals(IdCheck.Ok("CF12345678ABCD"), IdNumber.check(IdType.NATIONAL_ID, "cf1234 5678abcd"))
        assertEquals(IdCheck.BadNin, IdNumber.check(IdType.NATIONAL_ID, "CF123"))
        assertEquals(IdCheck.BadNin, IdNumber.check(IdType.NATIONAL_ID, "1212345678ABCD"))
        assertEquals(IdCheck.Ok("A01234567"), IdNumber.check(IdType.PASSPORT, "a01234567"))
        assertEquals(IdCheck.BadPassport, IdNumber.check(IdType.PASSPORT, "A1"))
        assertEquals(IdCheck.Ok("RN1-1234567"), IdNumber.check(IdType.REFUGEE, "rn1-1234567"))
        assertEquals(IdCheck.Ok("UGA-12345678"), IdNumber.check(IdType.REFUGEE, "UGA-12345678"))
        assertEquals(IdCheck.BadRefugee, IdNumber.check(IdType.REFUGEE, "R#1"))
        assertEquals(IdCheck.Empty, IdNumber.check(IdType.PASSPORT, " "))
        assertEquals(IdCheck.Ok(null), IdNumber.check(IdType.NONE, "anything"))
    }

    @Test fun ninSlipsAndMaskingForLists() {
        assertTrue(IdNumber.ninLooksMale("CM12345678ABCD"))
        assertFalse(IdNumber.ninLooksMale("CF12345678ABCD"))
        assertEquals("••••ABCD", IdNumber.masked("CF12345678ABCD"))
    }

    @Test fun weeksAreClassifiedByTrimesterAndStage() {
        assertEquals(Trimester.FIRST, Gestation.trimester(4))
        assertEquals(Trimester.FIRST, Gestation.trimester(13))
        assertEquals(Trimester.SECOND, Gestation.trimester(14))
        assertEquals(Trimester.SECOND, Gestation.trimester(27))
        assertEquals(Trimester.THIRD, Gestation.trimester(28))
        assertEquals(Trimester.THIRD, Gestation.trimester(42))
        assertEquals(Gestation.Stage.BEST_FOR_ASPIRIN, Gestation.stage(12))
        assertEquals(Gestation.Stage.ASPIRIN_STILL_POSSIBLE, Gestation.stage(18))
        assertEquals(Gestation.Stage.WATCH, Gestation.stage(30))
        assertEquals(Gestation.Stage.TERM, Gestation.stage(38))
        assertEquals(Gestation.Stage.OVERDUE, Gestation.stage(42))
        assertEquals(9, Gestation.months(40))
        assertEquals(1, Gestation.months(4))
        assertEquals(12, Gestation.weeksToDue(28))
    }

    @Test fun pickerRangesMatchValidation() {
        assertTrue(AgeRange.valid(AgeRange.DEFAULT)); assertFalse(AgeRange.valid(9)); assertFalse(AgeRange.valid(56))
        assertTrue(Gestation.valid(Gestation.DEFAULT)); assertFalse(Gestation.valid(3)); assertFalse(Gestation.valid(43))
    }
}

class Build05Test {
    private val day = 24L * 60 * 60 * 1000

    @Test fun lastPeriodGivesWeeksDaysAndDueDate() {
        val now = 20_000 * day + 5 * 60 * 60 * 1000 // mid-morning
        val d = Dating.fromLmp(now - (16 * 7 + 3) * day, now)!!
        assertEquals(16, d.weeks); assertEquals(3, d.days); assertTrue(d.inRange)
        assertEquals((20_000 - 115 + 280) * day, d.dueMillis)
        assertEquals(null, Dating.fromLmp(now + day, now))
        assertFalse(Dating.fromLmp(now - 50 * 7 * day, now)!!.inRange)
        assertFalse(Dating.fromLmp(now - 2 * 7 * day, now)!!.inRange)
    }

    @Test fun correctingWeeksMovesTheRegistrationWeeks() {
        val reg = 1_000 * day
        assertEquals(20, Dating.weeksAtRegistration(24, reg, reg + 4 * 7 * day))
        assertEquals(24, Dating.weeksAtRegistration(24, reg, reg + 2 * day))
    }

    @Test fun searchFindsByNameParishPhoneAndId() {
        fun m(q: String) = MotherSearch.matches(q, "Rose Namatovu", "Kituntu", "+256772123456", "CF12345678ABCD", "ECHIS-77")
        assertTrue(m("")); assertTrue(m("rose")); assertTrue(m("namatovu rose")); assertTrue(m("NAMA")); assertTrue(m("kitun"))
        assertTrue(m("0772 123")); assertTrue(m("772123456")); assertTrue(m("+256772"))
        assertTrue(m("cf1234")); assertTrue(m("5678abcd")); assertTrue(m("echis-77"))
        assertFalse(m("Aisha")); assertFalse(m("0700")); assertFalse(m("12"))
    }
}

class SamplePatternTest {
    private fun last(bp: List<Pair<Int, Int>>, protein: Protein = Protein.NEGATIVE, symptoms: Set<Symptom> = emptySet()): AlertLevel {
        val h = mutableListOf<Reading>(); var level = AlertLevel.GREEN
        bp.forEachIndexed { i, (s, d) ->
            val r = Reading(i * 21L * 86_400_000, 20 + i * 3, s, d, if (i == bp.size - 1) protein else Protein.NEGATIVE,
                if (i == bp.size - 1) symptoms else emptySet(), false, ReadingSource.BLUETOOTH)
            level = AlertEngine.assess(h, r).level; h += r
        }
        return level
    }

    @Test fun sampleMothersShowGreenYellowAndRed() {
        assertEquals(AlertLevel.GREEN, last(listOf(112 to 72, 114 to 74, 110 to 70)))
        assertEquals(AlertLevel.YELLOW, last(listOf(110 to 70, 118 to 76, 126 to 82, 134 to 86)))
        assertEquals(AlertLevel.RED, last(listOf(124 to 80, 132 to 84, 152 to 98), Protein.TWO_PLUS, setOf(Symptom.SEVERE_HEADACHE)))
        assertEquals(AlertLevel.RED, last(listOf(118 to 76, 128 to 84, 146 to 94), Protein.ONE_PLUS))
    }
}

class DobTest {
    private fun d(s: String) = Dob.fromIso(s)!!

    @Test fun ageCountsWholeYearsAndBirthdays() {
        assertEquals(22, Dob.ageOn(d("2004-03-12"), d("2026-12-18")))
        assertEquals(21, Dob.ageOn(d("2004-12-19"), d("2026-12-18")))
        assertEquals(22, Dob.ageOn(d("2004-12-18"), d("2026-12-18")))
        assertEquals(1, Dob.ageOn(d("2024-02-29"), d("2025-03-01")))
    }

    @Test fun pickerLimitsMatchTheAgeRange() {
        val now = d("2026-12-18") + 9 * 3_600_000
        assertEquals("2016-12-18", Dob.iso(Dob.latestAllowed(now)))
        assertEquals("1970-12-19", Dob.iso(Dob.earliestAllowed(now)))
        assertEquals(AgeRange.MIN, Dob.ageOn(Dob.latestAllowed(now), now))
        assertEquals(AgeRange.MAX, Dob.ageOn(Dob.earliestAllowed(now), now))
        assertTrue(Dob.valid(d("2004-03-12"), now))
        assertFalse(Dob.valid(d("2020-01-01"), now))
        assertFalse(Dob.valid(d("1960-01-01"), now))
        assertFalse(Dob.valid(null, now))
        assertEquals("2002-12-18", Dob.iso(Dob.defaultShown(now)))
        assertEquals(null, Dob.fromIso("12/03/2004"))
    }
}

class ProfileTest {
    private val day = 86_400_000L

    @Test fun bmiBandsAndRisk() {
        assertEquals(22.9, Body.bmi(160, 58.6))
        assertEquals(null, Body.bmi(null, 60.0))
        assertEquals(BmiBand.NORMAL, Body.band(22.9))
        assertEquals(BmiBand.OBESE, Body.band(31.0))
        assertEquals(setOf(RiskFactor.OBESITY), ProfileRisk.derived(MotherProfile(heightCm = 155, weightKg = 90.0)))
        assertEquals(emptySet(), ProfileRisk.derived(MotherProfile(heightCm = 155, weightKg = 80.0)))
    }

    @Test fun historyAndConditionsAddTheRightRiskFactors() {
        val p = MotherProfile(gravida = 1, pastProblems = setOf(PastProblem.PRE_ECLAMPSIA, PastProblem.CAESAREAN),
            conditions = setOf(Condition.DIABETES, Condition.SICKLE_CELL))
        assertEquals(setOf(RiskFactor.PREVIOUS_PRE_ECLAMPSIA, RiskFactor.DIABETES, RiskFactor.FIRST_PREGNANCY), ProfileRisk.derived(p))
        assertTrue(RiskScreening.screen(ProfileRisk.derived(p), 24).highRisk)
    }

    @Test fun nutritionAndAnaemiaFlags() {
        assertTrue(Body.muacLow(225)); assertFalse(Body.muacLow(230)); assertFalse(Body.muacLow(null))
        assertTrue(Body.anaemic(10.4)); assertFalse(Body.anaemic(11.0))
        assertTrue(Body.severelyAnaemic(6.8)); assertFalse(Body.severelyAnaemic(7.5))
        assertTrue(BloodGroup.O_NEG.rhesusNegative); assertFalse(BloodGroup.AB_POS.rhesusNegative)
    }

    @Test fun parityAndLastPeriodAreChecked() {
        val now = 20_000 * day
        assertEquals(ProfileCheck.Ok, ProfileRules.check(MotherProfile(gravida = 3, parity = 2), 20, now))
        assertEquals(ProfileCheck.ParityTooHigh, ProfileRules.check(MotherProfile(gravida = 2, parity = 2), 20, now))
        assertEquals(ProfileCheck.Ok, ProfileRules.check(MotherProfile(lmp = now - 21 * 7 * day), 20, now))
        assertEquals(ProfileCheck.LmpDoesNotMatchWeeks, ProfileRules.check(MotherProfile(lmp = now - 30 * 7 * day), 20, now))
    }

    @Test fun progressCountsFinishedParts() {
        assertEquals(0, ProfileProgress.percent(MotherProfile()))
        val half = MotherProfile(kinName = "Paul", kinPhone = "+256700000001", decisionMaker = DecisionMaker.HERSELF,
            landmark = "Behind the church", gravida = 1, parity = 0, language = Language.LUGANDA)
        assertEquals(57, ProfileProgress.percent(half))
        assertEquals("RN", initials("Rose", "Namatovu", "Rose Namatovu"))
        assertEquals("AK", initials("", "", "Aisha Kato"))
    }
}
