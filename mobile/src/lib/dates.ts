/** Dates au format ISO "AAAA-MM-JJ", dans le fuseau de l'appareil. */

function pad(value: number) {
  return String(value).padStart(2, '0');
}

export function toIsoDate(date: Date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function todayIso() {
  return toIsoDate(new Date());
}

/** Passe par midi : un changement d'heure ne peut pas faire sauter ou répéter un jour. */
export function parseIsoDate(iso: string) {
  const [year, month, day] = iso.split('-').map(Number);
  return new Date(year, month - 1, day, 12);
}

export function addDays(iso: string, days: number) {
  const date = parseIsoDate(iso);
  date.setDate(date.getDate() + days);
  return toIsoDate(date);
}

export function isValidIsoDate(iso: string) {
  return /^\d{4}-\d{2}-\d{2}$/.test(iso) && toIsoDate(parseIsoDate(iso)) === iso;
}

export function isValidTime(time: string) {
  return /^([01]\d|2[0-3]):[0-5]\d$/.test(time);
}

/** Sans heure, l'échéance tombe à midi heure locale : elle reste sur le bon jour dans tout fuseau proche. */
export function dueAtFromIsoDate(iso: string, time = '12:00') {
  const [hours, minutes] = time.split(':').map(Number);
  const date = parseIsoDate(iso);
  date.setHours(hours, minutes, 0, 0);
  return date.toISOString();
}

export function isoDateFromDueAt(dueAt: string) {
  return toIsoDate(new Date(dueAt));
}

export function timeFromIso(instant: string) {
  const date = new Date(instant);
  return `${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export function formatLongDate(iso: string) {
  return parseIsoDate(iso).toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' });
}

export function formatShortDate(iso: string) {
  return parseIsoDate(iso).toLocaleDateString('fr-FR', { day: 'numeric', month: 'short' });
}

export function formatMonth(iso: string) {
  return parseIsoDate(iso).toLocaleDateString('fr-FR', { month: 'long' });
}

export function formatDateTime(instant: string) {
  return `${formatShortDate(isoDateFromDueAt(instant))} à ${timeFromIso(instant)}`;
}
