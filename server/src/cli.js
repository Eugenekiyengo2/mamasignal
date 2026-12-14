// Admin commands. Usage: node src/cli.js <command> [--key value ...]
//   add-device    --vht VHT-0412 --name "Joyce N." [--parish Kituntu] [--phone 07..] [--supervisor 07..]   prints the phone's token
//   revoke-device --vht VHT-0412
//   add-facility  --id f1 --name "Hillside HC III" --phone 0700000001 --km 6 --pin 4821
//   add-district-user --username dho --password "a long passphrase"
//   demo          creates sample facilities, a district login and one device, and prints them
import { backupDb, openDb } from './db.js';
import { hashSecret, hashToken, newToken } from './auth.js';
import { researchCsv } from './research.js';

const [cmd, ...rest] = process.argv.slice(2);
const a = {};
for (let i = 0; i < rest.length; i += 2) a[rest[i].replace(/^--/, '')] = rest[i + 1];
const db = openDb(process.env.DB_PATH ?? 'mamasignal.db');
const need = (...ks) => ks.forEach((k) => { if (!a[k]) { console.error(`Missing --${k}`); process.exit(1); } });

function addDevice(vht, name, parish, phone, supervisor) {
  const token = newToken();
  db.prepare('INSERT INTO devices (vht_id, vht_name, parish, vht_phone, supervisor_phone, token_hash, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)')
    .run(vht, name, parish ?? null, phone ?? null, supervisor ?? null, hashToken(token), Date.now());
  return token;
}
function addFacility(id, name, phone, km, pin) {
  db.prepare(`INSERT INTO facilities (id, name, phone, distance_km, mg, ahtn, midwife, pin_hash, updated_at, seq) VALUES (?, ?, ?, ?, 1, 1, 1, ?, ?, 1)
    ON CONFLICT(id) DO UPDATE SET name=excluded.name, phone=excluded.phone, distance_km=excluded.distance_km, pin_hash=excluded.pin_hash`)
    .run(id, name, phone, Number(km ?? 0), pin ? hashSecret(pin) : null, Date.now());
}

switch (cmd) {
  case 'add-device': need('vht', 'name'); console.log(`Device token for ${a.vht}: ${addDevice(a.vht, a.name, a.parish, a.phone, a.supervisor)}`); break;
  case 'research-export': process.stdout.write(researchCsv(db, process.env.EXPORT_SALT ?? 'change-me')); break;
  case 'outbox': console.table(db.prepare('SELECT id, recipient, purpose, status, attempts, error FROM sms_outbox ORDER BY id DESC LIMIT 20').all()); break;
  case 'revoke-device': need('vht'); console.log(db.prepare('UPDATE devices SET revoked = 1 WHERE vht_id = ?').run(a.vht).changes, 'device(s) revoked'); break;
  case 'add-facility': need('id', 'name', 'phone'); addFacility(a.id, a.name, a.phone, a.km, a.pin); console.log(`Facility ${a.id} saved`); break;
  case 'add-district-user':
    need('username', 'password');
    if (a.password.length < 12) { console.error('Use a password of at least 12 characters'); process.exit(1); }
    db.prepare("INSERT INTO users (username, pass_hash, role, created_at) VALUES (?, ?, 'district', ?)").run(a.username, hashSecret(a.password), Date.now());
    console.log(`District user ${a.username} created`); break;
  case 'demo': {
    const fac = [['f1', 'Hillside Health Centre III (sample)', '0700000001', 6, '1111'], ['f2', 'Lakeview Health Centre IV (sample)', '0700000002', 14, '2222'],
      ['f3', 'Ridge Health Centre II (sample)', '0700000003', 3, '3333'], ['f4', 'District Referral Hospital (sample)', '0700000004', 38, '4444']];
    fac.forEach((f) => addFacility(...f));
    db.prepare("UPDATE facilities SET mg = 0, ahtn = 0 WHERE id = 'f3'").run();
    if (!db.prepare("SELECT 1 FROM users WHERE username = 'district-demo'").get())
      db.prepare("INSERT INTO users (username, pass_hash, role, created_at) VALUES ('district-demo', ?, 'district', ?)").run(hashSecret('demo-password-123'), Date.now());
    const token = addDevice('VHT-0412', 'Joyce (sample)', 'Kituntu', '0700000010', '0700000020');
    console.log('Demo data created (sample only, not for real use):');
    fac.forEach(([id, name, , , pin]) => console.log(`  facility ${id} "${name}" PIN ${pin}`));
    console.log('  district login: district-demo / demo-password-123');
    console.log(`  phone device token: ${token}`);
    break;
  }
  case 'backup': {
    const dir = a.dir ?? process.env.BACKUP_DIR;
    if (!dir) { console.error('Give --dir or set BACKUP_DIR'); process.exit(1); }
    console.log(backupDb(db, dir, { keep: 365 }) ?? 'Today\'s backup already exists');
    break;
  }
  default: console.log('Commands: add-device, revoke-device, add-facility, add-district-user, research-export, outbox, backup, demo');
}
