# MamaSignal (pilot build 0.7)

Pre-eclampsia early warning and referral for village health teams in Uganda.

| Part | What it is | Folder |
| --- | --- | --- |
| Phone app | Offline Android app for village health workers | `app/`, `core/` |
| Server | Sync for phones, facility web app, district dashboard, FHIR export | `server/` |

It is **not yet approved for use with real patients**. See "Before field use" below.

## What is new in 0.7.2

| Fix | What changed |
|---|---|
| Crash when saving a profile | Saving her profile, or adding the sample mothers, crashed the app ("StackOverflowError" in ProfileJson). A small helper called itself instead of the JSON library. Fixed and tested: the old code reproduces the crash, the new code saves every field. |

## What is new in 0.7.1

| Fix | What changed |
|---|---|
| Set-up screen | "Save and start" now opens the app straight away. Before, it saved the details but stayed on the set-up screen until the app was reopened. |
| Build fix | Two compile errors in the 0.7 screens (a missing import and an old function name). |
| Double taps | "Save and screen", "Send alert to facility" and "alert my supervisor" switch off while they work, so a double tap on a slow phone can no longer register a mother twice or send the same SMS twice. |
| Camera | "Add photo" and "Photograph the strip pad" no longer crash on a phone without a camera app. |

## What is new in 0.7

