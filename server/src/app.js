import { createServer } from 'node:http';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';
import { audit, nextSeq, referralStatus, tx } from './db.js';
import { authenticate, createSession, LoginGuard, verifySecret } from './auth.js';
import { isOverdue, median, nextDue } from './rules.js';
import { fhirBundle } from './fhir.js';
import { queueAlertCopies } from './sms.js';
import { researchCsv } from './research.js';

const PUBLIC = join(dirname(fileURLToPath(import.meta.url)), '..', 'public');
const MAX_BODY = 1_000_000;

class HttpError extends Error { constructor(status, msg) { super(msg); this.status = status; } }
const bad = (msg) => new HttpError(400, msg);

// ---------- validation ----------
const isStr = (v, max = 200) => typeof v === 'string' && v.length > 0 && v.length <= max;
const isInt = (v, lo, hi) => Number.isInteger(v) && v >= lo && v <= hi;
const optInt = (v) => v === null || v === undefined || Number.isInteger(v);
const UUID = /^[0-9a-f-]{36}$/i;
const LEVELS = ['GREEN', 'YELLOW', 'RED'];
const PROTEIN = ['NEGATIVE', 'TRACE', 'ONE_PLUS', 'TWO_PLUS', 'THREE_PLUS'];
export const ID_TYPES = ['NATIONAL_ID', 'PASSPORT', 'REFUGEE', 'NONE'];
const ID_FORMAT = { NATIONAL_ID: /^[A-Z]{2}[A-Z0-9]{12}$/, PASSPORT: /^[A-Z0-9]{6,12}$/, REFUGEE: /^[A-Z0-9][A-Z0-9/-]{3,23}$/ };
// The mother's profile (build 0.7): only these keys are kept, each checked for its type and range.
const PROFILE_ENUMS = {
  kinRelationship: ['HUSBAND_PARTNER', 'MOTHER', 'MOTHER_IN_LAW', 'SISTER', 'FATHER', 'BROTHER', 'AUNT', 'FRIEND', 'OTHER'],
  decisionMaker: ['HERSELF', 'HUSBAND_PARTNER', 'MOTHER_IN_LAW', 'MOTHER', 'FATHER', 'OTHER'],
  transport: ['BODA_BODA', 'TAXI', 'AMBULANCE', 'PRIVATE_CAR', 'BICYCLE', 'WALKING'],
  savings: ['YES', 'PARTLY', 'NO'],
  bloodGroup: ['A_POS', 'A_NEG', 'B_POS', 'B_NEG', 'AB_POS', 'AB_NEG', 'O_POS', 'O_NEG'],
};
const PROFILE_SETS = {
  pastProblems: ['PRE_ECLAMPSIA', 'STILLBIRTH', 'MISCARRIAGE', 'CAESAREAN', 'NEWBORN_DEATH', 'HEAVY_BLEEDING', 'PRETERM_BIRTH'],
  conditions: ['HYPERTENSION', 'DIABETES', 'KIDNEY_DISEASE', 'AUTOIMMUNE', 'SICKLE_CELL', 'HEART_DISEASE', 'EPILEPSY', 'ASTHMA'],
};
const PROFILE_TEXT = ['kinName', 'kinPhone', 'decisionMakerName', 'decisionMakerPhone', 'landmark', 'plannedFacilityId', 'transportPhone',
  'companionName', 'companionPhone', 'ancNumber', 'ancClinic', 'language'];
const PROFILE_NUM = { latitude: [-90, 90], longitude: [-180, 180], locationAccuracyM: [0, 100000], gravida: [1, 20], parity: [0, 19],
  lmp: [0, 9e15], heightCm: [120, 200], weightKg: [30, 180], muacMm: [150, 450], hbGdl: [3, 20] };
