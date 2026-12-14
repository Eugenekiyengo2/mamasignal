# Linking MamaSignal with eCHIS and national systems

## What exists now

The server exports all records, or only those changed since a given point, as a FHIR R4 Bundle:

`GET /api/export/fhir?since=<seq>` (district sign-in required)

| MamaSignal record | FHIR resource | Coding |
| --- | --- | --- |
| Mother | Patient | name with `given` (first name) and `family` (surname); identifiers `urn:mamasignal/mother`, the eCHIS client ID when entered (`ECHIS_ID_SYSTEM`), and her identity document: NIN (type `NI`, system `NIN_ID_SYSTEM`, default `urn:ug:nira:nin`), passport (type `PPN`, `PASSPORT_ID_SYSTEM`) or refugee number (`REFUGEE_ID_SYSTEM`). The default systems are placeholders until the Ministry and NIRA confirm the ones eCHIS uses. |
| Pregnancy outcome | Observation | text "Pregnancy outcome" |
| Blood pressure | Observation (vital-signs) | LOINC 85354-9 panel; 8480-6 systolic; 8462-4 diastolic; UCUM mm[Hg] |
| Urine protein | Observation | text "Urine protein by test strip" |
| Alert level and reasons | RiskAssessment | qualitative risk GREEN, YELLOW or RED |
| Referral | ServiceRequest | priority stat; status active or completed |

Readings typed by hand are exported with status `preliminary`; readings from a connected cuff with status `final`.

## Routes to agree with the Ministry of Health

Uganda's eCHIS is the Ministry's approved community health tool. Three possible routes, in order of preference:

1. **MamaSignal as an eCHIS module.** The alert rules (`core/`) are plain Kotlin with no Android dependencies and are documented in the README, so they can be reproduced inside eCHIS. MamaSignal's server would then serve only the facility and district views.
2. **Data exchange.** eCHIS or DHIS2 imports the FHIR export on a schedule, and a MamaSignal phone looks up existing eCHIS client IDs at registration so records match.
3. **Side by side for the pilot only**, with the export used for reporting.

## Needed from partners

- Written agreement and a technical contact at the Ministry's Division of Health Information.
- The client identifier eCHIS uses for pregnant women, so the two systems can match records.
- Which terminology the national system expects for urine protein and alert levels.
- Data-sharing agreement covering what leaves the MamaSignal server and who can see it.
