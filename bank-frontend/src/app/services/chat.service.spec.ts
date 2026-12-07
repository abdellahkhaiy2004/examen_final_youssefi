import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { ChatService } from './chat.service';

describe('ChatService', () => {
  const base = 'http://localhost:8080/chat-bot-service/api/chat';
  let service: ChatService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ChatService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('posts the question with the conversation id', () => {
    service
      .ask({ message: 'Hello', conversationId: 'c1' })
      .subscribe((res) => expect(res.answer).toBe('Hi'));
    const req = http.expectOne(base);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ message: 'Hello', conversationId: 'c1' });
    req.flush({ conversationId: 'c1', answer: 'Hi' });
  });

  it('lists the MCP tools', () => {
    service.tools().subscribe((tools) => expect(tools[0].name).toBe('listBeneficiaries'));
    http
      .expectOne(`${base}/tools`)
      .flush([{ server: 'beneficiary', name: 'listBeneficiaries', description: '' }]);
  });

  it('clears the server memory of a conversation', () => {
    service.clear('c1').subscribe();
    const req = http.expectOne(`${base}/c1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('keeps and resets the conversation (and frees the server memory)', () => {
    service.conversationId.set('c1');
    service.addMessage('user', 'Hello');
    expect(service.messages().length).toBe(1);
    service.resetConversation();
    expect(http.expectOne(`${base}/c1`).request.method).toBe('DELETE');
    expect(service.messages()).toEqual([]);
    expect(service.conversationId()).toBeNull();
  });

  it('does not call the server to reset a conversation it never started', () => {
    service.resetConversation();
    http.expectNone(`${base}/c1`);
  });

  it('keeps the pending state and appends the answer', () => {
    expect(service.send('  Hello  ')).toBe(true);
    expect(service.sending()).toBe(true);
    expect(service.send('Again')).toBe(false); // one question at a time
    http.expectOne(base).flush({ conversationId: 'c1', answer: 'Hi' });
    expect(service.sending()).toBe(false);
    expect(service.conversationId()).toBe('c1');
    expect(service.messages().map((m) => m.text)).toEqual(['Hello', 'Hi']);
  });

  it('drops the late answer of a discarded conversation', () => {
    service.send('Old question');
    const pending = http.expectOne(base);
    service.resetConversation();
    expect(service.sending()).toBe(false);
    pending.flush({ conversationId: 'old', answer: 'Old answer' });
    expect(service.messages()).toEqual([]);
    expect(service.conversationId()).toBeNull();
  });
});