export function cleanProfile(p) {
  if (p == null) return null;
  if (typeof p !== 'object' || Array.isArray(p)) throw bad('mother.profile');
  const out = {};
  for (const [k, v] of Object.entries(p)) {
    if (v == null) continue;
    if (PROFILE_TEXT.includes(k)) { if (typeof v !== 'string' || v.length > 200) throw bad(`profile.${k}`); out[k] = v; }
    else if (k in PROFILE_ENUMS) { if (!PROFILE_ENUMS[k].includes(v)) throw bad(`profile.${k}`); out[k] = v; }
    else if (k in PROFILE_SETS) { if (!Array.isArray(v) || !v.every((x) => PROFILE_SETS[k].includes(x))) throw bad(`profile.${k}`); out[k] = [...new Set(v)]; }
    else if (k in PROFILE_NUM) { const [lo, hi] = PROFILE_NUM[k]; if (typeof v !== 'number' || !(v >= lo && v <= hi)) throw bad(`profile.${k}`); out[k] = v; }
  }
  if (out.gravida != null && out.parity != null && out.parity > out.gravida - 1) throw bad('profile.parity');
  return out;
}
// What a facility needs to reach her family and find her home, taken from her profile.
function contactFor(profileText) {
  let p = null;
  try { p = profileText ? JSON.parse(profileText) : null; } catch { p = null; }
  if (!p) return {};
  return {
    kin: p.kinName || p.kinPhone ? { name: p.kinName ?? null, relationship: p.kinRelationship ?? null, phone: p.kinPhone ?? null } : null,
    landmark: p.landmark ?? null,
    location: p.latitude != null && p.longitude != null ? { lat: p.latitude, lng: p.longitude } : null,
  };
}
export const OUTCOMES = ['LIVE_BIRTH_WELL', 'PRE_ECLAMPSIA_DIAGNOSED', 'ECLAMPSIA', 'STILLBIRTH', 'NEONATAL_DEATH', 'MATERNAL_DEATH', 'PREGNANCY_LOSS', 'MOVED_AWAY'];

function checkMother(m) {
  if (!UUID.test(m.uuid ?? '')) throw bad('mother.uuid');
  if (!isStr(m.name) || !isInt(m.age, 10, 60) || !isStr(m.parish) || !isInt(m.gaAtReg, 1, 45)) throw bad('mother fields');
  if (!isInt(m.registeredAt, 0, 9e15) || !isInt(m.updatedAt, 0, 9e15) || typeof m.riskFactors !== 'string') throw bad('mother fields');
  if (!optInt(m.deliveredAt) || !optInt(m.outcomeRecordedAt)) throw bad('mother dates');
  if (m.echisId != null && !isStr(m.echisId, 64)) throw bad('mother.echisId');
  if ((m.firstName != null && typeof m.firstName !== 'string') || (m.surname != null && typeof m.surname !== 'string')) throw bad('mother names');
  if (String(m.firstName ?? '').length > 40 || String(m.surname ?? '').length > 40) throw bad('mother names');
  if (m.idType != null && !ID_TYPES.includes(m.idType)) throw bad('mother.idType');
  m.profile = cleanProfile(m.profile);
  if (m.consentAt != null && !isInt(m.consentAt, 0, 9e15)) throw bad('mother.consentAt');
  if (m.dob != null && !(typeof m.dob === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(m.dob) && !Number.isNaN(Date.parse(m.dob)))) throw bad('mother.dob');
  if (m.idNumber != null && !(ID_FORMAT[m.idType]?.test(m.idNumber))) throw bad('mother.idNumber');
  if (m.outcomes != null && m.outcomes !== '' && !String(m.outcomes).split(',').every((o) => OUTCOMES.includes(o))) throw bad('mother.outcomes');
}
function checkReading(r) {
  if (!UUID.test(r.uuid ?? '') || !UUID.test(r.motherUuid ?? '')) throw bad('reading ids');
  if (!isInt(r.sys, 50, 300) || !isInt(r.dia, 20, 200) || r.sys <= r.dia) throw bad('reading bp');
  if (!PROTEIN.includes(r.protein) || !LEVELS.includes(r.level) || typeof r.symptoms !== 'string') throw bad('reading fields');
  if (!isInt(r.timestamp, 0, 9e15) || !isInt(r.updatedAt, 0, 9e15) || !optInt(r.ga)) throw bad('reading times');
  if (r.weightKg != null && !(typeof r.weightKg === 'number' && r.weightKg >= 30 && r.weightKg <= 180)) throw bad('reading weight');
}
function checkReferral(r) {
  if (!UUID.test(r.uuid ?? '') || !UUID.test(r.motherUuid ?? '') || !UUID.test(r.readingUuid ?? '')) throw bad('referral ids');
  for (const k of ['createdAt', 'updatedAt']) if (!isInt(r[k], 0, 9e15)) throw bad('referral ' + k);
  for (const k of ['alertSentAt', 'transportAt', 'arrivedAt', 'treatedAt', 'escalatedAt']) if (!optInt(r[k])) throw bad('referral ' + k);
}

