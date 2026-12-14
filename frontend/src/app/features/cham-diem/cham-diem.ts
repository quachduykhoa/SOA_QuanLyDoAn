import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterModule } from '@angular/router';
import { finalize } from 'rxjs';
import { ChamDiemService } from './services/cham-diem.service';
import { DeTaiService } from '../de-tai/services/de-tai.service';
import { HoiDongService } from '../hoi-dong/services/hoi-dong.service';
import { UserService } from '../user/services/user.service';
import { TaiLieuService } from '../tai-lieu/services/tai-lieu.service';
import { DotNckhService } from '../dot-nckh/services/dot-nckh.service';
import { AuthService } from '../../core/services/auth.service';
import { DeTai, Diem, DiemTrungBinh, DotNghienCuu, GiangVien, HoiDong, HoSoDeTaiStatus, TaiLieu } from '../../shared/models/api.model';

@Component({
  selector: 'app-cham-diem',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './cham-diem.html'
})
export class ChamDiemComponent implements OnInit {
  deTaiList: DeTai[] = [];
  hoiDongList: HoiDong[] = [];
  giangVienList: GiangVien[] = [];
  dotList: DotNghienCuu[] = [];
  activeDot: DotNghienCuu | null = null;
  selectedMaDeTai = '';
  diemList: Diem[] = [];
  topicDocs: TaiLieu[] = [];
  hoSoStatus: HoSoDeTaiStatus | null = null;
  trungBinh: DiemTrungBinh | null = null;
  trungBinhDeCuong: DiemTrungBinh | null = null;
  trungBinhBaoVe: DiemTrungBinh | null = null;
  errorMsg = '';
  successMsg = '';
  isSubmitting = false;
  editingId: number | null = null;
  private preselectedMaDeTai = '';

  form = { maGv: '', tenGv: '', loaiDiem: 'BAO_VE', diemSo: 8.5, nhanXet: '' };

