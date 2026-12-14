// Server-side SMS: a backup copy of red alerts to facilities, and automatic escalation when nobody confirms arrival.
// Messages go into sms_outbox first, so nothing is lost if the gateway is down; flushOutbox retries up to 5 times.
//
// Providers (env SMS_PROVIDER):
//   log            default: messages are only recorded in sms_outbox (for testing and for sites without a gateway)
//   africastalking needs AT_USERNAME and AT_API_KEY; optional AT_SENDER_ID; AT_SANDBOX=1 for the sandbox.
//                  Check the request format against Africa's Talking's current documentation before going live.
import { audit, nextSeq, referralStatus } from './db.js';

export function createSender(env = process.env, fetchImpl = globalThis.fetch) {
  const provider = env.SMS_PROVIDER ?? 'log';
  if (provider === 'log') return { name: 'log', send: async () => ({ ok: true, id: 'logged' }) };
  if (provider === 'africastalking') {
    const host = env.AT_SANDBOX === '1' ? 'https://api.sandbox.africastalking.com' : 'https://api.africastalking.com';
    if (!env.AT_USERNAME || !env.AT_API_KEY) throw new Error('AT_USERNAME and AT_API_KEY are required for africastalking');
    return {
      name: 'africastalking',
      async send(to, message) {
        const form = new URLSearchParams({ username: env.AT_USERNAME, to: toInternational(to), message });
        if (env.AT_SENDER_ID) form.set('from', env.AT_SENDER_ID);
        const res = await fetchImpl(`${host}/version1/messaging`, {
          method: 'POST',
          headers: { apiKey: env.AT_API_KEY, Accept: 'application/json', 'Content-Type': 'application/x-www-form-urlencoded' },
          body: form.toString(),
        });
        const text = await res.text();
        if (!res.ok) return { ok: false, error: `HTTP ${res.status}: ${text.slice(0, 200)}` };
        const status = safeJson(text)?.SMSMessageData?.Recipients?.[0]?.status;
        return status && status !== 'Success' ? { ok: false, error: `Gateway status ${status}` } : { ok: true, id: status ?? 'sent' };
      },
    };
  }
  throw new Error(`Unknown SMS_PROVIDER ${provider}`);
}

const safeJson = (t) => { try { return JSON.parse(t); } catch { return null; } };

/** Ugandan numbers: 07XXXXXXXX becomes +2567XXXXXXXX. Numbers already in +format are kept. */
export function toInternational(phone, countryCode = '256') {
  const p = String(phone).replace(/[\s-]/g, '');
  if (p.startsWith('+')) return p;
  if (p.startsWith(countryCode)) return `+${p}`;
  if (p.startsWith('0')) return `+${countryCode}${p.slice(1)}`;
  return p;
}

/** Queues a message once per (purpose, ref, recipient). Returns true if newly queued. */
export function queueSms(db, recipient, body, purpose, ref, now = Date.now()) {
  if (!recipient) return false;
  const r = db.prepare('INSERT OR IGNORE INTO sms_outbox (recipient, body, purpose, ref, created_at) VALUES (?, ?, ?, ?, ?)')
    .run(String(recipient), body, purpose, ref ?? null, now);
  return r.changes > 0;
}

export async function flushOutbox(db, sender, now = Date.now()) {
  const due = db.prepare("SELECT * FROM sms_outbox WHERE status IN ('QUEUED', 'RETRY') AND attempts < 5 ORDER BY id LIMIT 50").all();
  let sent = 0;
  for (const m of due) {
    let result;
    try { result = await sender.send(m.recipient, m.body); } catch (e) { result = { ok: false, error: String(e.message ?? e) }; }
    if (result.ok) {
      db.prepare("UPDATE sms_outbox SET status = ?, sent_at = ?, attempts = attempts + 1, error = NULL WHERE id = ?")
        .run(sender.name === 'log' ? 'LOGGED' : 'SENT', now, m.id);
      sent++;
    } else {
      db.prepare("UPDATE sms_outbox SET status = CASE WHEN attempts + 1 >= 5 THEN 'FAILED' ELSE 'RETRY' END, attempts = attempts + 1, error = ? WHERE id = ?")
        .run(result.error ?? 'unknown', m.id);
    }
  }
  return sent;
}

