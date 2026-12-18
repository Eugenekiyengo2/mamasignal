import { DatabaseSync } from 'node:sqlite';
import { existsSync, mkdirSync, readdirSync, rmSync } from 'node:fs';
import { join } from 'node:path';

const SCHEMA = `
PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;
CREATE TABLE IF NOT EXISTS seq (n INTEGER NOT NULL);
INSERT INTO seq (n) SELECT 0 WHERE NOT EXISTS (SELECT 1 FROM seq);

CREATE TABLE IF NOT EXISTS devices (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  vht_id TEXT NOT NULL, vht_name TEXT NOT NULL, parish TEXT,
  token_hash TEXT NOT NULL UNIQUE, created_at INTEGER NOT NULL, revoked INTEGER NOT NULL DEFAULT 0,
  last_sync_at INTEGER, supervisor_phone TEXT, vht_phone TEXT
);
CREATE TABLE IF NOT EXISTS facilities (
  id TEXT PRIMARY KEY, name TEXT NOT NULL, phone TEXT NOT NULL, distance_km REAL NOT NULL DEFAULT 0,
  mg INTEGER NOT NULL DEFAULT 0, ahtn INTEGER NOT NULL DEFAULT 0, midwife INTEGER NOT NULL DEFAULT 0,
  pin_hash TEXT, updated_at INTEGER NOT NULL, seq INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS users (
  id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL UNIQUE, pass_hash TEXT NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('district')), created_at INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS sessions (
  token_hash TEXT PRIMARY KEY, role TEXT NOT NULL, subject TEXT NOT NULL, expires_at INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS mothers (
  uuid TEXT PRIMARY KEY, device_id INTEGER NOT NULL REFERENCES devices(id),
  name TEXT NOT NULL, age INTEGER NOT NULL, parish TEXT NOT NULL, phone TEXT,
  ga_at_reg INTEGER NOT NULL, registered_at INTEGER NOT NULL, risk_factors TEXT NOT NULL, high_risk INTEGER NOT NULL,
  delivered_at INTEGER, prevention_referred INTEGER NOT NULL DEFAULT 0, aspirin INTEGER NOT NULL DEFAULT 0, calcium INTEGER NOT NULL DEFAULT 0,
  echis_id TEXT, outcomes TEXT, outcome_recorded_at INTEGER,
  first_name TEXT, surname TEXT, id_type TEXT, id_number TEXT, dob TEXT, profile TEXT, consent_at INTEGER,
  updated_at INTEGER NOT NULL, seq INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS readings (
  uuid TEXT PRIMARY KEY, mother_uuid TEXT NOT NULL REFERENCES mothers(uuid), device_id INTEGER NOT NULL,
  timestamp INTEGER NOT NULL, ga INTEGER, sys INTEGER NOT NULL, dia INTEGER NOT NULL, protein TEXT NOT NULL,
  symptoms TEXT NOT NULL, postpartum INTEGER NOT NULL, source TEXT NOT NULL, level TEXT NOT NULL, reasons TEXT NOT NULL,
  updated_at INTEGER NOT NULL, seq INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS readings_mother ON readings(mother_uuid);
CREATE TABLE IF NOT EXISTS referrals (
  uuid TEXT PRIMARY KEY, mother_uuid TEXT NOT NULL REFERENCES mothers(uuid), reading_uuid TEXT NOT NULL,
  device_id INTEGER NOT NULL, facility_id TEXT REFERENCES facilities(id), created_at INTEGER NOT NULL,
  alert_sent_at INTEGER, transport_at INTEGER, arrived_at INTEGER, treated_at INTEGER, escalated_at INTEGER,
  treatment TEXT, status TEXT NOT NULL, confirmed_by TEXT, updated_at INTEGER NOT NULL, seq INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS referrals_facility ON referrals(facility_id);
CREATE TABLE IF NOT EXISTS sms_outbox (
  id INTEGER PRIMARY KEY AUTOINCREMENT, recipient TEXT NOT NULL, body TEXT NOT NULL, purpose TEXT NOT NULL, ref TEXT,
  created_at INTEGER NOT NULL, sent_at INTEGER, status TEXT NOT NULL DEFAULT 'QUEUED', attempts INTEGER NOT NULL DEFAULT 0, error TEXT
);
CREATE UNIQUE INDEX IF NOT EXISTS sms_once ON sms_outbox(purpose, ref, recipient);
CREATE TABLE IF NOT EXISTS audit (
  id INTEGER PRIMARY KEY AUTOINCREMENT, at INTEGER NOT NULL, actor TEXT NOT NULL, action TEXT NOT NULL, detail TEXT
);
`;

