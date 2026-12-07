/** Body of POST `/api/chat`. */
export interface ChatRequest {
  message: string;
  conversationId?: string;
}

/** Answer of the banking assistant. */
export interface ChatResponse {
  conversationId: string;
  answer: string;
}

/** A tool discovered by the chat-bot from one of the MCP servers. */
export interface McpTool {
  server: string;
  name: string;
  description: string;
}

/** A message displayed in the conversation. */
export interface ChatMessage {
  role: 'user' | 'assistant' | 'error';
  text: string;
  time: Date;
}
