import { test } from 'node:test';
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { openDb } from '../src/db.js';
import { applySync } from '../src/app.js';
import { hashToken, newToken } from '../src/auth.js';
import { researchCsv } from '../src/research.js';
import { fhirBundle } from '../src/fhir.js';

function setup() {
  const db = openDb(':memory:');
  const now = Date.now();
  db.prepare('INSERT INTO devices (vht_id, vht_name, vht_phone, supervisor_phone, token_hash, created_at) VALUES (?,?,?,?,?,?)')
    .run('VHT-1', 'Joyce Akello', '+256700000010', '+256700000020', hashToken(newToken()), now);
  return { db, deviceId: 1, now };
}

const mother = (now, extra = {}) => ({
  uuid: randomUUID(), name: 'Rose Namatovu', firstName: 'Rose', surname: 'Namatovu', age: 24, parish: 'Kituntu', phone: '+256772123456',
  gaAtReg: 16, registeredAt: now, riskFactors: '', highRisk: false, deliveredAt: null, preventionReferred: false, aspirin: false, calcium: false,
  idType: 'NATIONAL_ID', idNumber: 'CF12345678ABCD', updatedAt: now, ...extra,
});

test('build 0.4: names and ID are stored, and FHIR carries given name, family name and the NIN', () => {
  const { db, deviceId, now } = setup();
  const m = mother(now);
  applySync(db, deviceId, { mothers: [m], readings: [], referrals: [] }, now);
  const row = db.prepare('SELECT first_name, surname, id_type, id_number FROM mothers WHERE uuid = ?').get(m.uuid);
  assert.deepEqual({ ...row }, { first_name: 'Rose', surname: 'Namatovu', id_type: 'NATIONAL_ID', id_number: 'CF12345678ABCD' });
  const patient = fhirBundle(db).entry.find((e) => e.resource.resourceType === 'Patient').resource;
  assert.deepEqual(patient.name[0].given, ['Rose']);
  assert.equal(patient.name[0].family, 'Namatovu');
  const nin = patient.identifier.find((i) => i.type?.coding?.[0]?.code === 'NI');
  assert.equal(nin.value, 'CF12345678ABCD');
});

test('build 0.4: passport and refugee numbers accepted; bad formats and unknown types rejected', () => {
  const { db, deviceId, now } = setup();
  applySync(db, deviceId, { mothers: [mother(now, { idType: 'PASSPORT', idNumber: 'A01234567' }), mother(now, { idType: 'REFUGEE', idNumber: 'RN1-1234567' }),
    mother(now, { idType: 'NONE', idNumber: null })], readings: [], referrals: [] }, now);
  assert.equal(db.prepare('SELECT COUNT(*) AS n FROM mothers').get().n, 3);
  assert.throws(() => applySync(db, deviceId, { mothers: [mother(now, { idNumber: 'CF123' })], readings: [], referrals: [] }, now), /idNumber/);
  assert.throws(() => applySync(db, deviceId, { mothers: [mother(now, { idType: 'DRIVING' })], readings: [], referrals: [] }, now), /idType/);
});

test('build 0.4: older phones that send only a full name still sync', () => {
  const { db, deviceId, now } = setup();
  const m = mother(now); delete m.firstName; delete m.surname; delete m.idType; delete m.idNumber;
  applySync(db, deviceId, { mothers: [m], readings: [], referrals: [] }, now);
  assert.equal(db.prepare('SELECT name FROM mothers').get().name, 'Rose Namatovu');
});

test('build 0.4: the research export never contains names, phone numbers or ID numbers', () => {
  const { db, deviceId, now } = setup();
  applySync(db, deviceId, { mothers: [mother(now)], readings: [], referrals: [] }, now);
  const csv = researchCsv(db, 'salt');
  for (const secret of ['Rose', 'Namatovu', 'CF12345678ABCD', '772123456', 'NATIONAL_ID']) assert.ok(!csv.includes(secret), secret);
});

