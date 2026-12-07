import { hasRibFormat, hasValidRibKey, ribHint } from './rib';

describe('RIB helpers', () => {
  const valid = ['011780000012345678901296', '181010000009876543210958', '225330000000000055550146'];

  it('accepts the known valid RIBs', () => {
    for (const rib of valid) {
      expect(hasRibFormat(rib)).toBe(true);
      expect(hasValidRibKey(rib)).toBe(true);
      expect(ribHint(rib).level).toBe('ok');
    }
  });

  it('rejects a wrong format', () => {
    expect(hasRibFormat('123')).toBe(false);
    expect(hasRibFormat('01178000001234567890129A')).toBe(false);
    expect(ribHint('123').text).toBe('3/24 digits');
    expect(ribHint('12a').text).toBe('A RIB contains digits only');
  });

  it('detects a bad key', () => {
    expect(hasRibFormat('011780000012345678901200')).toBe(true);
    expect(hasValidRibKey('011780000012345678901200')).toBe(false);
    expect(ribHint('011780000012345678901200').level).toBe('warning');
  });

  it('gives a neutral hint for an empty value', () => {
    expect(ribHint('').level).toBe('none');
  });
});