// ---------- helpers ----------
async function readJson(req) {
  let size = 0; const chunks = [];
  for await (const c of req) { size += c.length; if (size > MAX_BODY) throw new HttpError(413, 'Body too large'); chunks.push(c); }
  if (!size) return {};
  try { return JSON.parse(Buffer.concat(chunks).toString('utf8')); } catch { throw bad('Invalid JSON'); }
}
function send(res, status, body, type = 'application/json; charset=utf-8') {
  const data = typeof body === 'string' || Buffer.isBuffer(body) ? body : JSON.stringify(body);
  res.writeHead(status, {
    'Content-Type': type, 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff',
    'Referrer-Policy': 'no-referrer', 'X-Frame-Options': 'DENY',
  });
  res.end(data);
}
function allow(auth, ...roles) {
  if (!auth) throw new HttpError(401, 'Sign in required');
  if (!roles.includes(auth.role)) throw new HttpError(403, 'Not allowed');
}
const facilityOut = (f) => ({ id: f.id, name: f.name, phone: f.phone, distanceKm: f.distance_km, hasMagnesiumSulfate: !!f.mg, hasAntihypertensives: !!f.ahtn, midwifeOnDuty: !!f.midwife, updatedAt: f.updated_at });
const referralOut = (r) => ({
  uuid: r.uuid, motherUuid: r.mother_uuid, readingUuid: r.reading_uuid, facilityId: r.facility_id, createdAt: r.created_at,
  alertSentAt: r.alert_sent_at, transportAt: r.transport_at, arrivedAt: r.arrived_at, treatedAt: r.treated_at,
  escalatedAt: r.escalated_at, treatment: r.treatment, status: r.status, confirmedBy: r.confirmed_by,
});

