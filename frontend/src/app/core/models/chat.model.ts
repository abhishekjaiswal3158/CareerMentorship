export interface ChatMessageRequest {
  message: string;
  sessionId?: string;
}

export interface ChatMessageResponse {
  sessionId: string;
  reply: string;
  suggestedActions: string[];
}

export interface ChatApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
}
