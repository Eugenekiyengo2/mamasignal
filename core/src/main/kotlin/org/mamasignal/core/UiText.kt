package org.mamasignal.core

/**
 * Every piece of text on the health worker's screens. Translations live in ui_translations.csv (same layout as
 * translations.csv). {0}, {1} … are filled in by the app; a translation must keep the same placeholders, or the app
 * uses English for that line.
 */
enum class Ui(val en: String) {
    // General
    APP_NAME("MamaSignal"), BACK("Back"), CANCEL("Cancel"), SAVE("Save"), YES("Yes"), NO("No"), PLAY("Play"), PLAY_ALOUD("Play aloud"),
    // Setup and sign-in
    SETUP_TITLE("Set up this phone"), SETUP_INTRO("Enter the details of the village health worker who will use it."),
    WORKER_ID("Health worker ID"), YOUR_PHONE("Your phone number"), SUPERVISOR_PHONE("Supervisor's phone number"),
    CHOOSE_PIN("Choose a 4-digit PIN"), REPEAT_PIN("Repeat PIN"), FILL_EVERY_FIELD("Fill in every field."),
    PIN_FOUR_DIGITS("The PIN must have 4 digits."), PINS_DIFFER("The two PINs do not match."), SAVE_AND_START("Save and start"),
    SIGN_IN("Sign in"), ENTER_PIN("Enter your 4-digit PIN"), WRONG_PIN_TRIES_LEFT("Wrong PIN. {0} tries left before the app locks."),
    WRONG_PIN("Wrong PIN."), LOCKED_MINUTES("Too many wrong PINs. Locked for {0} minutes."),
    // Mothers list
    FACILITIES("Facilities"), SETTINGS("Settings"), WORKER_ROLE("{0}, village health worker"), MY_MOTHERS("My mothers"),
    COUNT_RED("{0} red"), COUNT_YELLOW("{0} yellow"), COUNT_GREEN("{0} green"), COUNT_OVERDUE("{0} overdue"),
    REGISTER_MOTHER("Register a mother"), NO_MOTHERS("No mothers yet. Register the first one."),
    DAY_AFTER_BIRTH("Day {0} after birth"), WEEKS("{0} weeks"), NEXT_CHECK("next check {0}"), HIGH_RISK_TAG("High risk"), OVERDUE_TAG("Overdue"),
    // Registration
    HIGH_RISK_TITLE("High risk of pre-eclampsia"), STANDARD_RISK_TITLE("Standard risk"), RISK_FACTORS_LIST("Risk factors: {0}"),
    PREVENTION_ADVICE("Refer her to the health centre this week so a clinician can consider low-dose aspirin and calcium."),
    HIGH_RISK_SCHEDULE("Checks every 2 weeks from 20 weeks."), STANDARD_SCHEDULE("Monthly checks. Screen again if anything changes."),
    PREVENTION_RECORDED("Prevention referral recorded"), RECORD_PREVENTION("Record prevention referral"),
    OPEN_RECORD("Open her record"), FIRST_CHECK_NOW("First check now"), AGE("Age"), WEEKS_PREGNANT("Weeks pregnant"),
    PARISH("Parish or village"), HER_PHONE("Her phone or family phone (optional)"), ECHIS_ID("eCHIS client ID (optional)"),
    ECHIS_ID_HELP("If she is already registered in eCHIS, enter her client ID so the two records can be matched."),
    RISK_SCREENING("Risk screening"), TICK_ALL("Tick all that apply. Age is checked for you."),
    ENTER_AGE("Enter her age (10 to 55)."), ENTER_WEEKS("Enter weeks pregnant (4 to 42)."),
    ENTER_PARISH("Enter her parish or village."), SAVE_AND_SCREEN("Save and screen"),
    // Build 0.4: names, phone numbers, pickers, identity documents
    FIRST_NAME("First name"), SURNAME("Surname"), ENTER_FIRST_NAME("Enter the first name."), ENTER_SURNAME("Enter the surname."),
    NAME_LETTERS_ONLY("Names can only have letters, spaces, - and '."), CHOOSE_COUNTRY("Choose the country"),
    EXAMPLE("e.g. {0}"), PHONE_WRONG_LENGTH("A {0} number has {1} digits after {2}."), PHONE_WRONG_START("A {0} mobile number starts with {1}."),
    PHONE_REQUIRED("Enter the phone number."), DONE("Done"), MINUS_ONE("One less"), PLUS_ONE("One more"),
    HOW_OLD("How old is she?"), AGE_TEEN_NOTE("Under 20: counted as a risk factor."), AGE_40_NOTE("40 or over: counted as a risk factor."),
    HOW_MANY_WEEKS("How many weeks pregnant?"), N_WEEKS_SHORT("{0} wk"),
    TRIMESTER_FIRST("1st trimester · weeks 4–13"), TRIMESTER_SECOND("2nd trimester · weeks 14–27"), TRIMESTER_THIRD("3rd trimester · weeks 28–42"),
    ABOUT_MONTHS("About {0} months pregnant · due in {1} weeks"),
    STAGE_BEST_FOR_ASPIRIN("Best time to start aspirin if she is high risk."),
    STAGE_ASPIRIN_POSSIBLE("If she is high risk, aspirin can still be started before 20 weeks."),
    STAGE_WATCH("Pre-eclampsia can start from 20 weeks: keep up blood pressure checks."),
    STAGE_TERM("Full term: plan for her to give birth at a health facility."), STAGE_OVERDUE("Past 41 weeks: refer her to the health facility."),
    WEEKS_UNSURE("Not sure? Use her clinic card, or count the weeks since the first day of her last period."),
    ID_TYPE_NIN("National ID (NIN)"), ID_TYPE_PASSPORT("Passport"), ID_TYPE_REFUGEE("Refugee ID"), ID_TYPE_NONE("No ID yet"),
    NIN_NUMBER("NIN (14 letters and numbers)"), PASSPORT_NUMBER("Passport number"), REFUGEE_NUMBER("Refugee number"),
    ENTER_ID_NUMBER("Enter the number, or choose No ID yet."), CHOOSE_ID_TYPE("Choose her identity document, or No ID yet."),
    BAD_NIN("A NIN has 14 letters and numbers and starts with two letters, e.g. CF…"),
    BAD_PASSPORT("A passport number has 6 to 12 letters and numbers."), BAD_REFUGEE("Enter the refugee number exactly as it is on her card."),
    NIN_LOOKS_MALE("This NIN starts with CM, which is used for men. Check her card. Tap save again to keep it."),
    ID_ALREADY_REGISTERED("{0} is already registered with this ID number. Open her record instead of registering her twice."),
    ID_NONE_HELP("She can still be registered and cared for without an ID."), ID_SHOWN("{0}: {1}"), PHONE_SHOWN("Phone: {0}"),
    // Build 0.5: search, editing, last period dating, sample mothers
    SEARCH_MOTHERS("Search by name, phone or ID"), NO_MATCHES("No mother matches “{0}”."), CLEAR("Clear"),
    EDIT_DETAILS("Edit details"), SAVE_CHANGES("Save changes"), WEEKS_PREGNANT_NOW("Weeks pregnant now"),
    USE_LAST_PERIOD("Use the date of her last period"), LAST_PERIOD_TITLE("First day of her last period"), OK("OK"),
    LMP_RESULT("{0} weeks and {1} days pregnant · due {2}"), LMP_OUT_OF_RANGE("That date gives {0} weeks. Check it: the app accepts 4 to 42 weeks."),
    DEMO_TITLE("Sample mothers for demonstrations"),
    DEMO_HELP("Adds 5 sample mothers (green, yellow, red on her way, treated, after birth) to show how the app works. They are marked SAMPLE, are never sent to the server and never send an SMS."),
    LOAD_DEMO("Add sample mothers"), REMOVE_DEMO("Remove sample mothers"), DEMO_IN_LIST("{0} sample mothers are in the list."), SAMPLE_TAG("SAMPLE"),
    // Build 0.6: date of birth and grouped form
    DATE_OF_BIRTH("Date of birth"), DOB_PICKER_TITLE("Her date of birth"),
    DOB_HINT("Tap the month and year to jump to her birth year, or the pencil to type the date."),
    DOB_SHOWN("{0} · {1} years"), DOB_UNKNOWN("She doesn't know her date of birth"), USE_DOB("Use her date of birth instead"),
    CHOOSE_DOB("Choose her date of birth, or tap “She doesn't know her date of birth”."), BORN_SHOWN("Born {0} · {1} years old"),
    CARD_ABOUT_HER("About her"), CARD_PREGNANCY("Pregnancy"), CARD_CONTACT("Where to find her"), CARD_IDENTITY("Identity"),
    // Build 0.7: profile, consent, photo, location
    PROFILE_TITLE("Her profile"), COMPLETE_PROFILE("Complete her profile"), PROFILE_PERCENT("Profile {0}% complete"),
    PROFILE_COMPLETE("Profile complete"), SAVE_PROFILE("Save profile"),
    PROFILE_NEW_RISK("Her profile adds risk factors: {0}. She is now high risk: refer her for aspirin and calcium."),
    PART_FAMILY("Family and support"), PART_HOME("Home and directions"), PART_BIRTH_PLAN("Birth plan"), PART_HISTORY("Pregnancy history"),
    PART_BODY("Body measurements"), PART_HEALTH("Health and antenatal card"), PART_PREFERENCES("Preferences"),
    KIN_NAME("Next of kin's full name"), KIN_RELATIONSHIP("Relationship to her"), KIN_PHONE("Next of kin's phone"),
    DECIDER("Who decides when she needs care?"), DECIDER_NAME("Their full name"), DECIDER_PHONE("Their phone"),
    DECIDER_HELP("When she is referred, call this person early so the decision to go is not delayed."),
    REL_HUSBAND_PARTNER("Husband or partner"), REL_MOTHER("Mother"), REL_MOTHER_IN_LAW("Mother-in-law"), REL_SISTER("Sister"),
    REL_FATHER("Father"), REL_BROTHER("Brother"), REL_AUNT("Aunt"), REL_FRIEND("Friend"), REL_OTHER("Other"), DEC_HERSELF("She decides"),
    LANDMARK("Directions to her home"), LANDMARK_HINT("e.g. Behind St Paul church, blue door"),
    SAVE_LOCATION("Save her home location"), UPDATE_LOCATION("Update location"), LOCATION_SAVED("Location saved · accurate to {0} m"),
    OPEN_MAP("Open map"), LOCATION_HELP("Stand at her home and tap. Ambulances and boda riders can then find her."),
    LOCATION_DENIED("Allow location to save her home location."), LOCATION_FAILED("Could not find the location. Go outside, wait a moment and try again."),
    LOCATING("Finding location…"),
    PLANNED_FACILITY("Where she plans to give birth"), TRANSPORT("How she will get there"), TRANSPORT_PHONE("Driver or rider's phone"),
    SAVINGS("Money saved for the birth?"), SAV_YES("Yes"), SAV_PARTLY("Some"), SAV_NO("Not yet"),
    COMPANION_NAME("Birth companion's name"), COMPANION_PHONE("Birth companion's phone"),
    TR_BODA_BODA("Boda boda"), TR_TAXI("Taxi"), TR_AMBULANCE("Ambulance"), TR_PRIVATE_CAR("Private car"), TR_BICYCLE("Bicycle"), TR_WALKING("Walking"),
    NO_FACILITIES_YET("No facilities yet: sync to download them."),
    GRAVIDA("Times pregnant, including this one"), PARITY("Births before this pregnancy"), PAST_PROBLEMS("Problems in past pregnancies"),
    NONE_OF_THESE("None of these"), PP_PRE_ECLAMPSIA("Pre-eclampsia or eclampsia"), PP_STILLBIRTH("Stillbirth"), PP_MISCARRIAGE("Miscarriage"),
    PP_CAESAREAN("Caesarean"), PP_NEWBORN_DEATH("Baby died after birth"), PP_HEAVY_BLEEDING("Heavy bleeding"), PP_PRETERM_BIRTH("Baby born early"),
    LMP("First day of her last period"), LMP_SHOWN("{0} · due {1}"),
    PARITY_TOO_HIGH("Births before this pregnancy must be fewer than the times pregnant."),
    LMP_MISMATCH("Her last period gives {0} weeks, but {1} weeks are recorded. Check both."),
    FIRST_PREGNANCY_NOTE("First pregnancy: counted as a risk factor."),
    HEIGHT("Height"), WEIGHT("Weight"), MUAC("Mid-upper arm (MUAC)"), CM_N("{0} cm"), KG_N("{0} kg"),
    BMI_SHOWN("BMI {0} · {1}"), BMI_UNDER("underweight"), BMI_NORMAL("healthy weight"), BMI_OVER("overweight"), BMI_OBESE("obese"),
    BMI_RISK_NOTE("BMI of 35 or more: counted as a risk factor."), MUAC_LOW_NOTE("Below 23 cm: refer her for nutrition support."),
    HOW_TALL("Her height"), HOW_HEAVY("Her weight"), MUAC_TITLE("Mid-upper arm circumference"),
    MUAC_HELP("Left arm, halfway between the shoulder and the elbow."), SCALE_ONLY("Only if you have a scale."),
    CONDITIONS("Long-term illnesses"), CO_HYPERTENSION("High blood pressure"), CO_DIABETES("Diabetes"), CO_KIDNEY_DISEASE("Kidney disease"),
    CO_AUTOIMMUNE("Lupus or autoimmune"), CO_SICKLE_CELL("Sickle cell"), CO_HEART_DISEASE("Heart disease"), CO_EPILEPSY("Epilepsy"), CO_ASTHMA("Asthma"),
    BLOOD_GROUP("Blood group (from her card)"), HB("Haemoglobin (from her card)"), HB_N("{0} g/dL"), HB_TITLE("Haemoglobin"),
    HB_ANAEMIA_NOTE("Below 11 g/dL: anaemia. Check she is taking iron and folic acid."), HB_SEVERE_NOTE("Below 7 g/dL: severe anaemia. Refer her."),
    RH_NEG_NOTE("Rhesus negative: the facility must plan anti-D."), ANC_NUMBER("ANC card number"), ANC_CLINIC("Where she attends antenatal care"),
    SPEAK_TO_HER_IN("Language for her voice messages"), SAME_AS_APP("Same as the app"),
    ADD_PHOTO("Add photo"), CHANGE_PHOTO("Retake"), REMOVE_PHOTO("Remove"), PHOTO_CONSENT_TITLE("Ask before taking her photo"),
    PHOTO_CONSENT_TEXT("Explain: the photo helps health workers recognise her. It stays locked on this phone and is never sent anywhere. She can ask for it to be deleted at any time."),
    PHOTO_SHE_AGREES("She agrees to a photo"), PHOTO_ONLY_HERE("Locked on this phone only"),
    CONSENT_TITLE("Her consent"),
    CONSENT_SCRIPT("Read to her: “I will record your details and health checks in MamaSignal so that we can look after you and your baby. They are kept private and shared only with the health workers caring for you and the Ministry of Health. You can say no and still get care.”"),
    CONSENT_AGREED("She agreed to her details being recorded"), CONSENT_NEEDED("Read the consent to her and tick that she agreed before saving."),
    CONSENT_SHOWN("Consent recorded {0}"), CALL("Call"), DIRECTIONS("Directions"), CALL_NAMED("Call {0}"),
    WEIGHT_TODAY("Weight today (optional)"), WEIGHT_CHANGE("{0} kg since the last check"),
    // Mother record
    AGE_YEARS("{0} years"), GAVE_BIRTH_DAYS_AGO("gave birth {0} days ago"), WEEKS_PREGNANT_N("{0} weeks pregnant"),
    STATUS_REFERRAL_OPEN("Red: referral in progress"), STATUS_TREATED("Treated: follow the facility plan"), STATUS_RED("Red: refer now"),
    STATUS_YELLOW("Yellow: watch closely"), STATUS_GREEN("Green: on track"), LAST_CHECK("Last check {0}: {1}, urine {2}"),
    FOLLOW_REFERRAL("Follow her referral"), AFTER_BIRTH_CHECK("After-birth check"), NEW_CHECK("New check-up"), RECORD_BIRTH("Record birth"),
    NEXT_CHECK_DUE("Next check due {0}"), OVERDUE_SUFFIX("(overdue)"), BP_TREND("Blood pressure trend"), PREVENTION("Prevention"),
    HIGH_RISK_FACTORS("High risk: {0}"), REFERRED_ASPIRIN_CALCIUM("Referred for aspirin and calcium"),
    ASPIRIN_STARTED("Clinic started low-dose aspirin"), CALCIUM_STARTED("Clinic started calcium"),
    NEVER_PRESCRIBES("The app never prescribes. A clinician decides on aspirin and calcium."),
    STANDARD_RISK_NO_MEDICINE("Standard risk. No preventive medicine needed unless her risk changes."),
    AFTER_BIRTH_CHECKS("After-birth checks"), AFTER_BIRTH_CHECKS_TEXT("Pre-eclampsia can start after birth. Checks on days 3, 7, 14, 28 and 42."),
    CHECK_HISTORY("Check history"), AFTER_BIRTH("after birth"), URINE("urine {0}"), FROM_CUFF("Bluetooth cuff"), BY_HAND("Entered by hand"),
    RECORD_BIRTH_TITLE("Record the birth"), RECORD_BIRTH_TEXT("After-birth checks will be scheduled for days 3, 7, 14, 28 and 42. Tick how the birth went; you can add to this later."),
    OUTCOME("Outcome of the pregnancy"), RECORD_OUTCOME("Record outcome"), OUTCOME_NOT_RECORDED("Outcome not yet recorded"),
    PICK_ONE_OUTCOME("Tick at least one."), ECHIS_ID_SHOWN("eCHIS ID: {0}"),
    // Check-up
    STEP_BP("Blood pressure"), STEP_URINE("Urine test"), STEP_DANGER("Danger signs"), STEP_RESULT("Result"),
    CUFF_IDLE("Switch the cuff on, then connect."), CUFF_SCANNING("Looking for the cuff…"), CUFF_CONNECTING("Connecting to {0}…"),
    CUFF_READY("Connected to {0}. Start the measurement on the cuff."), CONNECT_CUFF("Connect cuff"), SIMULATE_READING("Test build: simulate a 146/95 reading"),
    MMHG("{0} mmHg"), RECEIVED_FROM_CUFF("Received from the cuff"), MANUAL_UNVERIFIED("Entered by hand: marked as unverified"),
    CUFF_MOVEMENT("The cuff reported movement or an irregular pulse. Consider measuring again."),
    CUFF_NOT_WORKING("Cuff not working? Enter the reading by hand"), NEXT_URINE("Next: urine test"),
    STRIP_INSTRUCTIONS("Dip a protein strip in urine, wait 60 seconds, and compare the pad with the colour chart on the bottle."),
    PHOTOGRAPH_STRIP("Photograph the strip pad"), PHOTO_TIPS("Hold the phone close so the pad fills the middle of the photo, in daylight, without flash."),
    STRIP_TOO_DARK("Too dark. Move to better light and try again."), STRIP_GLARE("Too bright or shiny. Avoid direct sun and flash."),
    STRIP_NOT_PAD("This does not look like the protein pad. Fill the middle of the photo with the pad."),
    STRIP_SUGGESTION("The photo looks like {0} ({1}% sure). Check it against the chart and confirm."),
    NEXT_DANGER("Next: danger signs"), ASK_EACH_QUESTION("Ask her each question, or tap Play to read it aloud in {0}."),
    NOT_TRANSLATED("Not yet translated into {0}"), SEE_RESULT("See result"),
    ACTION_RED("Start a referral now. She needs a facility that can treat severe pre-eclampsia today."),
    ACTION_YELLOW("Refer her to the health centre within 24 hours to be assessed. Weekly checks from now on."),
    ACTION_GREEN("No warning signs at this check."), RESULT_RED_TITLE("Red: refer now"), RESULT_YELLOW_TITLE("Yellow: refer within 24 hours"),
    RESULT_GREEN_TITLE("Green: on track"), WHAT_TO_DO("What to do: {0}"), SAVE_AND_REFER("Save and refer"), SAVE_CHECK("Save check"),
    ENTER_BY_HAND("Enter by hand"), MANUAL_WARNING("Readings typed by hand are marked as unverified. Use the cuff whenever you can."),
    SYSTOLIC("Systolic (top number)"), DIASTOLIC("Diastolic (bottom number)"),
    CHECK_NUMBERS("Check the numbers: the top number must be higher than the bottom one."), USE_READING("Use this reading"),
    REASONS_IN_ENGLISH("Reasons are shown in English."),
    // Referral
    REFERRAL("Referral"), RED_ALERT("Red alert"), CHOOSE_FACILITY("Choose a facility"),
    ONLY_READY_FACILITIES("Only facilities with magnesium sulfate, blood pressure medicine and a midwife on duty can be chosen."),
    KM("{0} km"), HAS_MGSO4("Has magnesium sulfate"), NO_MGSO4("No magnesium sulfate"), HAS_BP_MEDICINE("BP medicine"), NO_BP_MEDICINE("No BP medicine"),
    MIDWIFE_ON_DUTY("Midwife on duty"), NO_MIDWIFE("No midwife"), SEND_ALERT("Send alert to facility"), GOING_TO("Going to: {0}"),
    FACILITY_PHONE("Facility phone: {0}"), PROGRESS("Progress"), ALERT_SENT("Alert sent to facility"), TRANSPORT_BOOKED("Transport booked"),
    ARRIVED("Arrived at facility"), TREATMENT_CONFIRMED("Treatment confirmed"), ESCALATED_AT("Escalated to supervisor at {0}"),
    FACILITY_CONFIRMED_ARRIVAL("Facility confirmed she arrived"), FACILITY_CONFIRMED_TREATMENT("Facility confirmed treatment"),
    ALERT_SUPERVISOR("No confirmation: alert my supervisor"),
    FACILITY_CONFIRMS_HELP("The facility confirms in the MamaSignal facility app, and it appears here at the next sync. If the facility confirms by phone instead, record it with the buttons above."),
    TREATED("Treated"), CONFIRMED_BY_FACILITY("Confirmed by the facility"), RECORDED_BY_WORKER("Recorded by the health worker"),
    WHAT_TREATMENT("What treatment did the facility give?"), TX_MGSO4("Magnesium sulfate given"), TX_BP("Blood pressure medicine given"),
    TX_DELIVERY("Delivery planned or referred on"),
    // Facility readiness
    FACILITY_READINESS("Facility readiness"), READINESS_HELP("Update when a facility reports a change. Women are only sent to facilities with all three."),
    MGSO4_IN_STOCK("Magnesium sulfate in stock"), BP_MEDICINE_IN_STOCK("Blood pressure medicine in stock"),
    // Speaking to the mother
    TELL_HER("Tell her"),
    // Settings
    LANGUAGE_FOR_WORKER("Language for these screens"), LANGUAGE_FOR_MOTHERS("Language for mothers"),
    LANGUAGE_FOR_MOTHERS_HELP("Questions and advice for the mother are shown and read aloud in this language."),
    LANGUAGE_READY("Ready"), PERCENT_TRANSLATED("{0}% translated"), SYNC_TITLE("Sync with the MamaSignal server"),
    SYNC_HELP("Your supervisor gives you the server address and this phone's token."), SERVER_ADDRESS("Server address (https://…)"),
    PHONE_TOKEN("Phone token"), PHONE_TOKEN_SAVED("Phone token (saved; enter to replace)"), ADDRESS_MUST_START("The address must start with https://"),
    TOKEN_FORMAT("The token should be 64 letters and numbers."), SAVED("Saved."), SYNC_NOW("Sync now"), LAST_SYNCED("Last synced {0}"),
    NOT_SYNCED("Not synced yet"), LAST_PROBLEM("Last problem: {0}"), SECURITY("Security"),
    SECURITY_TEXT("All records on this phone are encrypted. The key is held in the phone's secure key store. Five wrong PINs lock the app, for longer each time."),
    LOCK_NOW("Lock the app now"), SYNCING("Syncing…"), SYNC_OK("Synced: sent {0} records, {1} referral updates, {2} facility updates."),
    SYNC_FAILED("Sync failed: {0}. The app will keep trying in the background."), SYNC_NOT_CONFIGURED("Enter the server address and this phone's token first."),
    // Chart
    TREND_NEEDS_TWO("The trend appears after two checks."), TREND_LEGEND("Top line: systolic. Bottom line: diastolic. Dashed lines mark 140 and 90."),
    ;

