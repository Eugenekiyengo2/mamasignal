// FHIR R4 export so eCHIS, DHIS2 or another national system can import MamaSignal data.
// Blood pressure uses the standard vital-signs panel (LOINC 85354-9, components 8480-6 and 8462-4).
const SYS = 'urn:mamasignal';
// Placeholder until the Ministry confirms the identifier system eCHIS uses for clients.
const ECHIS_SYSTEM = process.env.ECHIS_ID_SYSTEM ?? 'urn:ug:echis:client';
// Identity documents. The system URIs are placeholders until the Ministry and NIRA confirm the ones eCHIS uses.
const ID_SYSTEM = {
  NATIONAL_ID: process.env.NIN_ID_SYSTEM ?? 'urn:ug:nira:nin',
  PASSPORT: process.env.PASSPORT_ID_SYSTEM ?? 'urn:ug:passport',
  REFUGEE: process.env.REFUGEE_ID_SYSTEM ?? 'urn:ug:opm:refugee',
};
// HL7 v2 table 0203 identifier types: NI national identifier, PPN passport number; refugee numbers have no code.
const ID_TYPE = {
  NATIONAL_ID: { coding: [{ system: 'http://terminology.hl7.org/CodeSystem/v2-0203', code: 'NI', display: 'National unique individual identifier' }], text: 'National ID (NIN)' },
  PASSPORT: { coding: [{ system: 'http://terminology.hl7.org/CodeSystem/v2-0203', code: 'PPN', display: 'Passport number' }], text: 'Passport' },
  REFUGEE: { text: 'Refugee ID' },
};
const OUTCOME_TEXT = { LIVE_BIRTH_WELL: 'Live birth, mother and baby well', PRE_ECLAMPSIA_DIAGNOSED: 'Pre-eclampsia diagnosed', ECLAMPSIA: 'Eclampsia', STILLBIRTH: 'Stillbirth', NEONATAL_DEATH: 'Newborn death', MATERNAL_DEATH: 'Maternal death', PREGNANCY_LOSS: 'Miscarriage or other pregnancy loss', MOVED_AWAY: 'Moved away or lost to follow-up' };
const PROTEIN_TEXT = { NEGATIVE: 'Negative', TRACE: 'Trace', ONE_PLUS: '1+', TWO_PLUS: '2+', THREE_PLUS: '3+' };
const iso = (ms) => new Date(ms).toISOString();

