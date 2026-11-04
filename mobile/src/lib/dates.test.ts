import {
  addDays,
  dueAtFromIsoDate,
  isoDateFromDueAt,
  isValidIsoDate,
  isValidTime,
  timeFromIso,
} from '@/lib/dates';

describe('dates', () => {
  it('traverse les fins de mois et les années bissextiles', () => {
    expect(addDays('2028-02-28', 1)).toBe('2028-02-29');
    expect(addDays('2027-02-28', 1)).toBe('2027-03-01');
    expect(addDays('2026-12-31', 1)).toBe('2027-01-01');
  });

  it('refuse une date qui n’existe pas', () => {
    expect(isValidIsoDate('2026-02-30')).toBe(false);
    expect(isValidIsoDate('2026-2-3')).toBe(false);
    expect(isValidIsoDate('2026-02-28')).toBe(true);
  });

  it('garde une échéance sur le jour choisi', () => {
    expect(isoDateFromDueAt(dueAtFromIsoDate('2026-03-29'))).toBe('2026-03-29');
  });

  it('conserve l’heure choisie', () => {
    expect(timeFromIso(dueAtFromIsoDate('2026-03-20', '08:45'))).toBe('08:45');
  });

  it('refuse une heure impossible', () => {
    expect(isValidTime('24:00')).toBe(false);
    expect(isValidTime('9:00')).toBe(false);
    expect(isValidTime('09:00')).toBe(true);
  });
});