    val placeholders: Set<String> get() = PLACEHOLDER.findAll(en).map { it.value }.toSet()

    companion object {
        // Both braces escaped: Android's regex engine (ICU) rejects an unescaped "}", unlike desktop Java.
        internal val PLACEHOLDER = Regex("\\{\\d\\}")
    }
}

/** Ways a pregnancy can end, recorded at or after birth. Several can apply (e.g. pre-eclampsia diagnosed and a live birth). */
enum class Outcome(val label: String) {
    LIVE_BIRTH_WELL("Live birth, mother and baby well"),
    PRE_ECLAMPSIA_DIAGNOSED("Pre-eclampsia diagnosed"),
    ECLAMPSIA("Eclampsia (fits)"),
    STILLBIRTH("Stillbirth"),
    NEONATAL_DEATH("Newborn death"),
    MATERNAL_DEATH("Maternal death"),
    PREGNANCY_LOSS("Miscarriage or other pregnancy loss"),
    MOVED_AWAY("Moved away or lost to follow-up");

    companion object {
        fun parse(csv: String?): Set<Outcome> =
            csv.orEmpty().split(',').mapNotNull { n -> entries.find { it.name == n.trim() } }.toSet()
        fun encode(set: Set<Outcome>): String = set.sortedBy { it.ordinal }.joinToString(",") { it.name }
    }
}

