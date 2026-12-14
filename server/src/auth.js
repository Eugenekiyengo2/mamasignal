import { createHash, randomBytes, scryptSync, timingSafeEqual } from 'node:crypto';

export const newToken = () => randomBytes(32).toString('hex');
export const hashToken = (t) => createHash('sha256').update(String(t)).digest('hex');

export function hashSecret(secret) {
  const salt = randomBytes(16);
  const key = scryptSync(String(secret), salt, 32);
  return `scrypt$${salt.toString('hex')}$${key.toString('hex')}`;
}

export function verifySecret(secret, stored) {
  if (!stored) return false;
  const [kind, saltHex, keyHex] = stored.split('$');
  if (kind !== 'scrypt') return false;
  const key = scryptSync(String(secret), Buffer.from(saltHex, 'hex'), 32);
  const expected = Buffer.from(keyHex, 'hex');
  return key.length === expected.length && timingSafeEqual(key, expected);
}

/** Login lockout: 5 failures per key, then 5 minutes, doubling up to 1 hour (same rule as the phone). */
export class LoginGuard {
  constructor() { this.state = new Map(); }
  locked(key, now = Date.now()) {
    const s = this.state.get(key);
    return s && now < s.until ? Math.ceil((s.until - now) / 1000) : 0;
  }
  fail(key, now = Date.now()) {
    const s = this.state.get(key) ?? { failures: 0, until: 0 };
    s.failures += 1;
    if (s.failures >= 5) s.until = now + Math.min(5 * 60_000 * 2 ** Math.min(s.failures - 5, 4), 60 * 60_000);
    this.state.set(key, s);
  }
  ok(key) { this.state.delete(key); }
}

const SESSION_MS = 12 * 60 * 60 * 1000;

export function createSession(db, role, subject) {
  const token = newToken();
  db.prepare('DELETE FROM sessions WHERE expires_at < ?').run(Date.now());
  db.prepare('INSERT INTO sessions (token_hash, role, subject, expires_at) VALUES (?, ?, ?, ?)')
    .run(hashToken(token), role, String(subject), Date.now() + SESSION_MS);
  return token;
}

/** Returns { role, subject } for a valid bearer token: a device token or a facility/district session. */
export function authenticate(db, header) {
  const m = /^Bearer\s+([0-9a-f]{64})$/i.exec(header ?? '');
  if (!m) return null;
  const h = hashToken(m[1]);
  const dev = db.prepare('SELECT id FROM devices WHERE token_hash = ? AND revoked = 0').get(h);
  if (dev) return { role: 'device', subject: String(dev.id) };
  const s = db.prepare('SELECT role, subject FROM sessions WHERE token_hash = ? AND expires_at > ?').get(h, Date.now());
  return s ? { role: s.role, subject: s.subject } : null;
}
