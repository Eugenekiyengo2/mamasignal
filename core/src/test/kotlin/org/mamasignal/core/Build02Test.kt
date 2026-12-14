package org.mamasignal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StripReaderTest {
    private fun solid(r: Int, g: Int, b: Int, w: Int = 40, h: Int = 30) =
        IntArray(w * h) { (0xFF shl 24) or (r shl 16) or (g shl 8) or b }

    @Test fun yellowPadIsNegative() {
        val res = StripReader.read(solid(217, 214, 74), 40, 30)
        assertEquals(Protein.NEGATIVE, res.suggestion); assertNull(res.problem)
    }

    @Test fun greenPadIsOnePlus() {
        assertEquals(Protein.ONE_PLUS, StripReader.classify(151, 194, 90).suggestion)
    }

    @Test fun blueGreenPadIsThreePlus() {
        assertEquals(Protein.THREE_PLUS, StripReader.classify(75, 154, 124).suggestion)
    }

    @Test fun onlyTheCentreIsRead() {
        val w = 50; val h = 50
        val px = solid(255, 255, 255, w, h) // white border, as when the strip lies on paper
        for (y in 20 until 30) for (x in 20 until 30) px[y * w + x] = (0xFF shl 24) or (151 shl 16) or (194 shl 8) or 90
        assertEquals(Protein.ONE_PLUS, StripReader.read(px, w, h, fraction = 0.2).suggestion)
    }

    @Test fun badPhotosAreRejected() {
        assertEquals(StripReader.Problem.TOO_DARK, StripReader.classify(20, 25, 10).problem)
        assertEquals(StripReader.Problem.GLARE_OR_WASHED_OUT, StripReader.classify(250, 250, 245).problem)
        assertEquals(StripReader.Problem.NOT_A_PAD_COLOUR, StripReader.classify(200, 40, 60).problem)
    }

    @Test fun confidenceIsHighNearAChartColourAndLowBetweenTwo() {
        assertTrue(StripReader.classify(151, 194, 90).confidence > 0.75)
        // Hue about 77, half way between trace (69) and 1+ (85).
        val between = StripReader.classify(160, 200, 60)
        assertTrue(between.confidence < 0.65, "confidence ${between.confidence}")
    }
}

class PinLockoutTest {
    @Test fun fourFailuresDoNotLock() {
        var s = PinLockout.State()
        repeat(4) { s = PinLockout.onFailure(s, 0) }
        assertFalse(PinLockout.isLocked(s, 0))
    }

    @Test fun fifthFailureLocksFiveMinutesThenDoubles() {
        var s = PinLockout.State()
        repeat(5) { s = PinLockout.onFailure(s, 1000) }
        assertTrue(PinLockout.isLocked(s, 1000))
        assertEquals(PinLockout.FIRST_LOCK_MS, PinLockout.remainingMs(s, 1000))
        s = PinLockout.onFailure(s, 2000)
        assertEquals(2 * PinLockout.FIRST_LOCK_MS, PinLockout.remainingMs(s, 2000))
        repeat(10) { s = PinLockout.onFailure(s, 3000) }
        assertEquals(PinLockout.MAX_LOCK_MS, PinLockout.remainingMs(s, 3000))
        assertEquals(PinLockout.State(), PinLockout.onSuccess())
    }
}

class PhraseBookTest {
    @Test fun englishAlwaysWorks() {
        val t = PhraseBook().text(Phrase.RESULT_RED, Language.ENGLISH)
        assertFalse(t.isFallback); assertEquals(Language.ENGLISH, t.language)
    }

    @Test fun missingTranslationFallsBackToEnglishAndIsMarked() {
        val t = PhraseBook().text(Phrase.RESULT_RED, Language.LUGANDA)
        assertTrue(t.isFallback); assertEquals(Phrase.RESULT_RED.english, t.text)
    }

    @Test fun csvTranslationsLoad() {
        val csv = "key,en,sw,lg\nRESULT_GREEN,\"Good, keep coming\",\"TEST SW, \"\"quoted\"\"\",\nUNKNOWN,x,y,z\n"
        val book = PhraseBook.fromCsv(csv)
        assertEquals("TEST SW, \"quoted\"", book.text(Phrase.RESULT_GREEN, Language.SWAHILI).text)
        assertTrue(book.text(Phrase.RESULT_GREEN, Language.LUGANDA).isFallback)
        assertEquals(1.0 / Phrase.entries.size, book.coverage(Language.SWAHILI))
    }

    @Test fun templateRoundTrips() {
        val csv = PhraseBook.templateCsv()
        val rows = PhraseBook.parseCsv(csv)
        assertEquals(Phrase.entries.size + 1, rows.size)
        assertEquals(Language.entries.size + 1, rows[1].size)
        assertEquals(Phrase.Q_SEVERE_HEADACHE.english, rows[1][1])
    }

    @Test fun everySymptomHasAPhrase() {
        Symptom.entries.forEach { assertEquals(it.question, Phrase.forSymptom(it).english) }
    }
}
