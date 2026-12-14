# MamaSignal server

One Node.js program with no outside dependencies. It stores data in a single SQLite file and serves:

| Address | For | Sign-in |
| --- | --- | --- |
| `POST /api/sync` | Phones | Device token (one per phone) |
| `/facility` | Health facilities | Facility ID and PIN |
| `/district` | District health office | Username and password |
| `GET /api/export/fhir?since=<seq>` | eCHIS or other systems | District sign-in |
| `GET /healthz` | Monitoring | None |

## Requirements

Node.js 22.13 or newer (uses the built-in `node:sqlite`).

## Set up

```
DB_PATH=/var/lib/mamasignal/mamasignal.db node src/cli.js add-district-user --username dho --password "a long passphrase"
DB_PATH=... node src/cli.js add-facility --id hc3-hillside --name "Hillside HC III" --phone 0700000001 --km 6 --pin 4821
DB_PATH=... node src/cli.js add-device --vht VHT-0412 --name "Joyce N." --parish Kituntu --phone 0700000010 --supervisor 0700000020
```

`add-device` prints a 64-character token. Enter it once in the phone's Settings. Lost phone: `node src/cli.js revoke-device --vht VHT-0412`.

## Run

```
PORT=8080 DB_PATH=/var/lib/mamasignal/mamasignal.db node src/server.js
```

Put it behind a web server that provides HTTPS (for example Caddy or nginx with a Let's Encrypt certificate). Release builds of the app refuse plain http.

## Settings (environment variables)

| Variable | Default | What it does |
| --- | --- | --- |
| `PORT` | 8080 | Port to listen on |
| `DB_PATH` | mamasignal.db | Database file |
| `SMS_PROVIDER` | log | `log` records messages only; `africastalking` sends them |
| `AT_USERNAME`, `AT_API_KEY` | | Africa's Talking account (required for `africastalking`) |
| `AT_SENDER_ID` | | Optional sender name approved by the gateway |
| `AT_SANDBOX` | | `1` to use the Africa's Talking sandbox |
| `ALERT_COPIES` | on | `0` stops the server's copy of red alerts to facilities |
| `ESCALATE_AFTER_MINUTES` | 180 | Minutes without a confirmed arrival before escalation |
| `DISTRICT_ONCALL_PHONE` | | Also texted on every escalation |
| `EXPORT_SALT` | | Secret used to make study IDs; set once, keep for the whole study |
| `ECHIS_ID_SYSTEM` | urn:ug:echis:client | FHIR identifier system for eCHIS IDs (placeholder until the Ministry confirms it) |

Check the Africa's Talking request format against their current documentation and test in the sandbox before going live. `node src/cli.js outbox` shows the last 20 messages and any errors.

## Escalation

Every minute the server looks for red alerts with no confirmed arrival after `ESCALATE_AFTER_MINUTES`. It texts the health worker's supervisor (from `add-device --supervisor`) and `DISTRICT_ONCALL_PHONE`, marks the referral escalated, and the phone shows this at its next sync. Each referral is escalated once.

## Research export

`GET /api/export/research.csv` (district sign-in) or `node src/cli.js research-export > file.csv`. One row per pregnancy with risk factors, readings summary, referral times and outcomes. It contains no names, phone numbers, eCHIS IDs or calendar dates; ages are in bands. Treat it as sensitive anyway: small parishes can make people recognisable.

## How sync works

- Phones send records that changed since their last sync; the server returns facility changes and referral updates.
- Mothers: the newest edit wins. Readings never change once taken.
- Referrals: each step's first recorded time wins, whoever recorded it (health worker or facility).
- A phone can only change records it created.

## Security notes

- Device tokens and session tokens are stored only as SHA-256 hashes; PINs and passwords with scrypt.
- 5 wrong PINs or passwords lock that login, for 5 minutes and then longer.
- Facility and district actions are written to the `audit` table.
- Back up the database file daily and encrypt the backups. The file contains patient data.

## Tests

```
npm test
```
