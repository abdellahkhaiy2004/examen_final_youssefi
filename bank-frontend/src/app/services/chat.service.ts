import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';

import { API } from '../core/api';
import { httpErrorMessage } from '../core/http-error';
import { ChatMessage, ChatRequest, ChatResponse, McpTool } from '../models/chat.model';

/**
 * Client of chat-bot-service. It also keeps the current conversation and the state of the
 * pending question, so both survive navigation between pages.
 */
@Injectable({ providedIn: 'root' })
export class ChatService {
  private readonly http = inject(HttpClient);
  private readonly chatUrl = `${API.chatBot}/chat`;

  /** Conversation id returned by the server (chat memory key). */
  readonly conversationId = signal<string | null>(null);
  readonly messages = signal<ChatMessage[]>([]);
  /** True while a question waits for its answer. */
  readonly sending = signal(false);
  readonly error = signal<string | null>(null);
  /** True when the chat-bot answered 503 (OpenAI API key missing or service unavailable). */
  readonly unavailable = signal(false);

  /**
   * Incremented by each new conversation: an answer that arrives for an older generation
   * belongs to a discarded conversation and is ignored.
   */
  private generation = 0;

  ask(request: ChatRequest): Observable<ChatResponse> {
    return this.http.post<ChatResponse>(this.chatUrl, request);
  }

  /** Clears the chat memory kept by the server for a conversation. */
  clear(conversationId: string): Observable<void> {
    return this.http.delete<void>(`${this.chatUrl}/${encodeURIComponent(conversationId)}`);
  }

  /** MCP tools exposed by beneficiary-service and transfer-service. */
  tools(): Observable<McpTool[]> {
    return this.http.get<McpTool[]>(`${this.chatUrl}/tools`);
  }

  /**
   * Sends a question in the current conversation and appends the answer (or the error).
   * Returns false when nothing was sent (empty text or a question already pending).
   */
  send(text: string): boolean {
    const message = text.trim();
    if (!message || this.sending()) {
      return false;
    }
    const generation = this.generation;
    this.addMessage('user', message);
    this.sending.set(true);
    this.error.set(null);

    this.ask({ message, conversationId: this.conversationId() ?? undefined }).subscribe({
      next: (response) => {
        if (generation !== this.generation) {
          return;
        }
        this.conversationId.set(response.conversationId);
        this.addMessage('assistant', response.answer);
        this.unavailable.set(false);
        this.sending.set(false);
      },
      error: (err) => {
        if (generation !== this.generation) {
          return;
        }
        const errorText = httpErrorMessage(err);
        this.unavailable.set(err instanceof HttpErrorResponse && err.status === 503);
        this.error.set(errorText);
        this.addMessage('error', errorText);
        this.sending.set(false);
      },
    });
    return true;
  }

  addMessage(role: ChatMessage['role'], text: string): void {
    this.messages.update((list) => [...list, { role, text, time: new Date() }]);
  }

  /** Starts a new conversation and frees the server memory of the previous one. */
  resetConversation(): void {
    const previous = this.conversationId();
    if (previous) {
      // Best effort: an old memory left on the server is harmless.
      this.clear(previous).subscribe({ error: () => undefined });
    }
    this.generation++;
    this.conversationId.set(null);
    this.messages.set([]);
    this.sending.set(false);
    this.error.set(null);
    this.unavailable.set(false);
  }
}
