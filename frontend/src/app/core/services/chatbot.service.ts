import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { ChatApiResponse, ChatMessageRequest, ChatMessageResponse } from '../models/chat.model';
import { environment } from '../../../environments/environment';

@Injectable({
  providedIn: 'root'
})
export class ChatbotService {
  private readonly apiUrl = `${environment.apiUrl}/api/v1/chatbot`;

  constructor(private http: HttpClient) {}

  sendMessage(message: string, sessionId?: string): Observable<ChatMessageResponse> {
    const payload: ChatMessageRequest = {
      message,
      sessionId
    };

    return this.http.post<ChatApiResponse<ChatMessageResponse>>(`${this.apiUrl}/message`, payload).pipe(
      map(response => response?.data ?? {
        sessionId: sessionId ?? 'guest-session',
        reply: 'I’m here to help with your career questions.',
        suggestedActions: []
      })
    );
  }
}
