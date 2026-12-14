import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { CongViecService } from './services/cong-viec.service';
import { DeTaiService } from '../de-tai/services/de-tai.service';
import { AuthService } from '../../core/services/auth.service';
import { BinhLuanCongViec, CongViec, DeTai, TienDoNhomDeTai } from '../../shared/models/api.model';

@Component({
  selector: 'app-cong-viec',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './cong-viec.html',
  styleUrl: './cong-viec.css'
})
export class CongViecComponent implements OnInit {
  deTaiList: DeTai[] = [];
  selectedMaDeTai = '';
  selectedTopic: DeTai | null = null;
  tasks: CongViec[] = [];
  tienDo: TienDoNhomDeTai | null = null;

  columns: { key: CongViec['cotTrangThai']; title: string; color: string }[] = [
    { key: 'CAN_LAM', title: 'Cần làm', color: '#64748b' },
    { key: 'DANG_LAM', title: 'Đang làm', color: '#2a579a' },
    { key: 'CHO_DUYET', title: 'Chờ GV duyệt', color: '#d97706' },
    { key: 'HOAN_THANH', title: 'Hoàn thành', color: '#15803d' }
  ];

  showCreateForm = false;
  createForm = {
    tieuDe: '',
    moTa: '',
    cotTrangThai: 'CAN_LAM' as CongViec['cotTrangThai'],
    maSvPhuTrach: '',
    doUuTien: 'TRUNG_BINH' as CongViec['doUuTien'],
    hanHoanThanh: '',
    tienDoPhanTram: 0
  };

  activeTask: CongViec | null = null;
  comments: BinhLuanCongViec[] = [];
  newCommentText = '';
  draggedTask: CongViec | null = null;

  errorMsg = '';
  successMsg = '';

  constructor(
    private congViecService: CongViecService,
    private deTaiService: DeTaiService,
    public authService: AuthService,
    private route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    const approvedStatuses = new Set(['DA_DUYET', 'DANG_THUC_HIEN', 'CHO_NGHIEM_THU', 'DA_NGHIEM_THU']);
    this.route.queryParams.subscribe(params => {
      const requestedCode = params['maDeTai'];
      this.deTaiService.getCuaToi().subscribe({
        next: (res) => {
          const allTopics = res.success && res.data ? res.data : [];
          const approvedTopics = allTopics.filter(d => approvedStatuses.has(d.trangThai));
          this.deTaiList = approvedTopics;
          if (approvedTopics.length > 0) {
            const found = requestedCode ? approvedTopics.find(d => d.maDeTai === requestedCode) : null;
            if (requestedCode && !found) {
              this.errorMsg = `Đề tài ${requestedCode} chưa được duyệt hoặc đã hủy nên chưa hiển thị phần công việc (Task).`;
            }
            this.selectedMaDeTai = found ? found.maDeTai : approvedTopics[0].maDeTai;
            this.onTopicChange();
          } else {
            this.selectedMaDeTai = '';
            this.selectedTopic = null;
            this.tasks = [];
            this.tienDo = null;
            if (requestedCode) {
              this.errorMsg = `Đề tài ${requestedCode} chưa được duyệt nên chưa hiển thị phần công việc (Task).`;
            }
          }
        },
        error: () => {
          this.errorMsg = 'Không thể tải danh sách đề tài của bạn.';
        }
      });
    });
  }

  onTopicChange(): void {
    this.selectedTopic = this.deTaiList.find(d => d.maDeTai === this.selectedMaDeTai) || null;
    this.activeTask = null;
    this.loadBoard();
  }