class UiBook(
    private val translations: Map<Language, Map<Ui, String>> = emptyMap(),
    /** Translated names of risk factors (RF_<NAME>) and outcomes (OUT_<NAME>). */
    private val labels: Map<Language, Map<String, String>> = emptyMap(),
) {
    fun label(f: RiskFactor, lang: Language): String = labels[lang]?.get("RF_${f.name}")?.takeIf { it.isNotBlank() } ?: f.label
    fun label(o: Outcome, lang: Language): String = labels[lang]?.get("OUT_${o.name}")?.takeIf { it.isNotBlank() } ?: o.label


    /** Text for [key] in [lang], with {0}, {1} … replaced by [args]. Falls back to English when missing or broken. */
    fun get(key: Ui, lang: Language, vararg args: Any?): String {
        val t = translations[lang]?.get(key)?.takeIf { it.isNotBlank() && placeholdersMatch(key, it) } ?: key.en
        return fill(t, args)
    }

    fun coverage(lang: Language): Double =
        if (lang == Language.ENGLISH) 1.0
        else Ui.entries.count { k -> translations[lang]?.get(k)?.let { it.isNotBlank() && placeholdersMatch(k, it) } == true } / Ui.entries.size.toDouble()

    /** Translations whose placeholders differ from English. These are ignored until fixed. */
    fun problems(): List<Pair<Language, Ui>> = translations.flatMap { (lang, m) ->
        m.filter { (k, v) -> v.isNotBlank() && !placeholdersMatch(k, v) }.map { lang to it.key }
    }

    private fun placeholdersMatch(k: Ui, text: String) = Ui.PLACEHOLDER.findAll(text).map { it.value }.toSet() == k.placeholders

    companion object {
        fun fill(template: String, args: Array<out Any?>): String =
            Ui.PLACEHOLDER.replace(template) { m -> args.getOrNull(m.value[1].digitToInt())?.toString() ?: m.value }

        fun fromCsv(csv: String): UiBook {
            val rows = PhraseBook.parseCsv(csv)
            if (rows.isEmpty()) return UiBook()
            val langCols = rows.first().mapIndexedNotNull { i, h -> Language.entries.find { it.code == h.trim() }?.let { i to it } }
            val map = mutableMapOf<Language, MutableMap<Ui, String>>()
            val labels = mutableMapOf<Language, MutableMap<String, String>>()
            rows.drop(1).forEach { row ->
                val name = row.getOrNull(0)?.trim() ?: return@forEach
                val key = Ui.entries.find { it.name == name }
                val isLabel = LABEL_KEYS.contains(name)
                if (key == null && !isLabel) return@forEach
                langCols.forEach { (i, lang) ->
                    val v = row.getOrNull(i)?.trim().orEmpty()
                    if (v.isNotEmpty() && lang != Language.ENGLISH) {
                        if (key != null) map.getOrPut(lang) { mutableMapOf() }[key] = v
                        else labels.getOrPut(lang) { mutableMapOf() }[name] = v
                    }
                }
            }
            return UiBook(map, labels)
        }

        fun templateCsv(): String = buildString {
            append("key,").append(Language.entries.joinToString(",") { it.code }).append('\n')
            val rows = Ui.entries.map { it.name to it.en } +
                RiskFactor.entries.map { "RF_${it.name}" to it.label } + Outcome.entries.map { "OUT_${it.name}" to it.label }
            rows.forEach { (k, en) ->
                append(k).append(",\"").append(en.replace("\"", "\"\"")).append('"')
                repeat(Language.entries.size - 1) { append(',') }
                append('\n')
            }
        }

        private val LABEL_KEYS: Set<String> by lazy {
            (RiskFactor.entries.map { "RF_${it.name}" } + Outcome.entries.map { "OUT_${it.name}" }).toSet()
        }
    }
}
