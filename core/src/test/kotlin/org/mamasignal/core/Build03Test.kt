package org.mamasignal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UiBookTest {
    @Test fun englishWithArguments() {
        assertEquals("Wrong PIN. 3 tries left before the app locks.", UiBook().get(Ui.WRONG_PIN_TRIES_LEFT, Language.ENGLISH, 3))
        assertEquals("Last check 2 Mar: 146/95, urine 1+", UiBook().get(Ui.LAST_CHECK, Language.LUGANDA, "2 Mar", "146/95", "1+"))
    }

    @Test fun translationUsedWhenPlaceholdersMatch() {
        val book = UiBook.fromCsv("key,en,sw\nCOUNT_RED,\"{0} red\",\"TEST {0} SW\"\nSAVE,Save,TEST-SAVE\n")
        assertEquals("TEST 4 SW", book.get(Ui.COUNT_RED, Language.SWAHILI, 4))
        assertEquals("TEST-SAVE", book.get(Ui.SAVE, Language.SWAHILI))
        assertEquals("Save", book.get(Ui.SAVE, Language.ACHOLI))
    }

    @Test fun brokenPlaceholdersFallBackToEnglishAndAreReported() {
        val book = UiBook.fromCsv("key,en,lg\nCOUNT_RED,\"{0} red\",\"TEST without number\"\nCANCEL,Cancel,\"TEST {0}\"\n")
        assertEquals("4 red", book.get(Ui.COUNT_RED, Language.LUGANDA, 4))
        assertEquals("Cancel", book.get(Ui.CANCEL, Language.LUGANDA))
        assertEquals(setOf(Ui.COUNT_RED, Ui.CANCEL), book.problems().map { it.second }.toSet())
        assertEquals(0.0, book.coverage(Language.LUGANDA))
    }

    @Test fun riskFactorAndOutcomeNamesTranslate() {
        val book = UiBook.fromCsv("key,en,ach\nRF_FIRST_PREGNANCY,First pregnancy,TEST-ACH\nOUT_STILLBIRTH,Stillbirth,\n")
        assertEquals("TEST-ACH", book.label(RiskFactor.FIRST_PREGNANCY, Language.ACHOLI))
        assertEquals("Stillbirth", book.label(Outcome.STILLBIRTH, Language.ACHOLI))
        assertEquals("First pregnancy", book.label(RiskFactor.FIRST_PREGNANCY, Language.SWAHILI))
    }

    @Test fun templateCoversEveryKeyAndRoundTrips() {
        val rows = PhraseBook.parseCsv(UiBook.templateCsv())
        assertEquals(Ui.entries.size + RiskFactor.entries.size + Outcome.entries.size + 1, rows.size)
        assertEquals(Ui.STRIP_SUGGESTION.en, rows.first { it[0] == "STRIP_SUGGESTION" }[1])
    }

    @Test fun keysAreUniqueAndEnglishIsNeverBlank() {
        assertTrue(Ui.entries.all { it.en.isNotBlank() })
        assertEquals(Ui.entries.size, Ui.entries.map { it.name }.toSet().size)
    }
}

class OutcomeTest {
    @Test fun encodeParseRoundTrip() {
        val set = setOf(Outcome.STILLBIRTH, Outcome.PRE_ECLAMPSIA_DIAGNOSED)
        assertEquals("PRE_ECLAMPSIA_DIAGNOSED,STILLBIRTH", Outcome.encode(set))
        assertEquals(set, Outcome.parse("STILLBIRTH, PRE_ECLAMPSIA_DIAGNOSED,UNKNOWN"))
        assertEquals(emptySet(), Outcome.parse(null))
    }

    @Test fun namesMatchTheServerList() {
        // server/src/app.js OUTCOMES must list the same names.
        assertEquals(
            listOf("LIVE_BIRTH_WELL", "PRE_ECLAMPSIA_DIAGNOSED", "ECLAMPSIA", "STILLBIRTH", "NEONATAL_DEATH", "MATERNAL_DEATH", "PREGNANCY_LOSS", "MOVED_AWAY"),
            Outcome.entries.map { it.name },
        )
    }
}
