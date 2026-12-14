import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { openDb } from '../src/db.js';
import { createApp } from '../src/app.js';
import { hashSecret, hashToken, LoginGuard, newToken } from '../src/auth.js';
import { nextDue, DAY } from '../src/rules.js';

let db, server, base, deviceToken, otherToken;

before(async () => {
  db = openDb(':memory:');
  const now = Date.now();
  const fac = db.prepare('INSERT INTO facilities (id, name, phone, distance_km, mg, ahtn, midwife, pin_hash, updated_at, seq) VALUES (?,?,?,?,?,?,?,?,?,1)');
  fac.run('f1', 'Hillside', '0700000001', 6, 1, 1, 1, hashSecret('1111'), now);
  fac.run('f3', 'Ridge', '0700000003', 3, 0, 0, 1, hashSecret('3333'), now);
  deviceToken = newToken(); otherToken = newToken();
  const dev = db.prepare('INSERT INTO devices (vht_id, vht_name, token_hash, created_at) VALUES (?,?,?,?)');
  dev.run('VHT-1', 'Joyce', hashToken(deviceToken), now);
  dev.run('VHT-2', 'Other', hashToken(otherToken), now);
  db.prepare("INSERT INTO users (username, pass_hash, role, created_at) VALUES ('dho', ?, 'district', ?)").run(hashSecret('correct horse battery'), now);
  server = createApp(db, { guard: new LoginGuard() });
  await new Promise((r) => server.listen(0, r));
  base = `http://127.0.0.1:${server.address().port}`;
});
after(() => server.close());

