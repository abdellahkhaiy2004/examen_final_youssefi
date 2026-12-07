import { DatePipe } from '@angular/common';
import {
  Component,
  ElementRef,
  OnInit,
  computed,
  effect,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';

import { httpErrorMessage } from '../../core/http-error';
import { McpTool } from '../../models/chat.model';
import { ChatService } from '../../services/chat.service';
import { MarkdownPipe } from '../../shared/markdown.pipe';

/** Questions offered to start a conversation. */
const SUGGESTIONS = [
  'List all the beneficiaries',
  'Which transfers are still pending?',
  'Give me the transfer statistics per status',
  'Combien de bénéficiaires de type MORALE ?',
];

/** Chat with the banking assistant (LLM + MCP tools on the read side). */
@Component({
  selector: 'app-assistant',
  imports: [DatePipe, ReactiveFormsModule, MarkdownPipe],
  templateUrl: './assistant.html',
  styleUrl: './assistant.css',
})
export class Assistant implements OnInit {
  private readonly chat = inject(ChatService);
  private readonly scroller = viewChild<ElementRef<HTMLElement>>('scroller');

  protected readonly suggestions = SUGGESTIONS;
  protected readonly messages = this.chat.messages;
  protected readonly conversationId = this.chat.conversationId;

  protected readonly question = new FormControl('', { nonNullable: true });
  protected readonly chatForm = new FormGroup({ question: this.question });
  // The pending question lives in the service, so it survives leaving and reopening the page.
  protected readonly sending = this.chat.sending;
  protected readonly error = this.chat.error;
  protected readonly unavailable = this.chat.unavailable;

  protected readonly tools = signal<McpTool[]>([]);
  protected readonly toolsOpen = signal(false);
  protected readonly toolsLoading = signal(false);
  protected readonly toolsError = signal<string | null>(null);
  protected readonly toolsByServer = computed(() => {
    const groups = new Map<string, McpTool[]>();
    for (const tool of this.tools()) {
      groups.set(tool.server, [...(groups.get(tool.server) ?? []), tool]);
    }
    return [...groups.entries()].map(([server, tools]) => ({ server, tools }));
  });

  constructor() {
    // Keeps the latest message (or the typing indicator) visible, including for an answer
    // that arrives while the user was on another page.
    effect(() => {
      this.messages();
      this.sending();
      this.scrollToBottom();
    });
  }

  ngOnInit(): void {
    this.loadTools();
  }

  protected send(text: string = this.question.value): void {
    if (this.chat.send(text)) {
      this.question.reset('');
    }
  }

  protected newConversation(): void {
    this.chat.resetConversation();
  }

  protected loadTools(): void {
    this.toolsLoading.set(true);
    this.toolsError.set(null);
    this.chat.tools().subscribe({
      next: (tools) => {
        this.tools.set(tools);
        this.toolsLoading.set(false);
      },
      error: (err) => {
        this.toolsError.set(httpErrorMessage(err));
        this.toolsLoading.set(false);
      },
    });
  }

  /** Keeps the latest message visible (after the view has rendered it). */
  private scrollToBottom(): void {
    setTimeout(() => {
      const element = this.scroller()?.nativeElement;
      if (element) {
        element.scrollTop = element.scrollHeight;
      }
    });
  }
}
