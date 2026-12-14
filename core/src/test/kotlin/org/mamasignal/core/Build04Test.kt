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
