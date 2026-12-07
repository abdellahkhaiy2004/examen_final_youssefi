import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Assistant } from './assistant';

const api = 'http://localhost:8080/chat-bot-service/api/chat';

describe('Assistant', () => {
  let fixture: ComponentFixture<Assistant>;
  let http: HttpTestingController;
  let element: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Assistant],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    fixture = TestBed.createComponent(Assistant);
    http = TestBed.inject(HttpTestingController);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http
      .expectOne(`${api}/tools`)
      .flush([
        { server: 'beneficiary', name: 'listBeneficiaries', description: 'List all beneficiaries' },
      ]);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  const ask = (text: string) => {
    const input = element.querySelector<HTMLInputElement>('input[aria-label="Question"]')!;
    input.value = text;
    input.dispatchEvent(new Event('input'));
    element.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
  };

  it('keeps the conversation id between questions', () => {
    ask('How many beneficiaries?');
    const first = http.expectOne(api);
    expect(first.request.body).toEqual({
      message: 'How many beneficiaries?',
      conversationId: undefined,
    });
    first.flush({ conversationId: 'c-42', answer: 'There are 3 beneficiaries.' });
    fixture.detectChanges();
    expect(element.textContent).toContain('There are 3 beneficiaries.');

    ask('And transfers?');
    const second = http.expectOne(api);
    expect(second.request.body).toEqual({ message: 'And transfers?', conversationId: 'c-42' });
    second.flush({ conversationId: 'c-42', answer: 'There are 2 transfers.' });
  });

  it('explains a 503 (OpenAI API key missing)', () => {
    ask('Hello');
    http
      .expectOne(api)
      .flush(
        { status: 503, error: 'Service Unavailable', message: 'OpenAI API key missing' },
        { status: 503, statusText: 'Service Unavailable' },
      );
    fixture.detectChanges();
    expect(element.querySelector('.bubble-error')?.textContent).toContain('OpenAI API key missing');
    expect(element.querySelector('.alert-warning')?.textContent).toContain('OPENAI_API_KEY');
  });

  it('keeps a pending question when the page is left and reopened', () => {
    ask('Which transfers are pending?');
    const pending = http.expectOne(api);
    fixture.destroy();

    const reopened = TestBed.createComponent(Assistant);
    reopened.detectChanges();
    http.expectOne(`${api}/tools`).flush([]);
    reopened.detectChanges();
    const page = reopened.nativeElement as HTMLElement;
    expect(page.querySelector('.typing')).toBeTruthy();
    expect(page.querySelector<HTMLButtonElement>('button[type="submit"]')!.disabled).toBe(true);

    pending.flush({ conversationId: 'c-7', answer: 'One transfer is pending.' });
    reopened.detectChanges();
    expect(page.querySelector('.typing')).toBeNull();
    expect(page.textContent).toContain('One transfer is pending.');
  });

  it('lists the MCP tools in a collapsible panel', () => {
    expect(element.textContent).not.toContain('listBeneficiaries');
    element.querySelector<HTMLButtonElement>('button[aria-expanded]')!.click();
    fixture.detectChanges();
    expect(element.textContent).toContain('listBeneficiaries');
  });
});
