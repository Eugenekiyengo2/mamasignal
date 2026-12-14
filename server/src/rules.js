// Visit schedule, mirrored from core/Screening.kt (Schedule.nextDue). Keep the two in step.
export const DAY = 24 * 60 * 60 * 1000;
export const POSTPARTUM_DAYS = [3, 7, 14, 28, 42];

export function nextDue({ last, highRisk, deliveredAt, postpartumTimes, now }) {
  if (deliveredAt) {
    const done = postpartumTimes.map((t) => Math.trunc((t - deliveredAt) / DAY));
    const next = POSTPARTUM_DAYS.find((d) => !done.some((x) => Math.abs(x - d) <= 1));
    return next === undefined ? null : deliveredAt + next * DAY;
  }
  if (!last) return now;
  const days = last.level !== 'GREEN' ? 7 : highRisk && (last.ga ?? 0) >= 20 ? 14 : 28;
  return last.timestamp + days * DAY;
}

export const isOverdue = (due, now) => due != null && now - due > DAY;

export function median(xs) {
  if (!xs.length) return null;
  const s = [...xs].sort((a, b) => a - b);
  const m = Math.floor(s.length / 2);
  return s.length % 2 ? s[m] : (s[m - 1] + s[m]) / 2;
}