// ---------- sync ----------
export function applySync(db, deviceId, body, now = Date.now()) {
  const mothers = Array.isArray(body.mothers) ? body.mothers : [];
  const readings = Array.isArray(body.readings) ? body.readings : [];
  const referrals = Array.isArray(body.referrals) ? body.referrals : [];
  if (mothers.length + readings.length + referrals.length > 5000) throw bad('Too many records in one sync');
  mothers.forEach(checkMother); readings.forEach(checkReading); referrals.forEach(checkReferral);
  const since = Number.isInteger(body.since) ? body.since : 0;

  return tx(db, () => {
    const own = (table, uuid) => {
      const row = db.prepare(`SELECT device_id FROM ${table} WHERE uuid = ?`).get(uuid);
      if (row && row.device_id !== deviceId) throw new HttpError(403, `${table} ${uuid} belongs to another device`);
      return row;
    };
    for (const m of mothers) {
      own('mothers', m.uuid);
      const cur = db.prepare('SELECT updated_at FROM mothers WHERE uuid = ?').get(m.uuid);
      if (cur && cur.updated_at >= m.updatedAt) continue;
      db.prepare(`INSERT INTO mothers (uuid, device_id, name, age, parish, phone, ga_at_reg, registered_at, risk_factors, high_risk,
        delivered_at, prevention_referred, aspirin, calcium, echis_id, outcomes, outcome_recorded_at, updated_at, seq, first_name, surname, id_type, id_number, dob, profile, consent_at)
        VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
        ON CONFLICT(uuid) DO UPDATE SET name=excluded.name, age=excluded.age, parish=excluded.parish, phone=excluded.phone,
        ga_at_reg=excluded.ga_at_reg, risk_factors=excluded.risk_factors, high_risk=excluded.high_risk, delivered_at=excluded.delivered_at,
        prevention_referred=excluded.prevention_referred, aspirin=excluded.aspirin, calcium=excluded.calcium, echis_id=excluded.echis_id,
        outcomes=excluded.outcomes, outcome_recorded_at=excluded.outcome_recorded_at, updated_at=excluded.updated_at, seq=excluded.seq,
        first_name=excluded.first_name, surname=excluded.surname, id_type=excluded.id_type, id_number=excluded.id_number, dob=excluded.dob, profile=excluded.profile, consent_at=excluded.consent_at`)
        .run(m.uuid, deviceId, m.name, m.age, m.parish, m.phone ?? null, m.gaAtReg, m.registeredAt, m.riskFactors, m.highRisk ? 1 : 0,
          m.deliveredAt ?? null, m.preventionReferred ? 1 : 0, m.aspirin ? 1 : 0, m.calcium ? 1 : 0, m.echisId ?? null,
          m.outcomes || null, m.outcomeRecordedAt ?? null, m.updatedAt, nextSeq(db),
          m.firstName || null, m.surname || null, m.idType ?? null, m.idType === 'NONE' ? null : (m.idNumber ?? null), m.dob ?? null,
          m.profile ? JSON.stringify(m.profile) : null, m.consentAt ?? null);
    }
    for (const r of readings) {
      own('readings', r.uuid);
      if (!db.prepare('SELECT 1 FROM mothers WHERE uuid = ? AND device_id = ?').get(r.motherUuid, deviceId)) throw bad(`Unknown mother ${r.motherUuid}`);
      if (db.prepare('SELECT 1 FROM readings WHERE uuid = ?').get(r.uuid)) continue; // readings never change once taken
      db.prepare(`INSERT INTO readings (uuid, mother_uuid, device_id, timestamp, ga, sys, dia, protein, symptoms, postpartum, source, level, reasons, updated_at, seq, weight_kg)
        VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)`)
        .run(r.uuid, r.motherUuid, deviceId, r.timestamp, r.ga ?? null, r.sys, r.dia, r.protein, r.symptoms, r.postpartum ? 1 : 0,
          String(r.source ?? 'MANUAL'), r.level, String(r.reasons ?? ''), r.updatedAt, nextSeq(db), r.weightKg ?? null);
    }
    const newlyAlerted = [];
    for (const r of referrals) {
      own('referrals', r.uuid);
      if (r.facilityId && !db.prepare('SELECT 1 FROM facilities WHERE id = ?').get(r.facilityId)) throw bad(`Unknown facility ${r.facilityId}`);
      const cur = db.prepare('SELECT * FROM referrals WHERE uuid = ?').get(r.uuid);
      // Timestamps only move forward: the first recorded time for each step wins, whoever recorded it.
      const merged = {
        facility_id: cur?.alert_sent_at ? cur.facility_id : (r.facilityId ?? cur?.facility_id ?? null),
        alert_sent_at: cur?.alert_sent_at ?? r.alertSentAt ?? null,
        transport_at: cur?.transport_at ?? r.transportAt ?? null,
        arrived_at: cur?.arrived_at ?? r.arrivedAt ?? null,
        treated_at: cur?.treated_at ?? r.treatedAt ?? null,
        escalated_at: cur?.escalated_at ?? r.escalatedAt ?? null,
        treatment: cur?.treatment ?? r.treatment ?? null,
        confirmed_by: cur?.confirmed_by ?? ((r.arrivedAt || r.treatedAt) ? 'vht' : null),
      };
      merged.status = referralStatus(merged);
      if (merged.alert_sent_at && !cur?.alert_sent_at) newlyAlerted.push(r.uuid);
      if (cur) {
        db.prepare(`UPDATE referrals SET facility_id=?, alert_sent_at=?, transport_at=?, arrived_at=?, treated_at=?, escalated_at=?,
          treatment=?, confirmed_by=?, status=?, updated_at=?, seq=? WHERE uuid=?`)
          .run(merged.facility_id, merged.alert_sent_at, merged.transport_at, merged.arrived_at, merged.treated_at, merged.escalated_at,
            merged.treatment, merged.confirmed_by, merged.status, now, nextSeq(db), r.uuid);
      } else {
        db.prepare(`INSERT INTO referrals (uuid, mother_uuid, reading_uuid, device_id, facility_id, created_at, alert_sent_at, transport_at,
          arrived_at, treated_at, escalated_at, treatment, status, confirmed_by, updated_at, seq) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)`)
          .run(r.uuid, r.motherUuid, r.readingUuid, deviceId, merged.facility_id, r.createdAt, merged.alert_sent_at, merged.transport_at,
            merged.arrived_at, merged.treated_at, merged.escalated_at, merged.treatment, merged.status, merged.confirmed_by, now, nextSeq(db));
      }
    }
    db.prepare('UPDATE devices SET last_sync_at = ? WHERE id = ?').run(now, deviceId);
    const seq = db.prepare('SELECT n FROM seq').get().n;
    return {
      serverSeq: seq,
      serverTime: now,
      facilities: db.prepare('SELECT * FROM facilities WHERE seq > ? ORDER BY id').all(since).map(facilityOut),
      referrals: db.prepare('SELECT * FROM referrals WHERE device_id = ? AND seq > ?').all(deviceId, since).map(referralOut),
      accepted: { mothers: mothers.length, readings: readings.length, referrals: referrals.length },
      newlyAlerted,
    };
  });
}

