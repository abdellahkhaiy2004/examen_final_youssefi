import { byDateDesc } from './dates';

describe('byDateDesc', () => {
  it('orders by instant, whatever the number of fraction digits', () => {
    const list = [
      { date: '2026-12-01T10:00:00Z' },
      { date: '2026-12-01T10:00:00.5Z' },
      { date: '2026-12-01T09:59:59.999999999Z' },
    ];
    expect([...list].sort(byDateDesc).map((t) => t.date)).toEqual([
      '2026-12-01T10:00:00.5Z',
      '2026-12-01T10:00:00Z',
      '2026-12-01T09:59:59.999999999Z',
    ]);
  });

  it('puts missing dates last', () => {
    const list = [{ date: null }, { date: '2026-12-01T10:00:00Z' }];
    expect([...list].sort(byDateDesc)[1].date).toBeNull();
  });
});