export function fhirBundle(db, since = 0) {
  const mothers = db.prepare('SELECT * FROM mothers WHERE seq > ?').all(since);
  const readings = db.prepare('SELECT * FROM readings WHERE seq > ?').all(since);
  const referrals = db.prepare('SELECT * FROM referrals WHERE seq > ?').all(since);
  const entry = [];
  const ref = (type, id) => `${SYS}:${type}/${id}`;
  const add = (resource) => entry.push({ fullUrl: ref(resource.resourceType, resource.id), resource });

  for (const m of mothers) {
    let p = {};
    try { p = m.profile ? JSON.parse(m.profile) : {}; } catch { p = {}; }
    add({
      resourceType: 'Patient', id: m.uuid,
      identifier: [{ system: `${SYS}/mother`, value: m.uuid }, ...(m.echis_id ? [{ system: ECHIS_SYSTEM, value: m.echis_id }] : []),
        ...(m.id_number && ID_SYSTEM[m.id_type] ? [{ use: 'official', type: ID_TYPE[m.id_type], system: ID_SYSTEM[m.id_type], value: m.id_number }] : [])],
      name: [{ text: m.name, ...(m.first_name ? { given: [m.first_name] } : {}), ...(m.surname ? { family: m.surname } : {}) }], gender: 'female', ...(m.dob ? { birthDate: m.dob } : {}),
      address: [{
        text: [m.parish, p.landmark].filter(Boolean).join(' · '),
        ...(p.latitude != null && p.longitude != null ? { extension: [{ url: 'http://hl7.org/fhir/StructureDefinition/geolocation',
          extension: [{ url: 'latitude', valueDecimal: p.latitude }, { url: 'longitude', valueDecimal: p.longitude }] }] } : {}),
      }],
      ...(p.kinName || p.kinPhone ? { contact: [{
        relationship: [{ coding: [{ system: 'http://terminology.hl7.org/CodeSystem/v2-0131', code: 'N', display: 'Next-of-Kin' }],
          text: (p.kinRelationship ?? 'OTHER').toLowerCase().replace(/_/g, ' ') }],
        ...(p.kinName ? { name: { text: p.kinName } } : {}),
        ...(p.kinPhone ? { telecom: [{ system: 'phone', value: p.kinPhone }] } : {}),
      }] } : {}),
      ...(p.language ? { communication: [{ language: { coding: [{ system: 'urn:ietf:bcp:47', code: p.language }] }, preferred: true }] } : {}),
      telecom: m.phone ? [{ system: 'phone', value: m.phone }] : undefined,
      extension: [{ url: `${SYS}/fhir/high-risk-pre-eclampsia`, valueBoolean: !!m.high_risk }],
    });
  }
  // Profile measurements and history as Observations (LOINC), so eCHIS gets them in a standard form.
  const LOINC = 'http://loinc.org';
  const UCUM = 'http://unitsofmeasure.org';
  for (const m of mothers) {
    let p = {};
    try { p = m.profile ? JSON.parse(m.profile) : {}; } catch { p = {}; }
    const obs = (key, code, display, value) => add({
      resourceType: 'Observation', id: `${m.uuid}-${key}`, status: 'final',
      code: { coding: code ? [{ system: LOINC, code, display }] : undefined, text: display },
      subject: { reference: ref('Patient', m.uuid) }, effectiveDateTime: iso(m.updated_at ?? m.registered_at), ...value,
    });
    const qty = (v, unit, ucum) => ({ valueQuantity: { value: v, unit, system: UCUM, code: ucum } });
    if (p.heightCm != null) obs('height', '8302-2', 'Body height', qty(p.heightCm, 'cm', 'cm'));
    if (p.weightKg != null) obs('weight', '29463-7', 'Body weight', qty(p.weightKg, 'kg', 'kg'));
    if (p.heightCm != null && p.weightKg != null) obs('bmi', '39156-5', 'Body mass index', qty(Math.round(p.weightKg / (p.heightCm / 100) ** 2 * 10) / 10, 'kg/m2', 'kg/m2'));
    if (p.muacMm != null) obs('muac', null, 'Mid-upper arm circumference', qty(p.muacMm / 10, 'cm', 'cm'));
    if (p.hbGdl != null) obs('hb', '718-7', 'Hemoglobin [Mass/volume] in Blood', qty(p.hbGdl, 'g/dL', 'g/dL'));
    if (p.gravida != null) obs('gravida', '11996-6', '[#] Pregnancies', { valueInteger: p.gravida });
    if (p.parity != null) obs('parity', '11977-6', '[#] Parturitions', { valueInteger: p.parity });
    if (p.lmp != null) obs('lmp', '8665-2', 'Last menstrual period start date', { valueDateTime: new Date(p.lmp).toISOString().slice(0, 10) });
    if (p.lmp != null) obs('edd', '11778-8', 'Delivery date Estimated', { valueDateTime: new Date(p.lmp + 280 * 86_400_000).toISOString().slice(0, 10) });
    if (p.bloodGroup) obs('blood-group', '882-1', 'ABO and Rh group [Type] in Blood', { valueString: p.bloodGroup.replace('_POS', '+').replace('_NEG', '-') });
  }
  for (const m of mothers.filter((x) => x.outcomes)) {
    add({
      resourceType: 'Observation', id: `${m.uuid}-outcome`, status: 'final',
      code: { text: 'Pregnancy outcome' }, subject: { reference: ref('Patient', m.uuid) },
      effectiveDateTime: m.outcome_recorded_at ? iso(m.outcome_recorded_at) : undefined,
      valueString: m.outcomes.split(',').map((o) => OUTCOME_TEXT[o] ?? o).join('; '),
    });
  }
  for (const r of readings) {
    const subject = { reference: ref('Patient', r.mother_uuid) };
    add({
      resourceType: 'Observation', id: r.uuid, status: r.source === 'BLUETOOTH' ? 'final' : 'preliminary',
      category: [{ coding: [{ system: 'http://terminology.hl7.org/CodeSystem/observation-category', code: 'vital-signs' }] }],
      code: { coding: [{ system: 'http://loinc.org', code: '85354-9', display: 'Blood pressure panel with all children optional' }] },
      subject, effectiveDateTime: iso(r.timestamp),
      component: [
        { code: { coding: [{ system: 'http://loinc.org', code: '8480-6', display: 'Systolic blood pressure' }] }, valueQuantity: { value: r.sys, unit: 'mmHg', system: 'http://unitsofmeasure.org', code: 'mm[Hg]' } },
        { code: { coding: [{ system: 'http://loinc.org', code: '8462-4', display: 'Diastolic blood pressure' }] }, valueQuantity: { value: r.dia, unit: 'mmHg', system: 'http://unitsofmeasure.org', code: 'mm[Hg]' } },
      ],
      note: r.source === 'BLUETOOTH' ? undefined : [{ text: 'Entered by hand, not from a connected cuff' }],
    });
    add({
      resourceType: 'Observation', id: `${r.uuid}-protein`, status: 'final',
      code: { text: 'Urine protein by test strip' }, subject, effectiveDateTime: iso(r.timestamp),
      valueString: PROTEIN_TEXT[r.protein] ?? r.protein,
    });
    add({
      resourceType: 'RiskAssessment', id: `${r.uuid}-risk`, status: 'final', subject, occurrenceDateTime: iso(r.timestamp),
      basis: [{ reference: ref('Observation', r.uuid) }],
      prediction: [{ outcome: { text: 'Pre-eclampsia warning level' }, qualitativeRisk: { text: r.level } }],
      note: r.reasons ? [{ text: r.reasons }] : undefined,
    });
  }
  for (const f of referrals) {
    add({
      resourceType: 'ServiceRequest', id: f.uuid, intent: 'order', priority: 'stat',
      status: f.treated_at ? 'completed' : 'active',
      code: { text: 'Urgent referral for suspected severe pre-eclampsia' },
      subject: { reference: ref('Patient', f.mother_uuid) }, authoredOn: iso(f.created_at),
      performer: f.facility_id ? [{ identifier: { system: `${SYS}/facility`, value: f.facility_id } }] : undefined,
      note: f.treatment ? [{ text: `Treatment: ${f.treatment}` }] : undefined,
    });
  }
  return { resourceType: 'Bundle', type: 'collection', timestamp: new Date().toISOString(), entry };
}