| Area | What changed |
| --- | --- |
| Consent | Registration starts with a consent card: the health worker reads a short script and ticks that she agreed. The record shows when consent was recorded and by which health worker; the server keeps the date. |
| Her profile | A new **Her profile** screen, opened from "Complete her profile" on her record, in seven cards that each turn green when done, with a progress ring: **Family and support** (next of kin, relationship, phone; who decides when she needs care, with their name and phone), **Home and directions** (landmark directions and a GPS point taken at her home), **Birth plan** (planned facility, transport and the driver's phone, money saved, birth companion), **Pregnancy history** (times pregnant, births before, problems in past pregnancies, last period with due date), **Body measurements** (height, weight with automatic BMI, MUAC with a below-23 cm flag), **Health and antenatal card** (long-term illnesses, blood group with a rhesus-negative note, haemoglobin with anaemia flags, ANC card number and clinic) and **Preferences** (the language her voice messages are played in). |
| Risk from the profile | Past pre-eclampsia, chronic high blood pressure, diabetes, kidney or autoimmune disease, a first pregnancy and a BMI of 35 or more are added to her risk factors automatically; if that makes her high risk, the app says so and asks for an aspirin and calcium referral. |
| Photo | Optional, after a separate photo consent. Stored as an encrypted file on the phone only (its own Keystore key), never synced; can be removed at any time, which deletes it. |
| Her record | A new header card: photo or initials in a ring of her alert colour, age and stage, chips for high risk, trimester, low MUAC, anaemia and rhesus negative, buttons to call her, call her next of kin and get directions, and the profile progress. The mothers list shows each woman's initials in a ring of her alert colour. |
| Check-ups | Optional weight at each check (with the change since the last check), and the questions and advice are played in her own language if one is set. |
| Server and eCHIS | The profile and check-up weights sync. The facility's incoming-referral card shows her next of kin (tap to call), directions and a map link. FHIR adds next of kin (Patient.contact), address with GPS, preferred language, and Observations for height, weight, BMI, MUAC, haemoglobin, pregnancies, births, last period, due date and blood group (LOINC). The research export gains gravida, parity, BMI, MUAC low, anaemia, number of past problems and birth-plan complete, but no names, phones, places or GPS. |
| Not collected on purpose | Religion, tribe and income (they do not change care) and HIV status (too sensitive for a village phone; the facility and eCHIS hold it). |

## What was new in 0.6

| Area | What changed |
| --- | --- |
| Date of birth | Registration and Edit details ask for her **date of birth** on a calendar instead of her age. The calendar opens about 24 years back; tapping the month and year jumps to her birth year, and the pencil lets you type the date. Only dates that make her 10 to 55 can be picked, and her age is worked out and shown ("12 Mar 2004 · 22 years"). If she does not know it, **She doesn't know her date of birth** switches to the age wheel. Date of birth syncs to the server and goes to FHIR as `birthDate`; it is never in the research export. |
| Fonts | The app now carries its own fonts (Inter for reading, DM Sans for titles, both under the SIL Open Font License). It looks the same on every phone, even phones set to handwriting-style fonts. |
| Look | White top bar with a fine line under it and dark status-bar icons; soft off-white background; the registration and edit forms are grouped into four titled cards (About her, Pregnancy, Where to find her, Identity) plus Risk screening; every box has the same rounded shape, including the date and weeks pickers; the country code sits inside the phone box; ID type is chosen with tap-chips instead of a long radio list. |

## What was new in 0.5

| Area | What changed |
| --- | --- |
| Updates keep data | Test builds are now signed with one fixed key (`app/mamasignal-dev.keystore`), so each new build installs over the last one and keeps every mother on the phone. Moving from 0.4 to 0.5 needs one last uninstall. This key is for pilot testing only; a Play Store release needs its own secret key. |
| Edit her details | An **Edit details** button on her record corrects names, age, weeks pregnant, parish, phone, ID and eCHIS ID. Changing her age screens her again; changing her weeks moves her schedule. |
| Search | A search box on the mothers list finds a woman by any part of her name or parish, by phone number (with or without 0 or +256) or by ID number. |
| Weeks from her last period | In the weeks picker, **Use the date of her last period** opens a calendar. The app works out her weeks and days and her due date (280 days after the first day of her last period). |
| Sample mothers | Settings → **Add sample mothers** fills the list with 5 women marked SAMPLE: green, a steady rise (yellow), red on her way to a facility, treated, and after birth. They are never sent to the server and never send an SMS. **Remove sample mothers** deletes them. |
| Server online | `docs/HOSTING.md`: a step-by-step guide to running the server on Render with a disk, HTTPS, daily backups, logins and SMS. The server now keeps a daily backup copy for 14 days when `BACKUP_DIR` is set (`node src/cli.js backup` makes one by hand). |
| Translation files | `tools/translations.py export` makes one Excel workbook per language for native speakers, with instructions and a check column; `tools/translations.py import` copies their work back into the app, skipping any line with broken placeholders. |

## What was new in 0.4

| Area | What changed |
| --- | --- |
| Names | Separate **First name** and **Surname** boxes for mothers and health workers. Names are tidied (extra spaces removed, capital first letters) and may only contain letters, spaces, - and '. Mothers registered before 0.4 are split at the first space. |
| Phone numbers | A country-code button (Uganda +256 first, then Kenya, Tanzania, Rwanda, South Sudan, DR Congo, Burundi, Ethiopia, Somalia) and a hint showing **700000000**. The app accepts 772123456, 0772 123456 or 256772123456 and saves +256772123456. Wrong length or a non-mobile start is explained. |
| Age | Tap the Age box: a scrolling wheel (10 to 55) with − and + buttons. Under 20 and 40-or-over are flagged as risk factors as you scroll. |
| Weeks pregnant | Tap the box: trimester buttons (1st, 2nd, 3rd) jump to the right part of a scrolling wheel (4 to 42 weeks), then − / + to fine-tune. Shows the trimester, about how many months, weeks to the due date, and what the stage means for care (best time for aspirin before 16 weeks, pre-eclampsia possible from 20, term at 37, refer past 41). |
| Identity document | Choose **National ID (NIN)**, **Passport**, **Refugee ID** or **No ID yet**; the matching number box appears. NINs must be 14 letters and numbers starting with two letters; a NIN starting CM (used for men) asks for a second look. The same ID cannot be registered twice. Women without an ID can still be registered. |
| Server and eCHIS | First name, surname, ID type and number sync to the server, show on the facility's incoming-referral card, and go into the FHIR export (given and family name; NIN and passport with standard identifier types). They are never in the research export. |

## What was new in 0.3

| Area | What changed |
| --- | --- |
| Server SMS | The server sends its own copy of each red alert to the facility through an SMS gateway (Africa's Talking supported). Messages queue and retry, so none are lost when the gateway is down. |
| Automatic escalation | If no facility confirms arrival within 3 hours of a red alert, the server texts the health worker's supervisor and the district on-call number, even when the health worker's phone has no signal. |
| Health worker screens in local languages | Every screen's text, plus risk factor and outcome names, comes from `app/src/main/assets/ui_translations.csv`. The health worker picks her language in Settings or at first setup. |
| Birth outcomes | At or after birth the health worker records how the pregnancy ended (live birth, pre-eclampsia, eclampsia, stillbirth, newborn death, maternal death, loss, moved away). The district dashboard counts them and flags births still missing an outcome. |
| eCHIS matching | Optional eCHIS client ID at registration, carried in sync and in the FHIR export. |
| Research export | De-identified CSV (one row per pregnancy, no names, phones, eCHIS IDs or dates) from the dashboard or `node src/cli.js research-export`. |

## What was new in 0.2

| Area | What changed |
| --- | --- |
| Urine strip | Photograph the pad; the app suggests a result with a confidence and warns about dark, shiny or wrong photos. The health worker confirms. |
| Languages | Questions and advice for the mother are shown and read aloud in Luganda, Runyankole, Acholi or Kiswahili once translated. Recorded voice files are used when present, phone text-to-speech otherwise. |
| Sync | Phones sync with the server every 15 minutes when online, and straight after a red alert. Works offline in between. |
| Facility app | Web app (`/facility`): women on their way, confirm arrival and treatment, update stock and staffing. Confirmations reach the phone at its next sync. |
| District dashboard | Web app (`/district`): alerts, time from alert to treatment, women by parish and status, overdue checks, facility readiness, phones' last sync, magnesium sulfate estimate. |
| eCHIS link | FHIR R4 export (`/api/export/fhir`) with standard LOINC blood pressure codes. See `docs/INTEGRATION.md`. |
| Security | Phone database encrypted (SQLCipher) with a key held in the Android Keystore; server token encrypted the same way; PIN lockout after 5 wrong tries; server logins locked after 5 wrong tries; audit log on the server. |

## Tested so far

- Core logic: 69 unit tests (profile risk, BMI, MUAC, anaemia, parity checks; date of birth; last-period dating, search, sample patterns; names, phone numbers, ID documents, trimesters; alert rules, screening, schedule, Bluetooth decoding, strip colour reading, PIN lockout, phrase and screen translations, outcomes).
- Server: 27 tests (profile cleaning, facility contact details, FHIR observations; date of birth; daily backup; names and ID documents in sync and FHIR, older phones still syncing, research export without IDs; sync, ownership checks, facility confirmations reaching phones, readiness updates, district summary, FHIR export, login lockout, database upgrade from 0.2, SMS queue and retries, Africa's Talking request format, automatic escalation, research export de-identification). The facility app and district dashboard were also run in a browser with sample data.
- Android screens: written and checked for syntax; every core function and text key they use was cross-checked. **Not yet compiled**: the GitHub build compiles them.

## Build and run

**Phone app.** Push this folder to GitHub. The workflow in `.github/workflows/build.yml` runs all tests and builds a debug APK (Actions tab, artifact `mamasignal-debug-apk`). Or open the folder in Android Studio. Android 8.0 or newer.

**Server.** See `server/README.md`. For a quick trial on a laptop:

```
cd server
DB_PATH=demo.db node src/cli.js demo     # prints sample facility PINs, a district login and a phone token
DB_PATH=demo.db node src/server.js       # http://localhost:8080
```

On the phone (debug build): Settings, server address `http://<laptop IP>:8080`, paste the token, Sync now.

## Translations and voice

Two sheets, both with English filled in and empty columns for `lg` (Luganda), `nyn` (Runyankole), `ach` (Acholi) and `sw` (Kiswahili):

- `app/src/main/assets/translations.csv`: what is said to the mother (13 phrases). Recordings go in `app/src/main/assets/voice/<code>/<KEY>.mp3`.
- `app/src/main/assets/ui_translations.csv`: the health worker's screens (287 lines, including risk factor and outcome names).

Native speakers do not edit these files directly: `python3 tools/translations.py export translations/` makes an Excel workbook per language for them, and `python3 tools/translations.py import <returned files>` copies their work back (it needs `pip3 install openpyxl`). A clinician checks the medical wording. Keep `{0}`, `{1}` placeholders exactly as they are: a line whose placeholders differ from the English is ignored and English is shown instead. Settings shows how complete each language is. Alert reasons stay in English, and the treatment given is always stored in English so facilities and the district read the same words.

## Alert rules (need clinical sign-off)

- **Red:** fit or convulsion; BP at or above 160/110; or BP at or above 140/90 with protein 1+ or a danger sign.
- **Yellow:** BP at or above 140/90 alone; protein 1+ alone; a danger sign alone; baby moving less; 30 systolic or 15 diastolic above her own baseline; or a steady rise over three checks of 15 systolic or more.
- **High risk at registration:** one high-tier factor, or two or more moderate-tier factors. "Age under 20" is a programme rule.
- **Visits:** every 28 days; every 14 days for high-risk women from 20 weeks; 7 days after a yellow or red result; after birth on days 3, 7, 14, 28 and 42.

The steady-rise and baseline rules are MamaSignal early-warning rules, not standard guideline criteria.

## Before field use

1. Clinical lead signs off every threshold, message and translation.
2. Choose the Bluetooth cuff (validated for pregnancy) and test it with the app.
3. Photograph the chosen urine strip brand's colour chart and replace the sample values in `core/.../StripReader.kt`; test against lab results.
4. Fill in `translations.csv` and record voice prompts with native speakers.
5. Load the pilot district's real facilities, phone numbers and PINs on the server, and each phone's supervisor number.
6. Host the server with HTTPS, daily encrypted backups and access limited to named staff. Set `EXPORT_SALT` to a long random secret and keep it for the whole study.
7. Open an SMS gateway account (for example Africa's Talking), test it in sandbox mode, and agree the district on-call number for escalations.
8. Data protection review under Uganda's Data Protection and Privacy Act, 2019, and ethics approval, including the research export.
9. Agree the eCHIS integration route and identifier with the Ministry of Health (see `docs/INTEGRATION.md`).

## Still not built

- Two-way eCHIS integration (import from eCHIS). It needs the Ministry's agreement and technical specification first.
- A fitted risk prediction model. The research export collects what it needs; it can only be trained on pilot data.
- Alert reasons in local languages (they are generated in English).