/** Called after each sync: a server copy of every newly sent red alert goes to the facility. */
export function queueAlertCopies(db, referralUuids, now = Date.now()) {
  for (const uuid of referralUuids) {
    const r = db.prepare(`SELECT r.uuid, r.alert_sent_at, f.phone AS fphone, f.name AS fname, m.name, m.age, rd.sys, rd.dia, rd.protein, rd.ga, rd.postpartum, d.vht_name, d.vht_phone
      FROM referrals r JOIN facilities f ON f.id = r.facility_id JOIN mothers m ON m.uuid = r.mother_uuid
      LEFT JOIN readings rd ON rd.uuid = r.reading_uuid JOIN devices d ON d.id = r.device_id WHERE r.uuid = ?`).get(uuid);
    if (!r || !r.alert_sent_at) continue;
    const stage = r.postpartum ? 'after birth' : r.ga ? `${r.ga} wk` : 'pregnant';
    const body = `MAMASIGNAL RED (server copy): ${firstNameInitial(r.name)}, ${r.age}, ${stage}, BP ${r.sys}/${r.dia}, protein ${PROTEIN[r.protein] ?? r.protein}. ` +
      `Confirm arrival in the MamaSignal facility app. VHT ${r.vht_name}${r.vht_phone ? ' ' + r.vht_phone : ''}`;
    queueSms(db, r.fphone, body, 'alert-copy', r.uuid, now);
  }
}

/**
 * Escalates referrals whose arrival nobody has confirmed within `afterMinutes` of the alert:
 * texts the health worker's supervisor and the district on-call number, and marks the referral escalated.
 */
export function runEscalations(db, { afterMinutes = 180, districtPhone = null, now = Date.now() } = {}) {
  const cutoff = now - afterMinutes * 60_000;
  const rows = db.prepare(`SELECT r.*, m.name, f.name AS fname, f.phone AS fphone, d.supervisor_phone, d.vht_name, d.vht_phone
    FROM referrals r JOIN mothers m ON m.uuid = r.mother_uuid JOIN devices d ON d.id = r.device_id LEFT JOIN facilities f ON f.id = r.facility_id
    WHERE r.alert_sent_at IS NOT NULL AND r.alert_sent_at <= ? AND r.arrived_at IS NULL AND r.treated_at IS NULL AND r.escalated_at IS NULL`).all(cutoff);
  for (const r of rows) {
    const hours = Math.round((now - r.alert_sent_at) / 3_600_000 * 10) / 10;
    const body = `MAMASIGNAL ESCALATION: no arrival confirmed ${hours} h after red alert for ${r.name} to ${r.fname ?? 'facility'} (${r.fphone ?? 'no phone'}). ` +
      `Call VHT ${r.vht_name}${r.vht_phone ? ' ' + r.vht_phone : ''} and the facility now.`;
    queueSms(db, r.supervisor_phone, body, 'escalation', r.uuid, now);
    queueSms(db, districtPhone, body, 'escalation', r.uuid, now);
    const next = { ...r, escalated_at: now };
    db.prepare('UPDATE referrals SET escalated_at = ?, status = ?, updated_at = ?, seq = ? WHERE uuid = ?')
      .run(now, referralStatus(next), now, nextSeq(db), r.uuid);
    audit(db, 'server', 'referral.escalated', r.uuid);
  }
  return rows.length;
}

const PROTEIN = { NEGATIVE: 'Negative', TRACE: 'Trace', ONE_PLUS: '1+', TWO_PLUS: '2+', THREE_PLUS: '3+' };
function firstNameInitial(name) {
  const [first, second] = String(name).trim().split(/\s+/);
  return second ? `${first} ${second[0]}.` : first;
}
