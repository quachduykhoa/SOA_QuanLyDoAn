import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { ChatService } from './services/chat.service';
import { AiService } from '../ai/services/ai.service';
import { AuthService } from '../../core/services/auth.service';
import { PhongChat, TinNhan, TomTatChat } from '../../shared/models/api.model';

@Component({
  selector: 'app-chat',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './chat.html',
  styleUrl: './chat.css'
})
export class ChatComponent implements OnInit, OnDestroy {
  rooms: PhongChat[] = [];
  selectedMaDeTai = '';
  selectedTopicTitle = '';
  messages: TinNhan[] = [];
  soTinChuaDoc = 0;
  lastReadMsgId = 0;

  messageInput = '';
  wsConnected = false;
  summary: TomTatChat | null = null;
  summarizing = false;
  errorMsg = '';

  constructor(
    private chatService: ChatService,
    private aiService: AiService,
    public authService: AuthService,
    private route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    this.route.queryParams.subscribe(params => {
      const requestedCode = params['maDeTai'];
      this.loadRooms(requestedCode);
    });
  }

  ngOnDestroy(): void {
    this.chatService.disconnect();
  }

  loadRooms(preferredMaDeTai?: string): void {
    this.chatService.getMyRooms().subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.rooms = res.data;
          if (this.rooms.length > 0) {
            const match = preferredMaDeTai ? this.rooms.find(r => r.maDeTai === preferredMaDeTai) : null;
            this.selectRoom(match ? match.maDeTai : this.rooms[0].maDeTai);
          }
        }
      },
      error: (err) => {
        this.errorMsg = err?.error?.message || 'Không thể tải danh sách phòng chat.';
      }
    });
  }

  selectRoom(maDeTai: string): void {
    if (!maDeTai || !maDeTai.trim()) {
      this.errorMsg = 'Đề tài này chưa có mã hợp lệ để mở phòng chat. Vui lòng tải lại trang.';
      return;
    }
    this.selectedMaDeTai = maDeTai;
    this.summary = null;
    this.errorMsg = '';

    this.chatService.getHistory(maDeTai).subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.selectedTopicTitle = res.data.tenDeTai;
          this.messages = res.data.messages || [];
          this.soTinChuaDoc = res.data.soTinChuaDoc || 0;
          this.lastReadMsgId = res.data.lastReadMsgId || 0;
        }
      },
      error: (err) => {
        this.messages = [];
        this.errorMsg = err?.error?.message || 'Bạn không có quyền vào phòng chat này.';
      }
    });

    const token = this.authService.getToken();
    if (token) {
      this.chatService.connectRoom(
        maDeTai,
        token,
        (msg) => {
          if (!this.messages.some(m => m.id === msg.id)) {
            this.messages = [...this.messages, msg];
          }
          const currentId = this.authService.getCurrentUser()?.maDinhDanh;
          if (msg.maNguoiGui !== currentId) {
            this.soTinChuaDoc++;
          }
        },
        (connected) => {
          this.wsConnected = connected;
        }
      );
    }
  }

  sendMessage(): void {
    const text = this.messageInput.trim();
    if (!text || !this.selectedMaDeTai) return;

    this.messageInput = '';
    const sentOverWs = this.chatService.sendMessageWs(this.selectedMaDeTai, text);
    if (!sentOverWs) {
      this.chatService.sendMessageRest(this.selectedMaDeTai, text).subscribe({
        next: (res) => {
          if (res.success && res.data && !this.messages.some(m => m.id === res.data.id)) {
            this.messages = [...this.messages, res.data];
          }
        },
        error: (err) => {
          this.errorMsg = err?.error?.message || 'Gửi tin nhắn thất bại.';
        }
      });
    }
  }

  markReadAll(): void {
    if (!this.selectedMaDeTai || this.messages.length === 0) return;
    const latestId = this.messages[this.messages.length - 1].id;
    this.chatService.markAsRead(this.selectedMaDeTai, latestId).subscribe({
      next: () => {
        this.lastReadMsgId = latestId;
        this.soTinChuaDoc = 0;
        const room = this.rooms.find(r => r.maDeTai === this.selectedMaDeTai);
        if (room) room.soTinChuaDoc = 0;
      }
    });
  }

  summarizeUnread(): void {
    if (!this.selectedMaDeTai) return;
    this.summarizing = true;
    this.errorMsg = '';
    this.aiService.summarizeUnreadChat(this.selectedMaDeTai).subscribe({
      next: (res) => {
        this.summarizing = false;
        if (res.success && res.data) {
          this.summary = res.data;
        }
      },
      error: (err) => {
        this.summarizing = false;
        this.errorMsg = err?.error?.message || 'Không thể tóm tắt tin nhắn chưa đọc.';
      }
    });
  }

  isMine(msg: TinNhan): boolean {
    return msg.maNguoiGui === this.authService.getCurrentUser()?.maDinhDanh;
  }
}
