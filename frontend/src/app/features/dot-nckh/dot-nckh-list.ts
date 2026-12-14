import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DotNckhService } from './services/dot-nckh.service';
import { AuthService } from '../../core/services/auth.service';
import { DotNghienCuu, TaoDotNghienCuuRequest } from '../../shared/models/api.model';

@Component({
  selector: 'app-dot-nckh-list',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './dot-nckh-list.html',
  styleUrl: './dot-nckh-list.css'
})
export class DotNckhListComponent implements OnInit {
  list: DotNghienCuu[] = [];
  showForm = false;
  editingMaDot = '';
  errorMsg = '';
  successMsg = '';

  durations = {
    soNgayDangKy: 14,
    soNgayLamThuyetMinh: 21,
    soNgayChamDeCuong: 10,
    soNgayThucHienBaoCao: 45,
    soNgayChamNghiemThu: 14
  };

  form: TaoDotNghienCuuRequest = this.createEmptyForm();

  constructor(
    private dotService: DotNckhService,
    public authService: AuthService
  ) {}

  ngOnInit(): void {
    this.load();
  }

  private createEmptyForm(): TaoDotNghienCuuRequest {
    const today = this.formatDate(new Date());
    const f: TaoDotNghienCuuRequest = {
      maDot: '',
      tenDot: '',
      moTa: '',
      ngayMoDangKy: today,
      hanDangKy: today,
      hanNopThuyetMinh: today,
      tuNgayChamDeCuong: today,
      hanChamDeCuong: today,
      hanNopBaoCao: today,
      tuNgayChamNghiemThu: today,
      hanChamNghiemThu: today,
      trangThai: 'DANG_MO'
    };
    return this.applyDurationsToForm(f);
  }

  private formatDate(d: Date): string {
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}-${m}-${day}`;
  }

  private addDays(isoDate: string, days: number): string {
    const parts = (isoDate || '').split('-').map(Number);
    const d = parts.length === 3 ? new Date(parts[0], parts[1] - 1, parts[2]) : new Date();
    d.setDate(d.getDate() + Math.max(0, Number(days) || 0));
    return this.formatDate(d);
  }

  applyDurations(): void {
    this.form = this.applyDurationsToForm(this.form);
  }

  private applyDurationsToForm(target: TaoDotNghienCuuRequest): TaoDotNghienCuuRequest {
    const start = target.ngayMoDangKy || this.formatDate(new Date());
    const hanDk = this.addDays(start, this.durations.soNgayDangKy);
    const hanTm = this.addDays(hanDk, this.durations.soNgayLamThuyetMinh);
    const tuChamDc = this.addDays(hanTm, 1);
    const hanChamDc = this.addDays(tuChamDc, this.durations.soNgayChamDeCuong);
    const hanBc = this.addDays(hanChamDc, this.durations.soNgayThucHienBaoCao);
    const tuChamNt = this.addDays(hanBc, 1);
    const hanChamNt = this.addDays(tuChamNt, this.durations.soNgayChamNghiemThu);
    return {
      ...target,
      ngayMoDangKy: start,
      hanDangKy: hanDk,
      hanNopThuyetMinh: hanTm,
      tuNgayChamDeCuong: tuChamDc,
      hanChamDeCuong: hanChamDc,
      hanNopBaoCao: hanBc,
      tuNgayChamNghiemThu: tuChamNt,
      hanChamNghiemThu: hanChamNt
    };
  }

  load(): void {
    this.dotService.getAll().subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.list = res.data;
        }
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Lỗi tải danh sách Đợt NCKH.'
    });
  }

  openCreate(): void {
    this.editingMaDot = '';
    this.form = this.createEmptyForm();
    this.showForm = true;
    this.errorMsg = '';
    this.successMsg = '';
  }

  openEdit(d: DotNghienCuu): void {
    this.editingMaDot = d.maDot;
    this.form = {
      maDot: d.maDot,
      tenDot: d.tenDot,
      moTa: d.moTa || '',
      ngayMoDangKy: d.ngayMoDangKy,
      hanDangKy: d.hanDangKy,
      hanNopThuyetMinh: d.hanNopThuyetMinh,
      tuNgayChamDeCuong: d.tuNgayChamDeCuong,
      hanChamDeCuong: d.hanChamDeCuong,
      hanNopBaoCao: d.hanNopBaoCao,
      tuNgayChamNghiemThu: d.tuNgayChamNghiemThu,
      hanChamNghiemThu: d.hanChamNghiemThu,
      trangThai: d.trangThai
    };
    this.showForm = true;
    this.errorMsg = '';
    this.successMsg = '';
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  onSubmit(): void {
    this.errorMsg = '';
    this.successMsg = '';
    if (!this.form.tenDot?.trim()) {
      this.errorMsg = 'Vui lòng nhập Tên Đợt NCKH.';
      return;
    }
    if (this.editingMaDot) {
      this.dotService.update(this.editingMaDot, this.form).subscribe({
        next: (res) => {
          this.successMsg = res.message || `Cập nhật Đợt ${this.editingMaDot} thành công.`;
          this.showForm = false;
          this.editingMaDot = '';
          this.load();
        },
        error: (err) => this.errorMsg = err?.error?.message || 'Không thể cập nhật Đợt NCKH.'
      });
    } else {
      this.dotService.create({ ...this.form, maDot: '' }).subscribe({
        next: (res) => {
          const code = res.data?.maDot || '';
          this.successMsg = res.message || `Mở Đợt NCKH mới thành công${code ? ' (' + code + ')' : ''}.`;
          this.showForm = false;
          this.load();
        },
        error: (err) => this.errorMsg = err?.error?.message || 'Không thể tạo Đợt NCKH mới.'
      });
    }
  }

  onMoDot(d: DotNghienCuu): void {
    if (!confirm(`Kích hoạt mở Đợt ${d.maDot} (${d.tenDot})? Các đợt đang mở khác sẽ tự chuyển sang ĐÃ ĐÓNG.`)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.dotService.moDot(d.maDot).subscribe({
      next: (res) => {
        this.successMsg = res.message || `Đã mở Đợt ${d.maDot}.`;
        this.load();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể mở Đợt.'
    });
  }

  onDongDot(d: DotNghienCuu): void {
    if (!confirm(`Xác nhận ĐÓNG Đợt ${d.maDot}? Sau khi đóng, sinh viên và hội đồng không thể nộp hồ sơ hay chấm điểm trong đợt này.`)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.dotService.dongDot(d.maDot).subscribe({
      next: (res) => {
        this.successMsg = res.message || `Đã đóng Đợt ${d.maDot}.`;
        this.load();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể đóng Đợt.'
    });
  }

  onDelete(d: DotNghienCuu): void {
    if (!confirm(`Xóa Đợt ${d.maDot}? Chỉ xóa được nếu chưa có đề tài nào thuộc đợt này.`)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.dotService.delete(d.maDot).subscribe({
      next: (res) => {
        this.successMsg = res.message || `Đã xóa Đợt ${d.maDot}.`;
        this.load();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể xóa Đợt NCKH.'
    });
  }

  statusLabel(st: string): string {
    switch (st) {
      case 'DANG_MO': return 'Đang mở';
      case 'CHUAN_BI': return 'Chuẩn bị';
      case 'DONG': return 'Đã đóng';
      default: return st;
    }
  }

  isAfterToday(dateStr: string): boolean {
    if (!dateStr) return false;
    const today = this.formatDate(new Date());
    return dateStr < today;
  }
}
