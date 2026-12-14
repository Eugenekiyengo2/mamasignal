import { backupDb, openDb } from './db.js';
import { createApp } from './app.js';
import { createSender, flushOutbox, runEscalations } from './sms.js';

const env = process.env;
const port = Number(env.PORT ?? 8080);
const db = openDb(env.DB_PATH ?? 'mamasignal.db');
const log = (m) => console.log(new Date().toISOString(), m);
const sender = createSender(env);
const escalateAfter = Number(env.ESCALATE_AFTER_MINUTES ?? 180);

if (!env.EXPORT_SALT) log('warning: EXPORT_SALT is not set; set a long random secret before exporting research data');

createApp(db, { log, alertCopies: env.ALERT_COPIES !== '0' })
  .listen(port, () => log(`MamaSignal server on http://localhost:${port} (facility app: /facility, district dashboard: /district), SMS: ${sender.name}`));

// Escalate unconfirmed referrals every minute; send queued SMS every 30 seconds.
setInterval(() => {
  try {
    const n = runEscalations(db, { afterMinutes: escalateAfter, districtPhone: env.DISTRICT_ONCALL_PHONE ?? null });
    if (n) log(`escalated ${n} referral(s)`);
  } catch (e) { log(`escalation error: ${e.stack ?? e}`); }
}, 60_000);
setInterval(() => { flushOutbox(db, sender).catch((e) => log(`sms error: ${e.stack ?? e}`)); }, 30_000);

// Daily backup copy, kept 14 days, when BACKUP_DIR is set (put it on the same persistent disk as the database).
if (env.BACKUP_DIR) {
  const backup = () => {
    try { const f = backupDb(db, env.BACKUP_DIR); if (f) log(`backup written: ${f}`); } catch (e) { log(`backup error: ${e.stack ?? e}`); }
  };
  backup();
  setInterval(backup, 60 * 60_000);
}