// ---------- facility ----------
function facilityReferrals(db, facilityId) {
  const rows = db.prepare(`SELECT r.*, m.name, m.age, m.parish, m.phone AS mother_phone, m.id_type, m.id_number, m.profile AS mother_profile, m.ga_at_reg, m.registered_at, m.delivered_at,
      d.vht_name, rd.sys, rd.dia, rd.protein, rd.symptoms, rd.reasons, rd.ga AS reading_ga, rd.postpartum
    FROM referrals r JOIN mothers m ON m.uuid = r.mother_uuid JOIN devices d ON d.id = r.device_id
    LEFT JOIN readings rd ON rd.uuid = r.reading_uuid
    WHERE r.facility_id = ? AND r.alert_sent_at IS NOT NULL AND (r.treated_at IS NULL OR r.treated_at > ?)
    ORDER BY (r.treated_at IS NOT NULL), r.alert_sent_at DESC`).all(facilityId, Date.now() - 14 * 86_400_000);
  return rows.map((r) => ({
    ...referralOut(r), mother: { name: r.name, age: r.age, parish: r.parish, phone: r.mother_phone, idType: r.id_type ?? null, idNumber: r.id_number ?? null, ...contactFor(r.mother_profile) },
    vhtName: r.vht_name, reading: { sys: r.sys, dia: r.dia, protein: r.protein, symptoms: r.symptoms, reasons: r.reasons, ga: r.reading_ga, postpartum: !!r.postpartum },
  }));
}

function confirmStep(db, facilityId, uuid, step, treatment) {
  const r = db.prepare('SELECT * FROM referrals WHERE uuid = ? AND facility_id = ?').get(uuid, facilityId);
  if (!r) throw new HttpError(404, 'Referral not found for this facility');
  const now = Date.now();
  const next = { ...r };
  if (step === 'arrived') next.arrived_at = r.arrived_at ?? now;
  if (step === 'treated') {
    if (!isStr(treatment, 500)) throw bad('Say what treatment was given');
    next.arrived_at = r.arrived_at ?? now; next.treated_at = r.treated_at ?? now; next.treatment = r.treatment ?? treatment;
  }
  next.status = referralStatus(next);
  db.prepare('UPDATE referrals SET arrived_at=?, treated_at=?, treatment=?, status=?, confirmed_by=?, updated_at=?, seq=? WHERE uuid=?')
    .run(next.arrived_at, next.treated_at, next.treatment, next.status, 'facility', now, nextSeq(db), uuid);
  audit(db, `facility:${facilityId}`, `referral.${step}`, uuid);
  return referralOut(db.prepare('SELECT * FROM referrals WHERE uuid = ?').get(uuid));
}