const call = async (method, path, body, token) => {
  const res = await fetch(base + path, {
    method, headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  return { status: res.status, body: await res.json().catch(() => null) };
};

const motherId = randomUUID(), readingId = randomUUID(), referralId = randomUUID();
const t0 = Date.now() - 60_000;
const mother = { uuid: motherId, name: 'Aisha Nakato', age: 19, parish: 'Kituntu', phone: null, gaAtReg: 12, registeredAt: t0 - 100 * DAY, riskFactors: 'FIRST_PREGNANCY,TEENAGER', highRisk: true, deliveredAt: null, preventionReferred: true, aspirin: true, calcium: true, updatedAt: t0 };
const reading = { uuid: readingId, motherUuid: motherId, timestamp: t0, ga: 31, sys: 146, dia: 95, protein: 'ONE_PLUS', symptoms: 'SEVERE_HEADACHE', postpartum: false, source: 'BLUETOOTH', level: 'RED', reasons: 'High blood pressure with protein', updatedAt: t0 };
const referral = { uuid: referralId, motherUuid: motherId, readingUuid: readingId, facilityId: 'f1', createdAt: t0, alertSentAt: t0 + 1000, transportAt: null, arrivedAt: null, treatedAt: null, escalatedAt: null, updatedAt: t0 };

test('pages and health check load', async () => {
  for (const p of ['/', '/facility', '/district']) assert.equal((await fetch(base + p)).status, 200);
  assert.equal((await call('GET', '/healthz')).body.ok, true);
});

test('sync needs a device token', async () => {
  assert.equal((await call('POST', '/api/sync', {})).status, 401);
  assert.equal((await call('POST', '/api/sync', {}, newToken())).status, 401);
});

test('device pushes a mother, a red reading and a referral; gets facilities back', async () => {
  const r = await call('POST', '/api/sync', { since: 0, mothers: [mother], readings: [reading], referrals: [referral] }, deviceToken);
  assert.equal(r.status, 200, JSON.stringify(r.body));
  assert.deepEqual(r.body.accepted, { mothers: 1, readings: 1, referrals: 1 });
  assert.equal(r.body.facilities.length, 2);
  assert.equal(r.body.referrals[0].status, 'ALERTED');
});

test('sync is idempotent and rejects bad data', async () => {
  const again = await call('POST', '/api/sync', { mothers: [mother], readings: [reading], referrals: [referral] }, deviceToken);
  assert.equal(again.status, 200);
  assert.equal(db.prepare('SELECT COUNT(*) AS n FROM readings').get().n, 1);
  const bad = await call('POST', '/api/sync', { readings: [{ ...reading, uuid: randomUUID(), sys: 80, dia: 90 }] }, deviceToken);
  assert.equal(bad.status, 400);
});

test('another device cannot overwrite this device’s records', async () => {
  const r = await call('POST', '/api/sync', { mothers: [{ ...mother, name: 'Changed', updatedAt: Date.now() }] }, otherToken);
  assert.equal(r.status, 403);
  assert.equal(db.prepare('SELECT name FROM mothers WHERE uuid = ?').get(motherId).name, 'Aisha Nakato');
});

test('facility login is protected and locks after 5 wrong PINs', async () => {
  assert.equal((await call('POST', '/api/facility/login', { facilityId: 'f3', pin: '0000' })).status, 401);
  for (let i = 0; i < 4; i++) await call('POST', '/api/facility/login', { facilityId: 'f3', pin: '0000' });
  assert.equal((await call('POST', '/api/facility/login', { facilityId: 'f3', pin: '3333' })).status, 429);
});

test('facility sees the referral, confirms arrival and treatment; the phone gets it on next sync', async () => {
  const login = await call('POST', '/api/facility/login', { facilityId: 'f1', pin: '1111' });
  assert.equal(login.status, 200);
  const tok = login.body.token;
  const me = await call('GET', '/api/facility/me', undefined, tok);
  assert.equal(me.body.referrals.length, 1);
  assert.equal(me.body.referrals[0].mother.name, 'Aisha Nakato');
  assert.equal(me.body.referrals[0].reading.sys, 146);

  assert.equal((await call('POST', `/api/facility/referrals/${referralId}/treated`, {}, tok)).status, 400);
  assert.equal((await call('POST', `/api/facility/referrals/${referralId}/arrived`, {}, tok)).body.status, 'ARRIVED');
  const done = await call('POST', `/api/facility/referrals/${referralId}/treated`, { treatment: 'Magnesium sulfate given' }, tok);
  assert.equal(done.body.status, 'TREATED');

  const seqBefore = 0;
  const sync = await call('POST', '/api/sync', { since: seqBefore }, deviceToken);
  const ref = sync.body.referrals.find((r) => r.uuid === referralId);
  assert.equal(ref.status, 'TREATED'); assert.equal(ref.treatment, 'Magnesium sulfate given'); assert.equal(ref.confirmedBy, 'facility');
});

test('a facility cannot touch another facility’s referral, and devices cannot use facility routes', async () => {
  const login = await call('POST', '/api/facility/login', { facilityId: 'f1', pin: '1111' });
  db.prepare("UPDATE facilities SET pin_hash = ? WHERE id = 'f3'").run(hashSecret('3333'));
  assert.equal((await call('GET', '/api/facility/me', undefined, deviceToken)).status, 403);
  const other = randomUUID();
  assert.equal((await call('POST', `/api/facility/referrals/${other}/arrived`, {}, login.body.token)).status, 404);
});

test('facility readiness updates reach phones', async () => {
  const login = await call('POST', '/api/facility/login', { facilityId: 'f1', pin: '1111' });
  const before = db.prepare('SELECT n FROM seq').get().n;
  const r = await call('PUT', '/api/facility/readiness', { hasMagnesiumSulfate: false, hasAntihypertensives: true, midwifeOnDuty: true }, login.body.token);
  assert.equal(r.body.hasMagnesiumSulfate, false);
  const sync = await call('POST', '/api/sync', { since: before }, deviceToken);
  assert.deepEqual(sync.body.facilities.map((f) => [f.id, f.hasMagnesiumSulfate]), [['f1', false]]);
});

test('district summary and FHIR export need a district login', async () => {
  assert.equal((await call('GET', '/api/district/summary', undefined, deviceToken)).status, 403);
  assert.equal((await call('POST', '/api/district/login', { username: 'dho', password: 'wrong' })).status, 401);
  const login = await call('POST', '/api/district/login', { username: 'dho', password: 'correct horse battery' });
  const s = await call('GET', '/api/district/summary', undefined, login.body.token);
  assert.equal(s.status, 200);
  assert.equal(s.body.redAlerts, 1); assert.equal(s.body.treated, 1); assert.equal(s.body.treatedPct, 100);
  assert.equal(s.body.highRisk, 1);
  assert.ok(s.body.medianAlertToTreatmentMinutes >= 0);
  assert.equal(s.body.byParish[0].parish, 'Kituntu');

  const f = await call('GET', '/api/export/fhir', undefined, login.body.token);
  assert.equal(f.body.resourceType, 'Bundle');
  const types = f.body.entry.map((e) => e.resource.resourceType);
  for (const t of ['Patient', 'Observation', 'RiskAssessment', 'ServiceRequest']) assert.ok(types.includes(t), t);
  const bp = f.body.entry.find((e) => e.resource.code?.coding?.[0]?.code === '85354-9').resource;
  assert.equal(bp.component[0].valueQuantity.value, 146);
  assert.equal(bp.subject.reference, `urn:mamasignal:Patient/${motherId}`);
});

test('schedule matches the phone rules', () => {
  const last = { timestamp: 10 * DAY, ga: 24, level: 'GREEN' };
  assert.equal(nextDue({ last, highRisk: false, deliveredAt: null, postpartumTimes: [], now: 0 }), 38 * DAY);
  assert.equal(nextDue({ last, highRisk: true, deliveredAt: null, postpartumTimes: [], now: 0 }), 24 * DAY);
  assert.equal(nextDue({ last: { ...last, level: 'YELLOW' }, highRisk: false, deliveredAt: null, postpartumTimes: [], now: 0 }), 17 * DAY);
  const d = 100 * DAY;
  assert.equal(nextDue({ last: null, highRisk: false, deliveredAt: d, postpartumTimes: [d + 3 * DAY], now: 0 }), d + 7 * DAY);
});
