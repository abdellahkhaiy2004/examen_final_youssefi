import { MarkdownPipe } from './markdown.pipe';

describe('MarkdownPipe', () => {
  const pipe = new MarkdownPipe();

  it('renders bold text and lists', () => {
    const html = pipe.transform('**Total** :\n- one\n- two');
    expect(html).toContain('<strong>Total</strong>');
    expect(html).toContain('<li>one</li>');
  });

  it('renders GitHub tables', () => {
    const html = pipe.transform('| Statut | Nombre |\n|---|---|\n| PENDING | 3 |');
    expect(html).toContain('<table>');
    expect(html).toContain('<td>PENDING</td>');
  });

  it('returns an empty string for empty input', () => {
    expect(pipe.transform(null)).toBe('');
    expect(pipe.transform('')).toBe('');
  });
});