// ---------- district ----------
export function districtSummary(db, now = Date.now()) {
  const mothers = db.prepare('SELECT * FROM mothers').all();
  const readings = db.prepare('SELECT * FROM readings ORDER BY timestamp').all();
  const referrals = db.prepare('SELECT * FROM referrals').all();
  const facilities = db.prepare('SELECT * FROM facilities ORDER BY distance_km').all();
  const byMother = new Map(mothers.map((m) => [m.uuid, []]));
  readings.forEach((r) => byMother.get(r.mother_uuid)?.push(r));

  const rows = mothers.map((m) => {
    const rs = byMother.get(m.uuid) ?? [];
    const last = rs.at(-1);
    const refs = referrals.filter((r) => r.mother_uuid === m.uuid);
    const open = refs.some((r) => !r.treated_at);
    const treatedAfter = last && refs.some((r) => r.treated_at && r.treated_at >= last.timestamp);
    let status = open ? 'RED' : last?.level ?? 'GREEN';
    if (status === 'RED' && !open && treatedAfter) status = 'YELLOW';
    const due = nextDue({ last, highRisk: !!m.high_risk, deliveredAt: m.delivered_at, postpartumTimes: rs.filter((r) => r.postpartum).map((r) => r.timestamp), now });
    const active = !m.delivered_at || now - m.delivered_at <= 42 * 86_400_000;
    return { uuid: m.uuid, name: m.name, parish: m.parish, status, highRisk: !!m.high_risk, aspirin: !!m.aspirin, due, overdue: isOverdue(due, now), active };
  });
  const alerted = referrals.filter((r) => r.alert_sent_at);
  const treated = alerted.filter((r) => r.treated_at);
  const hi = rows.filter((r) => r.highRisk);
  const parishes = [...new Set(rows.map((r) => r.parish))].sort();
  const recent = alerted.filter((r) => now - r.alert_sent_at < 30 * 86_400_000).length;
  const lateHigh = mothers.filter((m) => m.high_risk && !m.delivered_at && m.ga_at_reg + Math.trunc((now - m.registered_at) / (7 * 86_400_000)) >= 28).length;
  return {
    generatedAt: now,
    womenFollowed: rows.filter((r) => r.active).length,
    highRisk: hi.length,
    highRiskOnAspirinPct: hi.length ? Math.round((100 * hi.filter((r) => r.aspirin).length) / hi.length) : 0,
    redAlerts: alerted.length,
    treated: treated.length,
    treatedPct: alerted.length ? Math.round((100 * treated.length) / alerted.length) : 0,
    medianAlertToTreatmentMinutes: (() => { const m = median(treated.map((r) => (r.treated_at - r.alert_sent_at) / 60000)); return m == null ? null : Math.round(m); })(),
    overdue: rows.filter((r) => r.overdue).map((r) => ({ name: r.name, parish: r.parish, due: r.due, status: r.status })),
    byParish: parishes.map((p) => {
      const ms = rows.filter((r) => r.parish === p);
      return { parish: p, red: ms.filter((r) => r.status === 'RED').length, yellow: ms.filter((r) => r.status === 'YELLOW').length, green: ms.filter((r) => r.status === 'GREEN').length };
    }),
    magnesiumSulfateCoursesNext30Days: { estimate: Math.ceil(recent + lateHigh * 0.1), recentRedAlerts: recent, highRiskPast28Weeks: lateHigh, method: 'one course per red alert in the last 30 days plus 10% of high-risk women past 28 weeks (placeholder until fitted on pilot data)' },
    facilities: facilities.map(facilityOut),
    referrals: alerted.sort((a, b) => b.alert_sent_at - a.alert_sent_at).slice(0, 100).map((r) => ({
      ...referralOut(r), motherName: mothers.find((m) => m.uuid === r.mother_uuid)?.name,
      facilityName: facilities.find((f) => f.id === r.facility_id)?.name,
    })),
    outcomes: Object.fromEntries(OUTCOMES.map((o) => [o, mothers.filter((m) => (m.outcomes ?? '').split(',').includes(o)).length])),
    outcomesRecorded: mothers.filter((m) => m.outcome_recorded_at).length,
    deliveredWithoutOutcome: mothers.filter((m) => m.delivered_at && !m.outcome_recorded_at).length,
    smsFailed: db.prepare("SELECT COUNT(*) AS n FROM sms_outbox WHERE status = 'FAILED'").get().n,
    escalated: referrals.filter((r) => r.escalated_at).length,
    devices: db.prepare('SELECT vht_id, vht_name, parish, last_sync_at FROM devices WHERE revoked = 0').all()
      .map((d) => ({ vhtId: d.vht_id, name: d.vht_name, parish: d.parish, lastSyncAt: d.last_sync_at })),
  };
}

