import { Component, ElementRef, OnInit, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { TaiLieuService } from './services/tai-lieu.service';
import { DeTaiService } from '../de-tai/services/de-tai.service';
import { AiService } from '../ai/services/ai.service';
import { DotNckhService } from '../dot-nckh/services/dot-nckh.service';
import { AuthService } from '../../core/services/auth.service';
import { DeTai, DotNghienCuu, SemanticSearchItem, TaiLieu } from '../../shared/models/api.model';

@Component({
  selector: 'app-tai-lieu',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './tai-lieu.html'
})
export class TaiLieuComponent implements OnInit {
  deTaiList: DeTai[] = [];
  selectedMaDeTai = '';
  filterLoai = '';
  searchText = '';
  searchMode: 'DEFAULT' | 'SEMANTIC' = 'DEFAULT';

  // Upload form states
  uploadMaDeTai = '';
  loaiTaiLieu = 'THUYET_MINH';
  cheDoXem = 'CHI_MINH_TOI';
  danhSachNguoiXemRaw = '';
  selectedFile: File | null = null;
  canUpload = false;

  // Edit visibility modal/inline state
  editingDocId: number | null = null;
  editCheDoXem = 'CHI_MINH_TOI';
  editViewersRaw = '';

  @ViewChild('fileInput') fileInput?: ElementRef<HTMLInputElement>;

  list: TaiLieu[] = [];
  semanticDocs: SemanticSearchItem[] = [];
  dotList: DotNghienCuu[] = [];
  activeDot: DotNghienCuu | null = null;
  errorMsg = '';
  successMsg = '';

  constructor(
    public taiLieuService: TaiLieuService,
    private deTaiService: DeTaiService,
    private aiService: AiService,
    private dotNckhService: DotNckhService,
    public authService: AuthService,
    private route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    this.dotNckhService.getAll().subscribe({
      next: (res) => { if (res.success && res.data) this.dotList = res.data; },
      error: () => {}
    });
    this.dotNckhService.getActive().subscribe({
      next: (res) => { if (res.success) this.activeDot = res.data || null; },
      error: () => {}
    });
    this.route.queryParams.subscribe(params => {
      if (params['maDeTai']) {
        this.selectedMaDeTai = params['maDeTai'];
        this.uploadMaDeTai = params['maDeTai'];
      }
      if (params['loai']) {
        this.loaiTaiLieu = params['loai'];
      }
      this.loadInitialTopics();
    });
  }

  loadInitialTopics(): void {
    this.deTaiService.getAll().subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.deTaiList = res.data;
          if (!this.uploadMaDeTai && res.data.length > 0) {
            this.uploadMaDeTai = res.data[0].maDeTai;
          }
          this.checkCanUpload();
        }
        this.loadFiles();
      },
      error: () => this.loadFiles()
    });
  }

  checkCanUpload(): void {
    if (!this.authService.isLoggedIn() || !this.uploadMaDeTai) {
      this.canUpload = false;
      return;
    }
    this.taiLieuService.checkUploadPermission(this.uploadMaDeTai).subscribe({
      next: (res) => { this.canUpload = !!(res.success && res.data); },
      error: () => { this.canUpload = false; }
    });
  }

  onFilterTopicChange(): void {
    if (this.selectedMaDeTai) {
      this.uploadMaDeTai = this.selectedMaDeTai;
      this.checkCanUpload();
    }
    this.loadFiles();
  }

  loadFiles(): void {
    this.errorMsg = '';
    if (this.searchMode === 'SEMANTIC' && this.searchText.trim()) {
      this.aiService.semanticSearch(this.searchText.trim(), 'TAILIEU', 15).subscribe({
        next: (res) => {
          this.semanticDocs = res.success && res.data ? res.data : [];
        },
        error: (err) => {
          this.semanticDocs = [];
          this.errorMsg = err?.error?.message || 'Tìm kiếm ngữ nghĩa thất bại.';
        }
      });
      return;
    }

    this.semanticDocs = [];
    this.taiLieuService.getAll(this.searchText, this.filterLoai, this.selectedMaDeTai).subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.list = res.data;
        }
      },
      error: () => { this.list = []; }
    });
  }

  switchMode(mode: 'DEFAULT' | 'SEMANTIC'): void {
    this.searchMode = mode;
    if (mode === 'DEFAULT' || this.searchText.trim()) {
      this.loadFiles();
    }
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files.length > 0) {
      this.selectedFile = input.files[0];
    }
  }

  onUpload(): void {
    if (!this.selectedFile || !this.uploadMaDeTai) {
      this.errorMsg = 'Vui lòng chọn đề tài và file cần tải lên.';
      return;
    }
    this.errorMsg = '';
    this.successMsg = '';
    this.taiLieuService.upload(
      this.uploadMaDeTai,
      this.loaiTaiLieu,
      this.cheDoXem,
      this.cheDoXem === 'CHI_DINH' ? this.danhSachNguoiXemRaw : '',
      this.selectedFile
    ).subscribe({
      next: () => {
        this.successMsg = 'Upload tài liệu thành công.';
        this.selectedFile = null;
        if (this.fileInput?.nativeElement) {
          this.fileInput.nativeElement.value = '';
        }
        this.danhSachNguoiXemRaw = '';
        this.loadFiles();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Upload thất bại.'
    });
  }

  onDownload(id: number, tenFile: string): void {
    this.errorMsg = '';
    this.taiLieuService.downloadFile(id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = tenFile || `tai-lieu-${id}`;
        a.click();
        window.URL.revokeObjectURL(url);
      },
      error: () => {
        this.errorMsg = 'Không thể tải tài liệu (bạn không có quyền xem hoặc tệp chưa tồn tại trên đĩa).';
      }
    });
  }

  openEditVisibility(tl: TaiLieu): void {
    this.editingDocId = tl.id;
    this.editCheDoXem = tl.cheDoXem || 'CHI_MINH_TOI';
    this.editViewersRaw = (tl.danhSachNguoiXem || []).join(', ');
  }

  saveVisibility(id: number): void {
    const viewers = this.editCheDoXem === 'CHI_DINH'
      ? this.editViewersRaw.split(',').map(s => s.trim()).filter(Boolean)
      : [];
    this.taiLieuService.updateVisibility(id, this.editCheDoXem, viewers).subscribe({
      next: () => {
        this.successMsg = 'Đã cập nhật quyền xem tài liệu.';
        this.editingDocId = null;
        this.loadFiles();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Cập nhật thất bại.'
    });
  }

  onDelete(id: number): void {
    if (!confirm('Xóa tài liệu này?')) return;
    this.taiLieuService.delete(id).subscribe({
      next: () => {
        this.successMsg = 'Đã xóa tài liệu.';
        this.loadFiles();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Xóa thất bại.'
    });
  }

  getSelectedTopicCycle(): DotNghienCuu | undefined {
    const dt = this.deTaiList.find(d => d.maDeTai === this.uploadMaDeTai);
    if (dt?.maDot) {
      const found = this.dotList.find(dot => dot.maDot === dt.maDot);
      if (found) return found;
    }
    return this.activeDot || undefined;
  }

  visibilityLabel(mode: string): string {
    switch (mode) {
      case 'CONG_KHAI': return 'Công khai';
      case 'CHI_DINH': return 'Chỉ định';
      default: return 'Nội bộ nhóm';
    }
  }
}
