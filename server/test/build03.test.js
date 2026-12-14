import { test } from 'node:test';
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { DatabaseSync } from 'node:sqlite';
import { mkdtempSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { openDb } from '../src/db.js';
import { applySync } from '../src/app.js';
import { hashToken, newToken } from '../src/auth.js';
import { createSender, flushOutbox, queueAlertCopies, queueSms, runEscalations, toInternational } from '../src/sms.js';
import { researchCsv, RESEARCH_COLUMNS } from '../src/research.js';
import { fhirBundle } from '../src/fhir.js';

const H = 3_600_000;

function setup() {
  const db = openDb(':memory:');
  const now = Date.now();
  db.prepare("INSERT INTO facilities (id, name, phone, distance_km, mg, ahtn, midwife, updated_at, seq) VALUES ('f1', 'Hillside', '0700000001', 6, 1, 1, 1, ?, 1)").run(now);
  db.prepare('INSERT INTO devices (vht_id, vht_name, vht_phone, supervisor_phone, token_hash, created_at) VALUES (?,?,?,?,?,?)')
    .run('VHT-1', 'Joyce', '0700000010', '0700000020', hashToken(newToken()), now);
  return { db, deviceId: 1, now };
}

function pregnancy(now, { alertAt = now - 4 * H, outcomes = null, delivered = null } = {}) {
  const mu = randomUUID(), r1 = randomUUID(), r2 = randomUUID(), ref = randomUUID();
  return {
    mu, ref,
    body: {
      mothers: [{ uuid: mu, name: 'Aisha Nakato', age: 19, parish: 'Kituntu', phone: '0777000000', gaAtReg: 12, registeredAt: now - 140 * 86_400_000,
        riskFactors: 'FIRST_PREGNANCY,TEENAGER', highRisk: true, deliveredAt: delivered, preventionReferred: true, aspirin: true, calcium: false,
        echisId: 'ECHIS-123', outcomes, outcomeRecordedAt: outcomes ? now : null, updatedAt: now }],
      readings: [
        { uuid: r1, motherUuid: mu, timestamp: now - 100 * 86_400_000, ga: 14, sys: 110, dia: 70, protein: 'NEGATIVE', symptoms: '', postpartum: false, source: 'BLUETOOTH', level: 'GREEN', reasons: '', updatedAt: now },
        { uuid: r2, motherUuid: mu, timestamp: alertAt - 60_000, ga: 31, sys: 150, dia: 98, protein: 'TWO_PLUS', symptoms: 'SEVERE_HEADACHE', postpartum: false, source: 'MANUAL', level: 'RED', reasons: 'x', updatedAt: now },
      ],
      referrals: [{ uuid: ref, motherUuid: mu, readingUuid: r2, facilityId: 'f1', createdAt: alertAt - 60_000, alertSentAt: alertAt, transportAt: null, arrivedAt: null, treatedAt: null, escalatedAt: null, updatedAt: now }],
    },
  };
}

test('older 0.2 databases gain the new columns', () => {
  const file = join(mkdtempSync(join(tmpdir(), 'ms-')), 'old.db');
  const old = new DatabaseSync(file);
  old.exec(`CREATE TABLE devices (id INTEGER PRIMARY KEY AUTOINCREMENT, vht_id TEXT NOT NULL, vht_name TEXT NOT NULL, parish TEXT,
    token_hash TEXT NOT NULL UNIQUE, created_at INTEGER NOT NULL, revoked INTEGER NOT NULL DEFAULT 0, last_sync_at INTEGER);
    CREATE TABLE mothers (uuid TEXT PRIMARY KEY, device_id INTEGER NOT NULL, name TEXT NOT NULL, age INTEGER NOT NULL, parish TEXT NOT NULL, phone TEXT,
    ga_at_reg INTEGER NOT NULL, registered_at INTEGER NOT NULL, risk_factors TEXT NOT NULL, high_risk INTEGER NOT NULL, delivered_at INTEGER,
    prevention_referred INTEGER NOT NULL DEFAULT 0, aspirin INTEGER NOT NULL DEFAULT 0, calcium INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL, seq INTEGER NOT NULL);`);
  old.close();
  const db = openDb(file);
  const cols = db.prepare('PRAGMA table_info(mothers)').all().map((c) => c.name);
  for (const c of ['echis_id', 'outcomes', 'outcome_recorded_at']) assert.ok(cols.includes(c), c);
  assert.ok(db.prepare('PRAGMA table_info(devices)').all().some((c) => c.name === 'supervisor_phone'));
});

test('sync stores eCHIS ID and outcomes, rejects unknown outcomes, and reports newly alerted referrals', () => {
  const { db, deviceId, now } = setup();
  const p = pregnancy(now, { outcomes: 'LIVE_BIRTH_WELL,PRE_ECLAMPSIA_DIAGNOSED', delivered: now - 86_400_000 });
  const out = applySync(db, deviceId, p.body, now);
  assert.deepEqual(out.newlyAlerted, [p.ref]);
  const m = db.prepare('SELECT echis_id, outcomes FROM mothers').get();
  assert.equal(m.echis_id, 'ECHIS-123'); assert.equal(m.outcomes, 'LIVE_BIRTH_WELL,PRE_ECLAMPSIA_DIAGNOSED');
  assert.deepEqual(applySync(db, deviceId, p.body, now).newlyAlerted, []);
  assert.throws(() => applySync(db, deviceId, { mothers: [{ ...p.body.mothers[0], outcomes: 'HAPPY', updatedAt: now + 1 }] }, now), /outcomes/);
});

test('server copy of the alert is queued once for the facility', () => {
  const { db, deviceId, now } = setup();
  const p = pregnancy(now);
  queueAlertCopies(db, applySync(db, deviceId, p.body, now).newlyAlerted, now);
  queueAlertCopies(db, [p.ref], now);
  const msgs = db.prepare("SELECT * FROM sms_outbox WHERE purpose = 'alert-copy'").all();
  assert.equal(msgs.length, 1);
  assert.equal(msgs[0].recipient, '0700000001');
  assert.match(msgs[0].body, /Aisha N\., 19, 31 wk, BP 150\/98, protein 2\+/);
  assert.ok(!msgs[0].body.includes('Nakato'), 'only the initial of the second name');
});

test('no confirmation after 3 hours escalates once to supervisor and district', () => {
  const { db, deviceId, now } = setup();
  const p = pregnancy(now, { alertAt: now - 2 * H });
  applySync(db, deviceId, p.body, now);
  assert.equal(runEscalations(db, { now, districtPhone: '0700000099' }), 0, 'not yet 3 hours');
  assert.equal(runEscalations(db, { now: now + 1.5 * H, districtPhone: '0700000099' }), 1);
  assert.equal(runEscalations(db, { now: now + 2 * H, districtPhone: '0700000099' }), 0, 'only once');
  const to = db.prepare("SELECT recipient FROM sms_outbox WHERE purpose = 'escalation' ORDER BY recipient").all().map((r) => r.recipient);
  assert.deepEqual(to, ['0700000020', '0700000099']);
  const r = db.prepare('SELECT status, escalated_at FROM referrals').get();
  assert.equal(r.status, 'ESCALATED'); assert.ok(r.escalated_at);
});

test('confirmed arrivals are never escalated', () => {
  const { db, deviceId, now } = setup();
  const p = pregnancy(now, { alertAt: now - 5 * H });
  p.body.referrals[0].arrivedAt = now - 4 * H;
  applySync(db, deviceId, p.body, now);
  assert.equal(runEscalations(db, { now }), 0);
});

test('outbox retries failures and gives up after 5 attempts', async () => {
  const { db } = setup();
  queueSms(db, '0700000001', 'hello', 'test', 'a');
  let calls = 0;
  const flaky = { name: 'fake', send: async () => (++calls === 1 ? { ok: false, error: 'down' } : { ok: true }) };
  await flushOutbox(db, flaky);
  assert.equal(db.prepare('SELECT status FROM sms_outbox').get().status, 'RETRY');
  await flushOutbox(db, flaky);
  assert.equal(db.prepare('SELECT status FROM sms_outbox').get().status, 'SENT');

  queueSms(db, '0700000002', 'hi', 'test', 'b');
  const dead = { name: 'fake', send: async () => { throw new Error('no network'); } };
  for (let i = 0; i < 6; i++) await flushOutbox(db, dead);
  const m = db.prepare("SELECT status, attempts, error FROM sms_outbox WHERE ref = 'b'").get();
  assert.deepEqual([m.status, m.attempts, m.error], ['FAILED', 5, 'no network']);
});

test("Africa's Talking request is formed correctly", async () => {
  let seen;
  const fake = async (url, opts) => { seen = { url, opts }; return new Response(JSON.stringify({ SMSMessageData: { Recipients: [{ status: 'Success' }] } }), { status: 201 }); };
  const s = createSender({ SMS_PROVIDER: 'africastalking', AT_USERNAME: 'sandbox', AT_API_KEY: 'k', AT_SANDBOX: '1' }, fake);
  assert.deepEqual(await s.send('0700 123 456', 'Test'), { ok: true, id: 'Success' });
  assert.equal(seen.url, 'https://api.sandbox.africastalking.com/version1/messaging');
  assert.equal(seen.opts.headers.apiKey, 'k');
  const form = new URLSearchParams(seen.opts.body);
  assert.equal(form.get('to'), '+256700123456'); assert.equal(form.get('username'), 'sandbox');
  assert.throws(() => createSender({ SMS_PROVIDER: 'africastalking' }), /AT_USERNAME/);
  assert.equal(toInternational('+256700000001'), '+256700000001');
  assert.equal(toInternational('256700000001'), '+256700000001');
});

test('research export has no names, phones, eCHIS IDs or dates, and stable study IDs', () => {
  const { db, deviceId, now } = setup();
  const p = pregnancy(now, { outcomes: 'ECLAMPSIA', delivered: now - 86_400_000 });
  applySync(db, deviceId, p.body, now);
  const csv = researchCsv(db, 'secret-salt');
  for (const banned of ['Aisha', 'Nakato', '0777000000', 'ECHIS-123', p.mu]) assert.ok(!csv.includes(banned), banned);
  assert.ok(!/\d{4}-\d{2}-\d{2}/.test(csv), 'no calendar dates');
  const [header, row] = csv.trim().split('\n');
  assert.equal(header, RESEARCH_COLUMNS.join(','));
  const r = Object.fromEntries(header.split(',').map((h, i) => [h, row.split(',')[i]]));
  assert.equal(r.age_band, '18-19'); assert.equal(r.rf_teenager, '1'); assert.equal(r.ga_first_red, '31');
  assert.equal(r.baseline_sys, '110'); assert.equal(r.max_protein, 'TWO_PLUS'); assert.equal(r.out_eclampsia, '1'); assert.equal(r.out_stillbirth, '0');
  assert.equal(r.n_bluetooth_readings, '1');
  assert.equal(researchCsv(db, 'secret-salt'), csv, 'same salt, same IDs');
  assert.notEqual(researchCsv(db, 'other-salt').split('\n')[1].split(',')[0], r.study_id);
});

test('FHIR export carries the eCHIS ID and the outcome', () => {
  const { db, deviceId, now } = setup();
  applySync(db, deviceId, pregnancy(now, { outcomes: 'STILLBIRTH', delivered: now }).body, now);
  const b = fhirBundle(db);
  const patient = b.entry.find((e) => e.resource.resourceType === 'Patient').resource;
  assert.ok(patient.identifier.some((i) => i.value === 'ECHIS-123'));
  assert.ok(b.entry.some((e) => e.resource.code?.text === 'Pregnancy outcome' && e.resource.valueString === 'Stillbirth'));
});