// ---------- app ----------
export function createApp(db, { guard = new LoginGuard(), log = () => {}, alertCopies = false } = {}) {
  const pages = { '/': 'index.html', '/facility': 'facility.html', '/district': 'district.html' };

  async function handle(req, res) {
    const url = new URL(req.url, 'http://x');
    const path = url.pathname.replace(/\/+$/, '') || '/';
    const auth = authenticate(db, req.headers.authorization);
    const m = (method, re) => req.method === method && re.exec(path);
    let p;

    if (req.method === 'GET' && pages[path]) return send(res, 200, readFileSync(join(PUBLIC, pages[path])), 'text/html; charset=utf-8');
    if (m('GET', /^\/healthz$/)) return send(res, 200, { ok: true });

    if (m('POST', /^\/api\/sync$/)) {
      allow(auth, 'device');
      const { newlyAlerted, ...out } = applySync(db, Number(auth.subject), await readJson(req));
      if (alertCopies && newlyAlerted.length) queueAlertCopies(db, newlyAlerted);
      log(`sync device=${auth.subject} ${JSON.stringify(out.accepted)}`);
      return send(res, 200, out);
    }

    if (m('GET', /^\/api\/facilities$/)) return send(res, 200, db.prepare('SELECT id, name FROM facilities WHERE pin_hash IS NOT NULL ORDER BY name').all());

    if (m('POST', /^\/api\/facility\/login$/)) {
      const { facilityId, pin } = await readJson(req);
      const key = `facility:${facilityId}`;
      const wait = guard.locked(key); if (wait) throw new HttpError(429, `Too many wrong PINs. Try again in ${Math.ceil(wait / 60)} minutes.`);
      const f = db.prepare('SELECT * FROM facilities WHERE id = ?').get(String(facilityId ?? ''));
      if (!f || !verifySecret(pin, f.pin_hash)) { guard.fail(key); throw new HttpError(401, 'Wrong facility or PIN'); }
      guard.ok(key); audit(db, key, 'login');
      return send(res, 200, { token: createSession(db, 'facility', f.id), facility: facilityOut(f) });
    }
    if (m('GET', /^\/api\/facility\/me$/)) {
      allow(auth, 'facility');
      return send(res, 200, { facility: facilityOut(db.prepare('SELECT * FROM facilities WHERE id = ?').get(auth.subject)), referrals: facilityReferrals(db, auth.subject) });
    }
    if ((p = m('POST', /^\/api\/facility\/referrals\/([0-9a-f-]{36})\/(arrived|treated)$/i))) {
      allow(auth, 'facility');
      const body = await readJson(req);
      return send(res, 200, confirmStep(db, auth.subject, p[1], p[2], body.treatment));
    }
    if (m('PUT', /^\/api\/facility\/readiness$/)) {
      allow(auth, 'facility');
      const b = await readJson(req);
      for (const k of ['hasMagnesiumSulfate', 'hasAntihypertensives', 'midwifeOnDuty']) if (typeof b[k] !== 'boolean') throw bad(k);
      db.prepare('UPDATE facilities SET mg=?, ahtn=?, midwife=?, updated_at=?, seq=? WHERE id=?')
        .run(b.hasMagnesiumSulfate ? 1 : 0, b.hasAntihypertensives ? 1 : 0, b.midwifeOnDuty ? 1 : 0, Date.now(), nextSeq(db), auth.subject);
      audit(db, `facility:${auth.subject}`, 'readiness', JSON.stringify(b));
      return send(res, 200, facilityOut(db.prepare('SELECT * FROM facilities WHERE id = ?').get(auth.subject)));
    }

    if (m('POST', /^\/api\/district\/login$/)) {
      const { username, password } = await readJson(req);
      const key = `district:${username}`;
      const wait = guard.locked(key); if (wait) throw new HttpError(429, `Too many wrong passwords. Try again in ${Math.ceil(wait / 60)} minutes.`);
      const u = db.prepare("SELECT * FROM users WHERE username = ? AND role = 'district'").get(String(username ?? ''));
      if (!u || !verifySecret(password, u.pass_hash)) { guard.fail(key); throw new HttpError(401, 'Wrong username or password'); }
      guard.ok(key); audit(db, key, 'login');
      return send(res, 200, { token: createSession(db, 'district', u.username) });
    }
    if (m('GET', /^\/api\/district\/summary$/)) { allow(auth, 'district'); return send(res, 200, districtSummary(db)); }
    if (m('GET', /^\/api\/export\/fhir$/)) {
      allow(auth, 'district');
      const since = Number(url.searchParams.get('since') ?? 0) || 0;
      audit(db, `district:${auth.subject}`, 'export.fhir', String(since));
      return send(res, 200, fhirBundle(db, since), 'application/fhir+json; charset=utf-8');
    }
    if (m('GET', /^\/api\/export\/research\.csv$/)) {
      allow(auth, 'district');
      audit(db, `district:${auth.subject}`, 'export.research');
      res.setHeader('Content-Disposition', 'attachment; filename="mamasignal-research.csv"');
      return send(res, 200, researchCsv(db, process.env.EXPORT_SALT ?? 'change-me'), 'text/csv; charset=utf-8');
    }
    throw new HttpError(404, 'Not found');
  }

  return createServer((req, res) => {
    handle(req, res).catch((e) => {
      const status = e instanceof HttpError ? e.status : 500;
      if (status === 500) log(`error ${req.method} ${req.url}: ${e.stack ?? e}`);
      send(res, status, { error: status === 500 ? 'Server error' : e.message });
    });
  });
}
