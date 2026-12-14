import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterModule } from '@angular/router';
import { HoiDongService } from './services/hoi-dong.service';
import { UserService } from '../user/services/user.service';
import { DeTaiService } from '../de-tai/services/de-tai.service';
import { TaiLieuService } from '../tai-lieu/services/tai-lieu.service';
import { ChamDiemService } from '../cham-diem/services/cham-diem.service';
import { DotNckhService } from '../dot-nckh/services/dot-nckh.service';
import { AuthService } from '../../core/services/auth.service';
import { DeTai, DiemTrungBinh, DotNghienCuu, GiangVien, HoiDong, HoSoDeTaiStatus, PhanCongDeTai, TaiLieu, ThanhVienHoiDong } from '../../shared/models/api.model';

@Component({
  selector: 'app-hoi-dong-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './hoi-dong-list.html',
  styleUrl: './hoi-dong-list.css'
})
export class HoiDongListComponent implements OnInit {
  list: HoiDong[] = [];
  giangVienList: GiangVien[] = [];
  deTaiOptions: DeTai[] = [];
  taiLieuList: TaiLieu[] = [];
  hoSoMap: Record<string, HoSoDeTaiStatus> = {};
  deCuongAvgMap: Record<string, DiemTrungBinh> = {};
  baoVeAvgMap: Record<string, DiemTrungBinh> = {};
  dotList: DotNghienCuu[] = [];
  activeDot: DotNghienCuu | null = null;
  filterLoaiHoiDong = '';

  showCreate = false;
  errorMsg = '';
  successMsg = '';

  createForm = { maHoiDong: '', tenHoiDong: '', loaiHoiDong: 'BAO_VE_CHINH_THUC', maDot: '', ngayHop: '', diaDiem: '' };
  gvForm = { loaiHoiDong: '', maHoiDong: '', maGv: '', tenGv: '', vaiTro: 'CHU_TICH' };
  dtForm = { loaiHoiDong: '', maHoiDong: '', maDeTai: '', tenDeTai: '' };

  private readonly defenseEligibleStatuses = new Set(['DA_DUYET', 'DANG_THUC_HIEN', 'CHO_NGHIEM_THU']);
  private readonly uniqueRoles = new Set(['CHU_TICH', 'THU_KY', 'PHAN_BIEN_1', 'PHAN_BIEN_2']);

  constructor(
    private hoiDongService: HoiDongService,
    private userService: UserService,
    private deTaiService: DeTaiService,
    private taiLieuService: TaiLieuService,
    private chamDiemService: ChamDiemService,
    private dotNckhService: DotNckhService,
    private route: ActivatedRoute,
    public authService: AuthService
  ) {}