// Columns added after build 0.2. Databases created by 0.2 get them here.
const ADDED_COLUMNS = [
  ['devices', 'supervisor_phone', 'TEXT'], ['devices', 'vht_phone', 'TEXT'],
  ['mothers', 'echis_id', 'TEXT'], ['mothers', 'outcomes', 'TEXT'], ['mothers', 'outcome_recorded_at', 'INTEGER'],
  // build 0.4
  ['mothers', 'first_name', 'TEXT'], ['mothers', 'surname', 'TEXT'], ['mothers', 'id_type', 'TEXT'], ['mothers', 'id_number', 'TEXT'],
  // build 0.6
  ['mothers', 'dob', 'TEXT'],
  // build 0.7
  ['mothers', 'profile', 'TEXT'], ['mothers', 'consent_at', 'INTEGER'], ['readings', 'weight_kg', 'REAL'],
];

function migrate(db) {
  for (const [table, col, type] of ADDED_COLUMNS) {
    const cols = db.prepare(`PRAGMA table_info(${table})`).all().map((c) => c.name);
    if (!cols.includes(col)) db.exec(`ALTER TABLE ${table} ADD COLUMN ${col} ${type}`);
  }
}

export function openDb(path = ':memory:') {
  const db = new DatabaseSync(path);
  // Create any missing tables, then add the columns that older databases lack.
  db.exec(SCHEMA);
  migrate(db);
  return db;
}

export function nextSeq(db) {
  return db.prepare('UPDATE seq SET n = n + 1 RETURNING n').get().n;
}

export function audit(db, actor, action, detail) {
  db.prepare('INSERT INTO audit (at, actor, action, detail) VALUES (?, ?, ?, ?)').run(Date.now(), actor, action, detail ?? null);
}

/** Runs fn inside a transaction. */
export function tx(db, fn) {
  db.exec('BEGIN');
  try { const r = fn(); db.exec('COMMIT'); return r; } catch (e) { db.exec('ROLLBACK'); throw e; }
}

export function referralStatus(r) {
  if (r.treated_at) return 'TREATED';
  if (r.arrived_at) return 'ARRIVED';
  if (r.escalated_at) return 'ESCALATED';
  if (r.alert_sent_at) return 'ALERTED';
  return 'CREATED';
}

/**
 * Writes a consistent copy of the database to BACKUP_DIR once a day (mamasignal-YYYY-MM-DD.db) and keeps the
 * newest [keep] copies. Safe while the server is running. Returns the file written, or null if today's exists.
 */
export function backupDb(db, dir, { keep = 14, now = Date.now() } = {}) {
  mkdirSync(dir, { recursive: true });
  const day = new Date(now).toISOString().slice(0, 10);
  const file = join(dir, `mamasignal-${day}.db`);
  if (existsSync(file)) return null;
  db.exec(`VACUUM INTO '${file.replace(/'/g, "''")}'`);
  const old = readdirSync(dir).filter((f) => /^mamasignal-\d{4}-\d{2}-\d{2}\.db$/.test(f)).sort().reverse().slice(keep);
  for (const f of old) rmSync(join(dir, f));
  return file;
}