  loadBoard(): void {
    if (!this.selectedMaDeTai) return;
    this.errorMsg = '';
    this.congViecService.getByDeTai(this.selectedMaDeTai).subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.tasks = res.data;
        }
      },
      error: (err) => {
        this.tasks = [];
        this.errorMsg = err?.error?.message || 'Bạn không có quyền xem bảng công việc của đề tài này.';
      }
    });

    this.congViecService.getTienDo(this.selectedMaDeTai).subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.tienDo = res.data;
        }
      },
      error: () => { this.tienDo = null; }
    });
  }

  tasksInColumn(colKey: CongViec['cotTrangThai']): CongViec[] {
    return this.tasks.filter(t => t.cotTrangThai === colKey);
  }

  onCreateTask(): void {
    if (!this.createForm.tieuDe.trim() || !this.selectedMaDeTai) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.congViecService.create({
      maDeTai: this.selectedMaDeTai,
      tieuDe: this.createForm.tieuDe,
      moTa: this.createForm.moTa,
      cotTrangThai: this.createForm.cotTrangThai,
      maSvPhuTrach: this.createForm.maSvPhuTrach || undefined,
      doUuTien: this.createForm.doUuTien,
      hanHoanThanh: this.createForm.hanHoanThanh || undefined,
      tienDoPhanTram: this.createForm.tienDoPhanTram
    }).subscribe({
      next: () => {
        this.successMsg = 'Đã thêm công việc mới lên bảng.';
        this.showCreateForm = false;
        this.createForm.tieuDe = '';
        this.createForm.moTa = '';
        this.loadBoard();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Tạo công việc thất bại.'
    });
  }

  onDragStart(task: CongViec): void {
    this.draggedTask = task;
  }

  onDragOver(event: DragEvent): void {
    event.preventDefault();
  }

  onDrop(targetCol: CongViec['cotTrangThai']): void {
    if (!this.draggedTask) return;
    const task = this.draggedTask;
    this.draggedTask = null;
    if (task.cotTrangThai === targetCol) return;
    this.moveTaskTo(task, targetCol);
  }

  moveTaskTo(task: CongViec, targetCol: CongViec['cotTrangThai']): void {
    const order = this.tasksInColumn(targetCol).length;
    this.congViecService.move(task.id, targetCol, order).subscribe({
      next: () => this.loadBoard(),
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể di chuyển thẻ.'
    });
  }

  moveStep(task: CongViec, direction: -1 | 1): void {
    const idx = this.columns.findIndex(c => c.key === task.cotTrangThai);
    const nextIdx = idx + direction;
    if (nextIdx >= 0 && nextIdx < this.columns.length) {
      this.moveTaskTo(task, this.columns[nextIdx].key);
    }
  }

  openTaskDetail(task: CongViec): void {
    this.activeTask = { ...task };
    this.newCommentText = '';
    this.congViecService.getComments(task.id).subscribe({
      next: (res) => { this.comments = res.success && res.data ? res.data : []; },
      error: () => { this.comments = []; }
    });
  }

  saveTaskDetail(): void {
    if (!this.activeTask) return;
    this.congViecService.update(this.activeTask.id, {
      tieuDe: this.activeTask.tieuDe,
      moTa: this.activeTask.moTa,
      cotTrangThai: this.activeTask.cotTrangThai,
      maSvPhuTrach: this.activeTask.maSvPhuTrach,
      doUuTien: this.activeTask.doUuTien,
      hanHoanThanh: this.activeTask.hanHoanThanh,
      tienDoPhanTram: this.activeTask.tienDoPhanTram
    }).subscribe({
      next: (res) => {
        this.successMsg = 'Đã cập nhật tiến độ thẻ công việc.';
        if (res.data) this.activeTask = res.data;
        this.loadBoard();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Cập nhật thất bại.'
    });
  }

  onAddComment(): void {
    if (!this.activeTask || !this.newCommentText.trim()) return;
    this.congViecService.addComment(this.activeTask.id, this.newCommentText.trim()).subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.comments.push(res.data);
          this.newCommentText = '';
        }
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Gửi bình luận thất bại.'
    });
  }

  onDeleteTask(id: number): void {
    if (!confirm('Xóa thẻ công việc này?')) return;
    this.congViecService.delete(id).subscribe({
      next: () => {
        this.activeTask = null;
        this.successMsg = 'Đã xóa công việc.';
        this.loadBoard();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Xóa thất bại.'
    });
  }
}
