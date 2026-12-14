import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ApiResponse, LichSuChat, PhongChat, TinNhan } from '../../../shared/models/api.model';

@Injectable({
  providedIn: 'root'
})
export class ChatService {
  private readonly baseUrl = `${environment.apiUrl}/chat`;
  private ws: WebSocket | null = null;
  private buffer = '';

  constructor(private http: HttpClient) {}

  getMyRooms(): Observable<ApiResponse<PhongChat[]>> {
    return this.http.get<ApiResponse<PhongChat[]>>(`${this.baseUrl}/phong-cua-toi`);
  }

  getHistory(maDeTai: string): Observable<ApiResponse<LichSuChat>> {
    return this.http.get<ApiResponse<LichSuChat>>(`${this.baseUrl}/${maDeTai}/tin-nhan`);
  }

  sendMessageRest(maDeTai: string, noiDung: string): Observable<ApiResponse<TinNhan>> {
    return this.http.post<ApiResponse<TinNhan>>(`${this.baseUrl}/${maDeTai}/tin-nhan`, { noiDung });
  }

  markAsRead(maDeTai: string, lastReadMsgId?: number): Observable<ApiResponse<void>> {
    return this.http.put<ApiResponse<void>>(`${this.baseUrl}/${maDeTai}/da-doc`, { lastReadMsgId });
  }

  connectRoom(maDeTai: string, token: string, onMessage: (msg: TinNhan) => void, onStatus?: (connected: boolean) => void): void {
    this.disconnect();
    const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const apiHost = environment.apiUrl.replace(/^https?:\/\//, '').replace(/\/api\/v1$/, '');
    const url = `${wsProtocol}//${apiHost}/ws/chat?token=${encodeURIComponent(token)}`;

    try {
      const socket = new WebSocket(url);
      this.ws = socket;
      this.buffer = '';

      socket.onopen = () => {
        const connectFrame = `CONNECT\naccept-version:1.2\nhost:localhost\n\n\0`;
        socket.send(connectFrame);
      };

      socket.onmessage = (event) => {
        this.buffer += typeof event.data === 'string' ? event.data : '';
        const frames = this.buffer.split('\0');
        this.buffer = frames.pop() || '';
        for (const frame of frames) {
          const trimmed = frame.trimStart();
          if (!trimmed) continue;
          if (trimmed.startsWith('CONNECTED')) {
            const subFrame = `SUBSCRIBE\nid:sub-${maDeTai}\ndestination:/topic/detai/${maDeTai}\n\n\0`;
            socket.send(subFrame);
            onStatus?.(true);
          } else if (trimmed.startsWith('MESSAGE')) {
            const sepIdx = trimmed.indexOf('\n\n');
            if (sepIdx >= 0) {
              const body = trimmed.substring(sepIdx + 2);
              try {
                onMessage(JSON.parse(body) as TinNhan);
              } catch {
                // ignore malformed frame
              }
            }
          }
        }
      };

      socket.onclose = () => onStatus?.(false);
      socket.onerror = () => onStatus?.(false);
    } catch {
      onStatus?.(false);
    }
  }

  sendMessageWs(maDeTai: string, noiDung: string): boolean {
    if (!this.ws || this.ws.readyState !== WebSocket.OPEN) {
      return false;
    }
    const payload = JSON.stringify({ noiDung });
    const frame = `SEND\ndestination:/app/chat/${maDeTai}\ncontent-type:application/json\n\n${payload}\0`;
    this.ws.send(frame);
    return true;
  }

  disconnect(): void {
    if (this.ws) {
      try {
        if (this.ws.readyState === WebSocket.OPEN) {
          this.ws.send('DISCONNECT\n\n\0');
        }
        this.ws.close();
      } catch {
        // ignore close error
      }
      this.ws = null;
    }
  }
}
