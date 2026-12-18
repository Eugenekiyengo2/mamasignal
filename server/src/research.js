// De-identified dataset for the university partner: one row per pregnancy.
// No names, phone numbers, eCHIS IDs or calendar dates. Times are gestational weeks or days relative to registration.
// The row ID is a keyed hash of the record ID (EXPORT_SALT), so the same woman keeps the same ID across exports
// without revealing who she is. Keep EXPORT_SALT secret and the same for the whole study.
import { createHmac } from 'node:crypto';

const DAY = 86_400_000;
const FACTORS = ['PREVIOUS_PRE_ECLAMPSIA', 'CHRONIC_HYPERTENSION', 'DIABETES', 'KIDNEY_DISEASE', 'AUTOIMMUNE_DISEASE', 'MULTIPLE_PREGNANCY',
  'FIRST_PREGNANCY', 'TEENAGER', 'AGE_40_OR_OVER', 'FAMILY_HISTORY', 'OBESITY', 'LONG_PREGNANCY_INTERVAL'];
const OUTCOMES = ['LIVE_BIRTH_WELL', 'PRE_ECLAMPSIA_DIAGNOSED', 'ECLAMPSIA', 'STILLBIRTH', 'NEONATAL_DEATH', 'MATERNAL_DEATH', 'PREGNANCY_LOSS', 'MOVED_AWAY'];

export const RESEARCH_COLUMNS = [
  'study_id', 'age_band', 'parish', 'ga_at_registration', 'high_risk', ...FACTORS.map((f) => `rf_${f.toLowerCase()}`),
  'prevention_referred', 'aspirin', 'calcium', 'n_readings', 'n_bluetooth_readings', 'baseline_sys', 'baseline_dia', 'max_sys', 'max_dia',
  'ga_first_yellow', 'ga_first_red', 'max_protein', 'any_danger_sign', 'n_referrals', 'minutes_alert_to_treatment', 'escalated',
  'gravida', 'parity', 'bmi', 'muac_low', 'anaemic', 'n_past_problems', 'birth_plan_complete',
  'delivered', 'days_registration_to_delivery', 'n_postpartum_checks', 'max_postpartum_sys', ...OUTCOMES.map((o) => `out_${o.toLowerCase()}`),
];

const PROTEIN_RANK = { NEGATIVE: 0, TRACE: 1, ONE_PLUS: 2, TWO_PLUS: 3, THREE_PLUS: 4 };
const ageBand = (a) => (a < 18 ? '<18' : a < 20 ? '18-19' : a < 25 ? '20-24' : a < 30 ? '25-29' : a < 35 ? '30-34' : a < 40 ? '35-39' : '40+');
const cell = (v) => {
  if (v === null || v === undefined) return '';
  const s = String(v);
  return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
};

export function researchRows(db, salt) {
  const mothers = db.prepare('SELECT * FROM mothers ORDER BY registered_at').all();
  const readings = db.prepare('SELECT * FROM readings ORDER BY timestamp').all();
  const referrals = db.prepare('SELECT * FROM referrals').all();
  return mothers.map((m) => {
    const rs = readings.filter((r) => r.mother_uuid === m.uuid);
    const preg = rs.filter((r) => !r.postpartum);
    const pp = rs.filter((r) => r.postpartum);
    const base = preg.find((r) => (r.ga ?? 99) < 20) ?? preg[0];
    const refs = referrals.filter((r) => r.mother_uuid === m.uuid);
    const treated = refs.filter((r) => r.alert_sent_at && r.treated_at).map((r) => Math.round((r.treated_at - r.alert_sent_at) / 60_000));
    const factors = new Set((m.risk_factors ?? '').split(',').filter(Boolean));
    const outcomes = new Set((m.outcomes ?? '').split(',').filter(Boolean));
    let prof = {};
    try { prof = m.profile ? JSON.parse(m.profile) : {}; } catch { prof = {}; }
    const bmi = prof.heightCm && prof.weightKg ? Math.round(prof.weightKg / (prof.heightCm / 100) ** 2 * 10) / 10 : null;
    const maxProt = rs.reduce((x, r) => Math.max(x, PROTEIN_RANK[r.protein] ?? 0), 0);
    const row = {
      study_id: createHmac('sha256', salt).update(m.uuid).digest('hex').slice(0, 12),
      age_band: ageBand(m.age), parish: m.parish, ga_at_registration: m.ga_at_reg, high_risk: m.high_risk ? 1 : 0,
      ...Object.fromEntries(FACTORS.map((f) => [`rf_${f.toLowerCase()}`, factors.has(f) ? 1 : 0])),
      prevention_referred: m.prevention_referred ? 1 : 0, aspirin: m.aspirin ? 1 : 0, calcium: m.calcium ? 1 : 0,
      n_readings: preg.length, n_bluetooth_readings: preg.filter((r) => r.source === 'BLUETOOTH').length,
      baseline_sys: base?.sys, baseline_dia: base?.dia,
      max_sys: preg.length ? Math.max(...preg.map((r) => r.sys)) : null, max_dia: preg.length ? Math.max(...preg.map((r) => r.dia)) : null,
      ga_first_yellow: preg.find((r) => r.level !== 'GREEN')?.ga, ga_first_red: preg.find((r) => r.level === 'RED')?.ga,
      max_protein: Object.keys(PROTEIN_RANK)[maxProt], any_danger_sign: rs.some((r) => r.symptoms) ? 1 : 0,
      n_referrals: refs.length, minutes_alert_to_treatment: treated.length ? Math.min(...treated) : null,
      escalated: refs.some((r) => r.escalated_at) ? 1 : 0,
      gravida: prof.gravida ?? null, parity: prof.parity ?? null, bmi,
      muac_low: prof.muacMm != null ? (prof.muacMm < 230 ? 1 : 0) : null,
      anaemic: prof.hbGdl != null ? (prof.hbGdl < 11 ? 1 : 0) : null,
      n_past_problems: Array.isArray(prof.pastProblems) ? prof.pastProblems.length : null,
      birth_plan_complete: prof.plannedFacilityId && prof.transport && prof.savings ? 1 : 0,
      delivered: m.delivered_at ? 1 : 0,
      days_registration_to_delivery: m.delivered_at ? Math.round((m.delivered_at - m.registered_at) / DAY) : null,
      n_postpartum_checks: pp.length, max_postpartum_sys: pp.length ? Math.max(...pp.map((r) => r.sys)) : null,
      ...Object.fromEntries(OUTCOMES.map((o) => [`out_${o.toLowerCase()}`, m.outcome_recorded_at ? (outcomes.has(o) ? 1 : 0) : null])),
    };
    return row;
  });
}

export function researchCsv(db, salt) {
  const rows = researchRows(db, salt);
  return [RESEARCH_COLUMNS.join(','), ...rows.map((r) => RESEARCH_COLUMNS.map((c) => cell(r[c])).join(','))].join('\n') + '\n';
}