test('build 0.5: daily backup is a readable copy, written once a day, and old copies are pruned', async () => {
  const { mkdtempSync, readdirSync } = await import('node:fs');
  const { tmpdir } = await import('node:os');
  const { join } = await import('node:path');
  const { backupDb } = await import('../src/db.js');
  const { db, deviceId, now } = setup();
  applySync(db, deviceId, { mothers: [mother(now)], readings: [], referrals: [] }, now);
  const dir = mkdtempSync(join(tmpdir(), 'bk-'));
  const day = 86_400_000;
  const first = backupDb(db, dir, { keep: 3, now });
  assert.ok(first);
  assert.equal(backupDb(db, dir, { keep: 3, now }), null);
  for (let i = 1; i <= 4; i++) backupDb(db, dir, { keep: 3, now: now + i * day });
  assert.equal(readdirSync(dir).length, 3);
  const copy = openDb(join(dir, readdirSync(dir).sort().at(-1)));
  assert.equal(copy.prepare('SELECT first_name FROM mothers').get().first_name, 'Rose');
});

test('build 0.6: date of birth is stored, goes to FHIR as birthDate, and is never in the research export', () => {
  const { db, deviceId, now } = setup();
  applySync(db, deviceId, { mothers: [mother(now, { dob: '2004-03-12' })], readings: [], referrals: [] }, now);
  assert.equal(db.prepare('SELECT dob FROM mothers').get().dob, '2004-03-12');
  const patient = fhirBundle(db).entry.find((e) => e.resource.resourceType === 'Patient').resource;
  assert.equal(patient.birthDate, '2004-03-12');
  assert.ok(!researchCsv(db, 'salt').includes('2004-03-12'));
  assert.throws(() => applySync(db, deviceId, { mothers: [mother(now, { dob: '12/03/2004' })], readings: [], referrals: [] }, now), /dob/);
});

test('build 0.7: profile is cleaned and stored, reaches facilities and FHIR, and only safe fields reach research', () => {
  const { db, deviceId, now } = setup();
  const profile = { kinName: 'Paul Ssemanda', kinRelationship: 'HUSBAND_PARTNER', kinPhone: '+256772000111', landmark: 'Behind St Paul church',
    latitude: 0.3476, longitude: 32.5825, gravida: 3, parity: 2, pastProblems: ['PRE_ECLAMPSIA'], heightCm: 160, weightKg: 64,
    muacMm: 225, hbGdl: 10.2, bloodGroup: 'O_POS', lmp: now - 20 * 7 * 86_400_000, unknownKey: 'dropped' };
  const m = mother(now, { profile, consentAt: now });
  applySync(db, deviceId, { mothers: [m], readings: [{ uuid: randomUUID(), motherUuid: m.uuid, timestamp: now, ga: 20, sys: 150, dia: 95,
    protein: 'TWO_PLUS', symptoms: '', postpartum: false, source: 'MANUAL', level: 'RED', reasons: 'x', updatedAt: now, weightKg: 64.5 }], referrals: [] }, now);
  const stored = JSON.parse(db.prepare('SELECT profile FROM mothers').get().profile);
  assert.equal(stored.unknownKey, undefined);
  assert.equal(stored.kinName, 'Paul Ssemanda');
  assert.equal(db.prepare('SELECT weight_kg FROM readings').get().weight_kg, 64.5);
  const bundle = fhirBundle(db);
  const patient = bundle.entry.find((e) => e.resource.resourceType === 'Patient').resource;
  assert.equal(patient.contact[0].telecom[0].value, '+256772000111');
  assert.match(patient.address[0].text, /St Paul/);
  const codes = bundle.entry.map((e) => e.resource.code?.coding?.[0]?.code).filter(Boolean);
  for (const c of ['8302-2', '29463-7', '39156-5', '718-7', '11996-6', '11977-6', '8665-2', '11778-8', '882-1']) assert.ok(codes.includes(c), c);
  const csv = researchCsv(db, 'salt');
  for (const secret of ['Paul', '772000111', 'St Paul', '0.3476']) assert.ok(!csv.includes(secret), secret);
  assert.match(csv.split('\n')[0], /gravida,parity,bmi,muac_low,anaemic/);
  assert.throws(() => applySync(db, deviceId, { mothers: [mother(now, { profile: { gravida: 2, parity: 2 } })], readings: [], referrals: [] }, now), /parity/);
  assert.throws(() => applySync(db, deviceId, { mothers: [mother(now, { profile: { transport: 'HELICOPTER' } })], readings: [], referrals: [] }, now), /transport/);
});