  ngOnInit(): void {
    this.dotNckhService.getAll().subscribe({
      next: (res) => { if (res.success && res.data) this.dotList = res.data; },
      error: () => {}
    });
    this.dotNckhService.getActive().subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.activeDot = res.data;
          if (!this.createForm.maDot) {
            this.createForm.maDot = res.data.maDot;
          }
        }
      },
      error: () => {}
    });
    this.route.queryParams.subscribe(params => {
      if (params['loai'] === 'DE_CUONG' || params['loai'] === 'BAO_VE_CHINH_THUC') {
        this.dtForm.loaiHoiDong = params['loai'];
        this.applyPendingPreselection(params['maDeTai'] || '');
      }
    });
    this.load();
    this.loadTopicAndDocumentData();
  }

  private preselectMaDeTai = '';

  private applyPendingPreselection(maDeTai: string): void {
    if (maDeTai) this.preselectMaDeTai = maDeTai;
    if (!this.dtForm.loaiHoiDong) return;
    const matchingCouncils = this.selectableDtCouncils;
    if (matchingCouncils.length > 0 && !this.dtForm.maHoiDong) {
      this.dtForm.maHoiDong = matchingCouncils[0].maHoiDong;
    }
    if (this.preselectMaDeTai && this.selectableDeTaiOptions.some(d => d.maDeTai === this.preselectMaDeTai)) {
      this.dtForm.maDeTai = this.preselectMaDeTai;
      this.onDeTaiSelectChange();
    }
  }

  loadTopicAndDocumentData(): void {
    this.deTaiService.getAll().subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.deTaiOptions = res.data.filter(d => d.maDeTai && d.trangThai !== 'DA_HUY');
          for (const dt of this.deTaiOptions) {
            this.taiLieuService.getHoSoStatus(dt.maDeTai).subscribe({
              next: (st) => {
                if (st.success && st.data) {
                  this.hoSoMap[dt.maDeTai] = st.data;
                  this.applyPendingPreselection('');
                }
              },
              error: () => {}
            });
            this.chamDiemService.getTrungBinh(dt.maDeTai, 'DE_CUONG').subscribe({
              next: (tb) => { if (tb.success && tb.data) this.deCuongAvgMap[dt.maDeTai] = tb.data; },
              error: () => {}
            });
            this.chamDiemService.getTrungBinh(dt.maDeTai, 'BAO_VE').subscribe({
              next: (tb) => { if (tb.success && tb.data) this.baoVeAvgMap[dt.maDeTai] = tb.data; },
              error: () => {}
            });
          }
        }
      },
      error: () => {}
    });

    if (this.authService.isLoggedIn()) {
      this.taiLieuService.getAll().subscribe({
        next: (res) => { if (res.success && res.data) this.taiLieuList = res.data; },
        error: () => { this.taiLieuList = []; }
      });
    }

    if (this.authService.isAdminOrManager()) {
      this.userService.getAllGiangVien().subscribe({
        next: (res) => {
          if (res.success && res.data) {
            this.giangVienList = res.data;
          }
        },
        error: () => {}
      });
    }
  }

  get filteredList(): HoiDong[] {
    if (!this.filterLoaiHoiDong) return this.list;
    return this.list.filter(hd => hd.loaiHoiDong === this.filterLoaiHoiDong);
  }

  getTopicInfo(maDeTai: string): DeTai | undefined {
    return this.deTaiOptions.find(d => d.maDeTai === maDeTai);
  }

  getRequiredDocType(loaiHoiDong: string): 'THUYET_MINH' | 'BAO_CAO_NGHIEM_THU' {
    return loaiHoiDong === 'DE_CUONG' ? 'THUYET_MINH' : 'BAO_CAO_NGHIEM_THU';
  }

  roleDisplayLabel(vaiTro: string): string {
    switch (vaiTro) {
      case 'CHU_TICH': return 'Chủ tịch';
      case 'THU_KY': return 'Thư ký';
      case 'PHAN_BIEN_1': return 'Phản biện 1';
      case 'PHAN_BIEN_2': return 'Phản biện 2';
      default: return 'Ủy viên';
    }
  }

  getOutlineAvg(maDeTai: string): DiemTrungBinh | undefined {
    const avg = this.deCuongAvgMap[maDeTai];
    return avg && avg.soLuongPhieuCham > 0 ? avg : undefined;
  }

  getDefenseAvg(maDeTai: string): DiemTrungBinh | undefined {
    const avg = this.baoVeAvgMap[maDeTai];
    return avg && avg.soLuongPhieuCham > 0 ? avg : undefined;
  }

  canGradeTopicInCouncil(hd: HoiDong, maDeTai: string): boolean {
    const status = this.getTopicInfo(maDeTai)?.trangThai || '';
    if (!this.hasRequiredDocument(maDeTai, hd.loaiHoiDong)) return false;
    if (hd.loaiHoiDong === 'DE_CUONG') {
      return status === 'CHO_DUYET';
    }
    return this.defenseEligibleStatuses.has(status);
  }

  canAcceptDefenseInCouncil(hd: HoiDong, maDeTai: string): boolean {
    if (hd.loaiHoiDong !== 'BAO_VE_CHINH_THUC') return false;
    const status = this.getTopicInfo(maDeTai)?.trangThai || '';
    if (!this.defenseEligibleStatuses.has(status)) return false;
    if (!this.hasRequiredDocument(maDeTai, 'BAO_VE_CHINH_THUC')) return false;
    const avg = this.getDefenseAvg(maDeTai);
    return !!avg && avg.diemTrungBinh >= 5.0;
  }

  hasRequiredDocument(maDeTai: string, loaiHoiDong: string): boolean {
    const st = this.hoSoMap[maDeTai];
    if (!st) return false;
    return loaiHoiDong === 'DE_CUONG' ? st.hasThuyetMinh : st.hasBaoCaoNghiemThu;
  }

  getDocumentsForCouncilTopic(maDeTai: string, loaiHoiDong: string): TaiLieu[] {
    const targetType = this.getRequiredDocType(loaiHoiDong);
    return this.taiLieuList.filter(tl => tl.maDeTai === maDeTai && tl.loaiTaiLieu === targetType);
  }

  canActOnCouncilTopic(hd: HoiDong, maDeTai: string): boolean {
    if (this.authService.isAdminOrManager()) return true;
    const user = this.authService.getCurrentUser();
    if (!user || user.vaiTro !== 'GIANG_VIEN' || !user.maDinhDanh) return false;
    const topic = this.getTopicInfo(maDeTai);
    if (topic && topic.maGvhd === user.maDinhDanh) return true;
    return this.getMembers(hd).some(tv => tv.maGv === user.maDinhDanh);
  }

  onDownloadDoc(doc: TaiLieu): void {
    this.errorMsg = '';
    this.taiLieuService.downloadFile(doc.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = doc.tenFile || `tai-lieu-${doc.id}`;
        a.click();
        window.URL.revokeObjectURL(url);
      },
      error: () => {
        this.errorMsg = 'Không thể tải tệp (bạn chưa có quyền hoặc tệp chưa tồn tại trên hệ thống lưu trữ).';
      }
    });
  }

  onXetDuyetThuyetMinh(maDeTai: string, chapNhan: boolean): void {
    let lyDo = '';
    if (chapNhan) {
      if (!confirm(`Xác nhận CHẤP NHẬN đề tài ${maDeTai} theo bản thuyết minh để chuyển sang triển khai?`)) {
        return;
      }
    } else {
      const input = prompt(`Nhập lý do KHÔNG CHẤP NHẬN đề tài ${maDeTai}:`, 'Thuyết minh chưa đạt yêu cầu hội đồng');
      if (input === null) return;
      lyDo = input.trim();
    }
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.xetDuyetThuyetMinh(maDeTai, chapNhan, lyDo).subscribe({
      next: (res) => {
        this.successMsg = res.message || (chapNhan ? `Đã chấp nhận đề tài ${maDeTai}.` : `Đã từ chối đề tài ${maDeTai}.`);
        this.load();
        this.loadTopicAndDocumentData();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể thực hiện xét duyệt đề tài.'
    });
  }

  onNghiemThuFromCouncil(maDeTai: string): void {
    if (!confirm(`Xác nhận NGHIỆM THU hoàn thành đề tài ${maDeTai}?`)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.nghiemThu(maDeTai).subscribe({
      next: (res) => {
        this.successMsg = res.message || `Đã nghiệm thu hoàn thành đề tài ${maDeTai}!`;
        this.load();
        this.loadTopicAndDocumentData();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể nghiệm thu đề tài.'
    });
  }

  load(): void {
    this.hoiDongService.getAll().subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.list = res.data;
          this.applyPendingPreselection('');
        }
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Lỗi tải danh sách hội đồng.'
    });
  }

  getMembers(hd: HoiDong): ThanhVienHoiDong[] {
    return hd.thanhVienList || hd.thanhVien || [];
  }

  getTopics(hd: HoiDong): PhanCongDeTai[] {
    return hd.deTaiList || hd.deTaiPhanCong || [];
  }

  get selectableGvCouncils(): HoiDong[] {
    if (!this.gvForm.loaiHoiDong) return [];
    return this.list.filter(hd => hd.loaiHoiDong === this.gvForm.loaiHoiDong);
  }

  get selectableDtCouncils(): HoiDong[] {
    if (!this.dtForm.loaiHoiDong) return [];
    return this.list.filter(hd => hd.loaiHoiDong === this.dtForm.loaiHoiDong);
  }

  get selectedGvCouncil(): HoiDong | undefined {
    return this.list.find(h => h.maHoiDong === this.gvForm.maHoiDong);
  }

  get selectedDtCouncil(): HoiDong | undefined {
    return this.list.find(h => h.maHoiDong === this.dtForm.maHoiDong);
  }

  get selectableGiangVienOptions(): GiangVien[] {
    const hd = this.selectedGvCouncil;
    if (!hd) return this.giangVienList;
    const existingCodes = new Set(this.getMembers(hd).map(m => m.maGv));
    return this.giangVienList.filter(gv => !existingCodes.has(gv.maGv));
  }

  isRoleTakenInSelectedCouncil(vaiTro: string): boolean {
    if (!this.uniqueRoles.has(vaiTro)) return false;
    const hd = this.selectedGvCouncil;
    if (!hd) return false;
    return this.getMembers(hd).some(m => m.vaiTro === vaiTro);
  }

  get selectableDeTaiOptions(): DeTai[] {
    const hd = this.selectedDtCouncil;
    if (!hd) return [];

    const assignedSameType = new Set<string>();
    for (const c of this.list) {
      if (c.loaiHoiDong === hd.loaiHoiDong) {
        for (const t of this.getTopics(c)) {
          assignedSameType.add(t.maDeTai);
        }
      }
    }

    return this.deTaiOptions.filter(dt => {
      if (assignedSameType.has(dt.maDeTai)) return false;
      if (hd.maDot && dt.maDot && hd.maDot !== dt.maDot) return false;
      if (hd.loaiHoiDong === 'DE_CUONG') {
        return dt.trangThai === 'CHO_DUYET' && this.hasRequiredDocument(dt.maDeTai, 'DE_CUONG');
      }
      if (hd.loaiHoiDong === 'BAO_VE_CHINH_THUC') {
        return this.defenseEligibleStatuses.has(dt.trangThai) && this.hasRequiredDocument(dt.maDeTai, 'BAO_VE_CHINH_THUC');
      }
      return true;
    });
  }

  onGvCouncilTypeChange(): void {
    this.gvForm.maHoiDong = '';
    this.gvForm.maGv = '';
    this.gvForm.tenGv = '';
  }

  onDtCouncilTypeChange(): void {
    this.dtForm.maHoiDong = '';
    this.dtForm.maDeTai = '';
    this.dtForm.tenDeTai = '';
  }

  onGvCouncilChange(): void {
    this.gvForm.maGv = '';
    this.gvForm.tenGv = '';
    const availableRole = ['CHU_TICH', 'THU_KY', 'PHAN_BIEN_1', 'PHAN_BIEN_2', 'UY_VIEN']
      .find(r => !this.isRoleTakenInSelectedCouncil(r));
    if (availableRole) {
      this.gvForm.vaiTro = availableRole;
    }
  }

  onDtCouncilChange(): void {
    this.dtForm.maDeTai = '';
    this.dtForm.tenDeTai = '';
  }

  onGvSelectChange(): void {
    const selected = this.giangVienList.find(gv => gv.maGv === this.gvForm.maGv);
    this.gvForm.tenGv = selected ? selected.hoTen : '';
  }

  onDeTaiSelectChange(): void {
    const selected = this.deTaiOptions.find(dt => dt.maDeTai === this.dtForm.maDeTai);
    this.dtForm.tenDeTai = selected ? selected.tenDeTai : '';
  }

  onCreate(): void {
    this.errorMsg = '';
    this.successMsg = '';
    if (!this.createForm.tenHoiDong?.trim()) {
      this.errorMsg = 'Vui lòng nhập Tên Hội đồng.';
      return;
    }
    this.hoiDongService.create({ ...this.createForm, maHoiDong: '' }).subscribe({
      next: (res) => {
        const code = res.data?.maHoiDong || '';
        this.successMsg = `Thành lập hội đồng thành công${code ? ' (Mã: ' + code + ')' : ''}.`;
        this.showCreate = false;
        this.createForm = {
          maHoiDong: '',
          tenHoiDong: '',
          loaiHoiDong: 'BAO_VE_CHINH_THUC',
          maDot: this.activeDot?.maDot || '',
          ngayHop: '',
          diaDiem: ''
        };
        this.load();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Lỗi tạo hội đồng.'
    });
  }

  onAssignGv(): void {
    this.errorMsg = '';
    this.successMsg = '';
    if (!this.gvForm.maHoiDong || !this.gvForm.maGv || !this.gvForm.tenGv) {
      this.errorMsg = 'Vui lòng chọn đầy đủ Hội đồng và Giảng viên từ danh sách.';
      return;
    }
    this.hoiDongService.phanCongGiangVien(this.gvForm.maHoiDong, {
      maGv: this.gvForm.maGv,
      tenGv: this.gvForm.tenGv,
      vaiTro: this.gvForm.vaiTro
    }).subscribe({
      next: () => {
        this.successMsg = `Đã phân công giảng viên ${this.gvForm.tenGv} (${this.gvForm.maGv}) vào hội đồng ${this.gvForm.maHoiDong}.`;
        this.gvForm.maGv = '';
        this.gvForm.tenGv = '';
        this.load();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Lỗi phân công giảng viên.'
    });
  }

  onAssignDeTai(): void {
    this.errorMsg = '';
    this.successMsg = '';
    if (!this.dtForm.maHoiDong || !this.dtForm.maDeTai || !this.dtForm.tenDeTai) {
      this.errorMsg = 'Vui lòng chọn đầy đủ Hội đồng và Đề tài từ danh sách.';
      return;
    }
    this.hoiDongService.ganDeTai(this.dtForm.maHoiDong, {
      maDeTai: this.dtForm.maDeTai,
      tenDeTai: this.dtForm.tenDeTai
    }).subscribe({
      next: () => {
        this.successMsg = `Đã gán đề tài ${this.dtForm.maDeTai} vào hội đồng ${this.dtForm.maHoiDong}.`;
        this.dtForm.maDeTai = '';
        this.dtForm.tenDeTai = '';
        this.load();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Lỗi gán đề tài.'
    });
  }

  onXoaHoiDong(hd: HoiDong): void {
    if (!confirm(`Bạn có chắc muốn XÓA hội đồng ${hd.maHoiDong} — ${hd.tenHoiDong} cùng toàn bộ phân công bên trong?`)) {
      return;
    }
    this.errorMsg = '';
    this.successMsg = '';
    this.hoiDongService.xoaHoiDong(hd.maHoiDong).subscribe({
      next: (res) => {
        this.successMsg = res.message || `Đã xóa hội đồng ${hd.maHoiDong}.`;
        if (this.gvForm.maHoiDong === hd.maHoiDong) this.gvForm.maHoiDong = '';
        if (this.dtForm.maHoiDong === hd.maHoiDong) this.dtForm.maHoiDong = '';
        this.load();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể xóa hội đồng.'
    });
  }

  onGoThanhVien(maHoiDong: string, tv: ThanhVienHoiDong): void {
    if (!confirm(`Gỡ giảng viên ${tv.tenGv} (${tv.maGv}) khỏi hội đồng ${maHoiDong}?`)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.hoiDongService.xoaThanhVien(maHoiDong, tv.id).subscribe({
      next: (res) => {
        this.successMsg = res.message || `Đã gỡ giảng viên ${tv.maGv} khỏi hội đồng ${maHoiDong}.`;
        this.load();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể gỡ giảng viên.'
    });
  }

  onGoDeTai(maHoiDong: string, dt: PhanCongDeTai): void {
    if (!confirm(`Gỡ đề tài ${dt.maDeTai} khỏi hội đồng ${maHoiDong}?`)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.hoiDongService.goDeTai(maHoiDong, dt.id).subscribe({
      next: (res) => {
        this.successMsg = res.message || `Đã gỡ đề tài ${dt.maDeTai} khỏi hội đồng ${maHoiDong}.`;
        this.load();
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể gỡ đề tài.'
    });
  }
}
