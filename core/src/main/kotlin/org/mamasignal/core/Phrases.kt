package org.mamasignal.core

/**
 * Words the app says to the mother (shown and read aloud). Each phrase has a stable key, used as the
 * recorded audio file name: voice/<language code>/<key>.mp3.
 *
 * Only English is filled in. Every other language must be translated and recorded by native speakers and
 * checked by a clinician. Until then the app falls back to English for that phrase and marks it.
 */
enum class Language(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    LUGANDA("lg", "Luganda"),
    RUNYANKOLE("nyn", "Runyankole"),
    ACHOLI("ach", "Acholi"),
    SWAHILI("sw", "Kiswahili"),
}

enum class Phrase(val english: String) {
    Q_SEVERE_HEADACHE(Symptom.SEVERE_HEADACHE.question),
    Q_BLURRED_VISION(Symptom.BLURRED_VISION.question),
    Q_UPPER_BELLY_PAIN(Symptom.UPPER_BELLY_PAIN.question),
    Q_SUDDEN_SWELLING(Symptom.SUDDEN_SWELLING.question),
    Q_HARD_TO_BREATHE(Symptom.HARD_TO_BREATHE.question),
    Q_LESS_FETAL_MOVEMENT(Symptom.LESS_FETAL_MOVEMENT.question),
    Q_FIT_OR_CONVULSION(Symptom.FIT_OR_CONVULSION.question),
    RESULT_GREEN("Your check today is good. Keep coming for your checks."),
    RESULT_YELLOW("Your check needs attention. Please go to the health centre within one day."),
    RESULT_RED("This is serious. You need to go to the health centre today. We will help you get there."),
    PREVENTION_REFERRAL("You have a higher chance of high blood pressure in pregnancy. Please visit the health centre this week about medicine that can help prevent it."),
    POSTPARTUM_REMINDER("High blood pressure can start after birth too. We will check you again in the coming weeks."),
    DANGER_SIGNS_ADVICE("If you get a bad headache, blurred vision, pain under your ribs or a fit, go to the health centre at once."),
    ;

    companion object {
        fun forSymptom(s: Symptom): Phrase = when (s) {
            Symptom.SEVERE_HEADACHE -> Q_SEVERE_HEADACHE
            Symptom.BLURRED_VISION -> Q_BLURRED_VISION
            Symptom.UPPER_BELLY_PAIN -> Q_UPPER_BELLY_PAIN
            Symptom.SUDDEN_SWELLING -> Q_SUDDEN_SWELLING
            Symptom.HARD_TO_BREATHE -> Q_HARD_TO_BREATHE
            Symptom.LESS_FETAL_MOVEMENT -> Q_LESS_FETAL_MOVEMENT
            Symptom.FIT_OR_CONVULSION -> Q_FIT_OR_CONVULSION
        }

        fun forResult(level: AlertLevel): Phrase = when (level) {
            AlertLevel.GREEN -> RESULT_GREEN
            AlertLevel.YELLOW -> RESULT_YELLOW
            AlertLevel.RED -> RESULT_RED
        }
    }
}

data class PhraseText(val text: String, val language: Language, val isFallback: Boolean)

/** Holds translations, usually loaded from translations.csv in the app's assets. */
class PhraseBook(private val translations: Map<Language, Map<Phrase, String>> = emptyMap()) {

    fun text(p: Phrase, lang: Language): PhraseText {
        if (lang == Language.ENGLISH) return PhraseText(p.english, Language.ENGLISH, false)
        val t = translations[lang]?.get(p)?.takeIf { it.isNotBlank() }
        return if (t != null) PhraseText(t, lang, false) else PhraseText(p.english, Language.ENGLISH, true)
    }

    fun coverage(lang: Language): Double =
        if (lang == Language.ENGLISH) 1.0 else Phrase.entries.count { translations[lang]?.get(it)?.isNotBlank() == true } / Phrase.entries.size.toDouble()

    companion object {
        /**
         * CSV with header: key,en,lg,nyn,ach,sw (any order after key). Fields may be quoted with double quotes.
         * Unknown keys and columns are ignored.
         */
        fun fromCsv(csv: String): PhraseBook {
            val rows = parseCsv(csv)
            if (rows.isEmpty()) return PhraseBook()
            val header = rows.first()
            val langCols = header.mapIndexedNotNull { i, h -> Language.entries.find { it.code == h.trim() }?.let { i to it } }
            val map = mutableMapOf<Language, MutableMap<Phrase, String>>()
            rows.drop(1).forEach { row ->
                val phrase = Phrase.entries.find { it.name == row.getOrNull(0)?.trim() } ?: return@forEach
                langCols.forEach { (i, lang) ->
                    val v = row.getOrNull(i)?.trim().orEmpty()
                    if (v.isNotEmpty() && lang != Language.ENGLISH) map.getOrPut(lang) { mutableMapOf() }[phrase] = v
                }
            }
            return PhraseBook(map)
        }

        fun templateCsv(): String = buildString {
            append("key,").append(Language.entries.joinToString(",") { it.code }).append('\n')
            Phrase.entries.forEach { p ->
                append(p.name).append(",\"").append(p.english.replace("\"", "\"\"")).append('"')
                repeat(Language.entries.size - 1) { append(',') }
                append('\n')
            }
        }

        internal fun parseCsv(text: String): List<List<String>> {
            val rows = mutableListOf<List<String>>()
            var row = mutableListOf<String>()
            val cell = StringBuilder()
            var quoted = false
            var i = 0
            while (i < text.length) {
                val c = text[i]
                when {
                    quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                    c == '"' -> quoted = !quoted
                    !quoted && c == ',' -> { row.add(cell.toString()); cell.clear() }
                    !quoted && (c == '\n' || c == '\r') -> {
                        if (c == '\r' && text.getOrNull(i + 1) == '\n') i++
                        row.add(cell.toString()); cell.clear()
                        if (row.any { it.isNotEmpty() }) rows.add(row)
                        row = mutableListOf()
                    }
                    else -> cell.append(c)
                }
                i++
            }
            if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); if (row.any { it.isNotEmpty() }) rows.add(row) }
            return rows
        }
    }
}
