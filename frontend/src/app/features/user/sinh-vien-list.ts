import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { UserService } from './services/user.service';
import { AuthService } from '../../core/services/auth.service';
import { Khoa, Lop, SinhVien } from '../../shared/models/api.model';

@Component({
  selector: 'app-sinh-vien-list',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './sinh-vien-list.html'
})
export class SinhVienListComponent implements OnInit {
  list: SinhVien[] = [];
  khoaList: Khoa[] = [];
  lopList: Lop[] = [];
  searchText = '';
  showForm = false;
  errorMsg = '';
  successMsg = '';

  private readonly majorsByKhoa: Record<string, string[]> = {
    CNTT: [
      'Kỹ thuật phần mềm',
      'Khoa học máy tính',
      'Công nghệ thông tin',
      'An toàn thông tin',
      'Khoa học dữ liệu'
    ],
    TOAN: [
      'Toán ứng dụng',
      'Sư phạm Toán học',
      'Thống kê & Khoa học dữ liệu'
    ],
    KT: [
      'Kinh tế học',
      'Quản trị kinh doanh',
      'Kế toán',
      'Tài chính - Ngân hàng'
    ]
  };

  selectedMaKhoa = 'CNTT';
  form: Partial<SinhVien> = {
    maSv: '', hoTen: '', email: '', soDienThoai: '', chuyenNganh: 'Kỹ thuật phần mềm', khoa: 'Công nghệ Thông tin', lop: 'KTPM_K46', gpa: 3.2, trangThai: 'DANG_HOC'
  };

  constructor(private userService: UserService, public authService: AuthService) {}

  ngOnInit(): void {
    this.load();
    this.loadOptions();
  }

  load(): void {
    this.userService.getAllSinhVien().subscribe({
      next: (res) => { if (res.success && res.data) this.list = res.data; },
      error: (err) => this.errorMsg = err?.error?.message || 'Lỗi tải danh sách sinh viên.'
    });
  }

  loadOptions(): void {
    this.userService.getAllKhoa().subscribe({
      next: (res) => {
        if (res.success && res.data && res.data.length > 0) {
          this.khoaList = res.data;
          if (!this.khoaList.some(k => k.maKhoa === this.selectedMaKhoa)) {
            this.selectedMaKhoa = this.khoaList[0].maKhoa;
          }
          this.syncKhoaFields(false);
        }
      },
      error: () => {}
    });
    this.userService.getLopByKhoa().subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.lopList = res.data;
          this.syncKhoaFields(false);
        }
      },
      error: () => {}
    });
  }

  get selectableLopList(): Lop[] {
    if (!this.selectedMaKhoa) return this.lopList;
    return this.lopList.filter(l => l.maKhoa === this.selectedMaKhoa);
  }

  get selectableChuyenNganhList(): string[] {
    return this.majorsByKhoa[this.selectedMaKhoa] || ['Kỹ thuật phần mềm', 'Công nghệ thông tin', 'Khác'];
  }

  onKhoaChange(): void {
    this.syncKhoaFields(true);
  }

  private syncKhoaFields(forceResetChildren: boolean): void {
    const k = this.khoaList.find(item => item.maKhoa === this.selectedMaKhoa);
    this.form.khoa = k ? k.tenKhoa : this.selectedMaKhoa;

    const lops = this.selectableLopList;
    if (lops.length > 0 && (forceResetChildren || !lops.some(l => l.maLop === this.form.lop))) {
      this.form.lop = lops[0].maLop;
    } else if (lops.length === 0) {
      this.form.lop = '';
    }

    const majors = this.selectableChuyenNganhList;
    if (majors.length > 0 && (forceResetChildren || !majors.includes(this.form.chuyenNganh || ''))) {
      this.form.chuyenNganh = majors[0];
    }
  }

  get filtered(): SinhVien[] {
    if (!this.searchText.trim()) return this.list;
    const q = this.searchText.toLowerCase();
    return this.list.filter(sv =>
      sv.maSv?.toLowerCase().includes(q) ||
      sv.hoTen?.toLowerCase().includes(q) ||
      sv.lop?.toLowerCase().includes(q) ||
      sv.khoa?.toLowerCase().includes(q) ||
      sv.chuyenNganh?.toLowerCase().includes(q)
    );
  }

  onCreate(): void {
    this.errorMsg = '';
    this.successMsg = '';
    if (!this.form.maSv?.trim() || !this.form.hoTen?.trim() || !this.form.khoa || !this.form.lop || !this.form.chuyenNganh) {
      this.errorMsg = 'Vui lòng điền Mã SV, Họ tên và chọn đầy đủ Khoa, Lớp, Chuyên ngành.';
      return;
    }
    this.userService.createSinhVien(this.form).subscribe({
      next: () => {
        this.successMsg = 'Thêm sinh viên thành công.';
        this.showForm = false;
        this.form.maSv = '';
        this.form.hoTen = '';
        this.form.email = '';
        this.load();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Thêm thất bại.'
    });
  }

  onDelete(maSv: string): void {
    if (!confirm(`Xóa sinh viên ${maSv}?`)) return;
    this.userService.deleteSinhVien(maSv).subscribe({
      next: () => {
        this.successMsg = `Đã xóa sinh viên ${maSv}.`;
        this.load();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Xóa thất bại.'
    });
  }
}