  constructor(
    private chamDiemService: ChamDiemService,
    private deTaiService: DeTaiService,
    private hoiDongService: HoiDongService,
    private userService: UserService,
    private taiLieuService: TaiLieuService,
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
      next: (res) => { if (res.success) this.activeDot = res.data || null; },
      error: () => {}
    });
    const user = this.authService.getCurrentUser();
    if (user && user.vaiTro === 'GIANG_VIEN') {
      this.form.maGv = user.maDinhDanh || '';
      this.form.tenGv = user.hoTen || '';
    }

    this.route.queryParams.subscribe(params => {
      if (params['maDeTai']) {
        this.preselectedMaDeTai = params['maDeTai'];
        if (this.deTaiList.some(d => d.maDeTai === this.preselectedMaDeTai)) {
          this.selectedMaDeTai = this.preselectedMaDeTai;
          this.onTopicChange();
        }
      }
    });

    this.deTaiService.getAll().subscribe({
      next: (res) => {
        if (res.success && res.data && res.data.length > 0) {
          this.deTaiList = res.data.filter(d => d.maDeTai && d.trangThai !== 'DA_HUY');
          if (this.deTaiList.length > 0) {
            this.selectedMaDeTai = (this.preselectedMaDeTai && this.deTaiList.some(d => d.maDeTai === this.preselectedMaDeTai))
              ? this.preselectedMaDeTai
              : this.deTaiList[0].maDeTai;
            this.syncDefaultGradeType();
            this.loadDiem();
          }
        }
      }
    });

    if (this.authService.isLoggedIn()) {
      this.hoiDongService.getAll().subscribe({
        next: (res) => { if (res.success && res.data) this.hoiDongList = res.data; },
        error: () => { this.hoiDongList = []; }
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

  get selectedTopic(): DeTai | undefined {
    return this.deTaiList.find(d => d.maDeTai === this.selectedMaDeTai);
  }

  get selectedTopicCycle(): DotNghienCuu | undefined {
    const topic = this.selectedTopic;
    if (topic?.maDot) {
      const found = this.dotList.find(d => d.maDot === topic.maDot);
      if (found) return found;
    }
    return this.activeDot || undefined;
  }

  get selectedTopicCouncilChips(): { maHoiDong: string; typeLabel: string; isOutline: boolean }[] {
    if (!this.selectedMaDeTai) return [];
    return this.hoiDongList
      .filter(hd => (hd.deTaiList || hd.deTaiPhanCong || []).some(dt => dt.maDeTai === this.selectedMaDeTai))
      .map(hd => ({
        maHoiDong: hd.maHoiDong,
        typeLabel: hd.loaiHoiDong === 'DE_CUONG' ? 'Thuyết minh' : 'Bảo vệ',
        isOutline: hd.loaiHoiDong === 'DE_CUONG'
      }));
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

  getGraderRoleTags(maGv: string): { label: string; kind: 'advisor' | 'outline' | 'defense' }[] {
    if (!maGv || !this.selectedMaDeTai) return [];
    const tags: { label: string; kind: 'advisor' | 'outline' | 'defense' }[] = [];
    const topic = this.selectedTopic;
    if (topic && topic.maGvhd === maGv) {
      tags.push({ label: 'GVHD đề tài', kind: 'advisor' });
    }
    for (const hd of this.hoiDongList) {
      const hasTopic = (hd.deTaiList || hd.deTaiPhanCong || []).some(dt => dt.maDeTai === this.selectedMaDeTai);
      if (!hasTopic) continue;
      const member = (hd.thanhVienList || hd.thanhVien || []).find(tv => tv.maGv === maGv);
      if (member) {
        const isOutline = hd.loaiHoiDong === 'DE_CUONG';
        tags.push({
          label: `${hd.maHoiDong} · ${this.roleDisplayLabel(member.vaiTro)}`,
          kind: isOutline ? 'outline' : 'defense'
        });
      }
    }
    return tags;
  }

  getExistingGradeForGrader(maGv: string): Diem | undefined {
    if (!maGv) return undefined;
    return this.diemList.find(d => d.maGv === maGv && d.loaiDiem === this.form.loaiDiem);
  }

  selectGrader(gv: GiangVien): void {
    if (this.editingId !== null) return;
    this.form.maGv = gv.maGv;
    this.form.tenGv = gv.hoTen;
    this.errorMsg = '';
  }

  get canGradeSelectedTopic(): boolean {
    if (this.authService.isAdminOrManager()) return true;
    const user = this.authService.getCurrentUser();
    if (!user || user.vaiTro !== 'GIANG_VIEN' || !user.maDinhDanh || !this.selectedMaDeTai) return false;
    return this.isTopicCouncilOrAdvisor(user.maDinhDanh);
  }

  get expectedCouncilTypeForCurrentTopic(): string {
    return this.isSelectedTopicPendingApproval ? 'DE_CUONG' : 'BAO_VE_CHINH_THUC';
  }

  get hasMatchingCouncilForCurrentTopic(): boolean {
    if (!this.selectedMaDeTai) return false;
    const expectedType = this.expectedCouncilTypeForCurrentTopic;
    return this.hoiDongList.some(hd => {
      if (hd.loaiHoiDong !== expectedType) return false;
      const topics = hd.deTaiList || hd.deTaiPhanCong || [];
      return topics.some(dt => dt.maDeTai === this.selectedMaDeTai);
    });
  }

  get hasRequiredDocumentForCurrentTopic(): boolean {
    if (!this.hoSoStatus) return false;
    return this.isSelectedTopicPendingApproval
      ? this.hoSoStatus.hasThuyetMinh
      : this.hoSoStatus.hasBaoCaoNghiemThu;
  }

  get gradingPrerequisiteError(): string {
    if (!this.selectedMaDeTai || !this.selectedTopic) return '';
    if (this.hoSoStatus && !this.hasRequiredDocumentForCurrentTopic) {
      return this.isSelectedTopicPendingApproval
        ? `Đề tài ${this.selectedMaDeTai} chưa nộp Bản thuyết minh (THUYET_MINH) nên Hội đồng chưa thể chấm điểm Đề cương.`
        : `Đề tài ${this.selectedMaDeTai} chưa nộp Báo cáo hoàn thành (BAO_CAO_NGHIEM_THU) nên Hội đồng chưa thể chấm điểm Bảo vệ.`;
    }
    if (!this.hasMatchingCouncilForCurrentTopic) {
      return this.isSelectedTopicPendingApproval
        ? `Đề tài ${this.selectedMaDeTai} chưa được gán vào Hội đồng Thu bản thuyết minh (DE_CUONG) nên chưa thể chấm điểm.`
        : `Đề tài ${this.selectedMaDeTai} chưa được gán vào Hội đồng Thu bản hoàn thành & Nghiệm thu (BAO_VE_CHINH_THUC) nên chưa thể chấm điểm.`;
    }
    return '';
  }

  isTopicCouncilOrAdvisor(maGv: string): boolean {
    if (!maGv || !this.selectedMaDeTai) return false;
    const topic = this.deTaiList.find(d => d.maDeTai === this.selectedMaDeTai);
    if (topic && topic.maGvhd === maGv) return true;
    const expectedType = this.expectedCouncilTypeForCurrentTopic;
    return this.hoiDongList.some(hd => {
      if (hd.loaiHoiDong !== expectedType) return false;
      const topics = hd.deTaiList || hd.deTaiPhanCong || [];
      const members = hd.thanhVienList || hd.thanhVien || [];
      return topics.some(dt => dt.maDeTai === this.selectedMaDeTai)
        && members.some(tv => tv.maGv === maGv);
    });
  }

  get selectableTopicGraders(): GiangVien[] {
    return this.giangVienList.filter(gv => this.isTopicCouncilOrAdvisor(gv.maGv));
  }

  get isSelectedTopicClosedForGrading(): boolean {
    const status = this.selectedTopic?.trangThai || '';
    return status === 'CHO_HUY' || status === 'DA_HUY' || status === 'DA_NGHIEM_THU' || status === 'TU_CHOI';
  }

  get isSelectedTopicPendingApproval(): boolean {
    return this.selectedTopic?.trangThai === 'CHO_DUYET';
  }

  get allowedGradeTypes(): { value: string; label: string }[] {
    if (this.isSelectedTopicPendingApproval) {
      return [{ value: 'DE_CUONG', label: 'Đề cương (Thẩm định trước duyệt)' }];
    }
    return [{ value: 'BAO_VE', label: 'Bảo vệ (Đánh giá nghiệm thu)' }];
  }

  private syncDefaultGradeType(): void {
    this.form.loaiDiem = this.isSelectedTopicPendingApproval ? 'DE_CUONG' : 'BAO_VE';
  }

  onTopicChange(): void {
    this.editingId = null;
    if (this.authService.isAdminOrManager()) {
      this.form.maGv = '';
      this.form.tenGv = '';
    }
    this.syncDefaultGradeType();
    this.loadDiem();
  }

  onGvChange(): void {
    this.editingId = null;
    const selected = this.giangVienList.find(gv => gv.maGv === this.form.maGv);
    this.form.tenGv = selected ? selected.hoTen : '';
  }

  hasGradedCurrentType(maGv: string): boolean {
    if (!maGv) return false;
    return this.diemList.some(d => d.maGv === maGv && d.loaiDiem === this.form.loaiDiem);
  }

  get existingGradeForSelected(): Diem | undefined {
    if (!this.form.maGv) return undefined;
    return this.diemList.find(d => d.maGv === this.form.maGv && d.loaiDiem === this.form.loaiDiem);
  }

  get diemDeCuongList(): Diem[] {
    return this.diemList.filter(d => d.loaiDiem === 'DE_CUONG');
  }

  get diemBaoVeList(): Diem[] {
    return this.diemList.filter(d => d.loaiDiem === 'BAO_VE');
  }

  get averageStageLabel(): string {
    return this.diemList.some(d => d.loaiDiem === 'BAO_VE')
      ? 'Tính theo điểm Bảo vệ'
      : 'Tính theo điểm Đề cương';
  }

  canModifyGradeRow(d: Diem): boolean {
    if (this.isSelectedTopicClosedForGrading) return false;
    const matchesCurrentStage = this.isSelectedTopicPendingApproval
      ? d.loaiDiem === 'DE_CUONG'
      : d.loaiDiem === 'BAO_VE';
    if (!matchesCurrentStage) return false;
    if (this.authService.isAdminOrManager()) return true;
    const user = this.authService.getCurrentUser();
    return !!user && user.maDinhDanh === d.maGv;
  }

  startEdit(d: Diem): void {
    this.editingId = d.id;
    this.form.maGv = d.maGv;
    this.form.tenGv = d.tenGv;
    this.form.loaiDiem = d.loaiDiem;
    this.form.diemSo = d.diemSo;
    this.form.nhanXet = d.nhanXet || '';
    this.errorMsg = '';
    this.successMsg = '';
  }

  cancelEdit(): void {
    this.editingId = null;
    this.form.diemSo = 8.5;
    this.form.nhanXet = '';
  }

  deleteGrade(d: Diem): void {
    if (this.isSubmitting || !confirm(`Xóa phiếu điểm ${d.loaiDiem} của ${d.tenGv} (${d.diemSo} điểm)?`)) return;
    this.isSubmitting = true;
    this.errorMsg = '';
    this.successMsg = '';
    this.chamDiemService.xoaDiem(d.id)
      .pipe(finalize(() => { this.isSubmitting = false; }))
      .subscribe({
        next: () => {
          if (this.editingId === d.id) this.editingId = null;
          this.successMsg = 'Đã xóa phiếu điểm.';
          this.loadDiem();
        },
        error: (err) => this.errorMsg = err?.error?.message || 'Xóa phiếu điểm thất bại.'
      });
  }

  loadDiem(): void {
    if (!this.selectedMaDeTai) return;
    this.chamDiemService.getByDeTai(this.selectedMaDeTai).subscribe({
      next: (res) => { if (res.success && res.data) this.diemList = res.data; },
      error: () => this.diemList = []
    });
    this.chamDiemService.getTrungBinh(this.selectedMaDeTai, 'DE_CUONG').subscribe({
      next: (res) => { if (res.success && res.data) this.trungBinhDeCuong = res.data; },
      error: () => this.trungBinhDeCuong = null
    });
    this.chamDiemService.getTrungBinh(this.selectedMaDeTai, 'BAO_VE').subscribe({
      next: (res) => {
        if (res.success && res.data) {
          this.trungBinhBaoVe = res.data;
          this.trungBinh = res.data;
        }
      },
      error: () => {
        this.trungBinhBaoVe = null;
        this.trungBinh = null;
      }
    });
    this.taiLieuService.getHoSoStatus(this.selectedMaDeTai).subscribe({
      next: (res) => { if (res.success && res.data) this.hoSoStatus = res.data; },
      error: () => this.hoSoStatus = null
    });
    this.taiLieuService.getByDeTai(this.selectedMaDeTai).subscribe({
      next: (res) => { if (res.success && res.data) this.topicDocs = res.data; },
      error: () => this.topicDocs = []
    });
  }

  onDownloadTopicDoc(doc: TaiLieu): void {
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
        this.errorMsg = 'Không thể tải tài liệu đính kèm của đề tài.';
      }
    });
  }

  onSubmit(): void {
    if (this.isSubmitting || !this.selectedMaDeTai) return;
    if (!this.form.maGv?.trim() || !this.form.tenGv?.trim()) {
      this.errorMsg = 'Vui lòng chọn Giảng viên chấm điểm từ danh sách.';
      return;
    }
    if (this.editingId === null && this.existingGradeForSelected) {
      this.errorMsg = `Giảng viên ${this.form.maGv} đã chấm điểm ${this.form.loaiDiem} cho đề tài này rồi (${this.existingGradeForSelected.diemSo} điểm). Vui lòng dùng nút Sửa ở bảng kết quả nếu muốn cập nhật.`;
      return;
    }
    this.isSubmitting = true;
    this.errorMsg = '';
    this.successMsg = '';

    const request$ = this.editingId !== null
      ? this.chamDiemService.suaDiem(this.editingId, {
          loaiDiem: this.form.loaiDiem,
          diemSo: this.form.diemSo,
          nhanXet: this.form.nhanXet
        })
      : this.chamDiemService.nhapDiem({
          maDeTai: this.selectedMaDeTai,
          ...this.form
        });

    request$
      .pipe(finalize(() => { this.isSubmitting = false; }))
      .subscribe({
        next: () => {
          this.successMsg = this.editingId !== null ? 'Cập nhật phiếu điểm thành công!' : 'Lưu phiếu điểm thành công!';
          this.editingId = null;
          this.loadDiem();
        },
        error: (err) => this.errorMsg = err?.error?.message || 'Lưu điểm thất bại.'
      });
  }
}
