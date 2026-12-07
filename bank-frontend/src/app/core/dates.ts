/** Milliseconds since the epoch of an ISO date, 0 when it is missing or unreadable. */
function toTime(iso: string | null | undefined): number {
  const time = iso ? Date.parse(iso) : NaN;
  return Number.isNaN(time) ? 0 : time;
}

/**
 * Comparator "most recent first".
 * Compares real instants instead of strings: Jackson writes an `Instant` with 0, 3, 6 or 9
 * fraction digits, so '...:48Z' and '...:48.123Z' are not ordered correctly as text.
 */
export function byDateDesc<T extends { date: string | null }>(a: T, b: T): number {
  return toTime(b.date) - toTime(a.date);
}
