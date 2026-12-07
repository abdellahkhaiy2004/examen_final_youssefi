/** A Moroccan RIB: 3 bank + 3 city + 16 account + 2 key digits. */
export const RIB_LENGTH = 24;

const RIB_PATTERN = /^\d{24}$/;

/** True when the value has the RIB shape (exactly 24 digits). */
export function hasRibFormat(rib: string): boolean {
  return RIB_PATTERN.test(rib);
}

/** Key check used by the backend: `97 - ((first 22 digits * 100) mod 97) == last 2 digits`. */
export function hasValidRibKey(rib: string): boolean {
  if (!hasRibFormat(rib)) {
    return false;
  }
  const expected = 97n - ((BigInt(rib.substring(0, 22)) * 100n) % 97n);
  return expected === BigInt(rib.substring(22));
}

/** Client-side hint shown under a RIB input (the server remains the source of truth). */
export function ribHint(rib: string): { level: 'ok' | 'warning' | 'none'; text: string } {
  const value = rib.trim();
  if (value.length === 0) {
    return { level: 'none', text: `${RIB_LENGTH} digits: 3 bank + 3 city + 16 account + 2 key` };
  }
  if (!/^\d*$/.test(value)) {
    return { level: 'warning', text: 'A RIB contains digits only' };
  }
  if (value.length !== RIB_LENGTH) {
    return { level: 'warning', text: `${value.length}/${RIB_LENGTH} digits` };
  }
  return hasValidRibKey(value)
    ? { level: 'ok', text: 'Format and key look valid' }
    : { level: 'warning', text: 'The 2-digit key does not match: the server will reject this RIB' };
}
