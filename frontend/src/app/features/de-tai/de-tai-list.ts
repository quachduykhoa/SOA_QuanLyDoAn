import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DeTaiService } from './services/de-tai.service';
import { AiService } from '../ai/services/ai.service';
import { UserService } from '../user/services/user.service';
import { TaiLieuService } from '../tai-lieu/services/tai-lieu.service';
import { HoiDongService } from '../hoi-dong/services/hoi-dong.service';
import { ChamDiemService } from '../cham-diem/services/cham-diem.service';
import { DotNckhService } from '../dot-nckh/services/dot-nckh.service';
import { AuthService } from '../../core/services/auth.service';
import { DeTai, DiemTrungBinh, DotNghienCuu, GiangVien, HoiDong, HoSoDeTaiStatus, SemanticSearchItem, TaoDeTaiRequest, ThanhVienDeTai } from '../../shared/models/api.model';

@Component({
  selector: 'app-de-tai-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './de-tai-list.html',
  styleUrl: './de-tai-list.css'
})
export class DeTaiListComponent implements OnInit {
  deTaiList: DeTai[] = [];
  semanticResults: SemanticSearchItem[] = [];
  filterStatus = '';
  scopeFilter: 'ALL' | 'MINE' | 'COMMUNITY' = 'ALL';
  searchText = '';
  searchMode: 'DEFAULT' | 'SEMANTIC' = 'DEFAULT';
  isSearching = false;
  currentPage = 0;
  totalPages = 0;
  totalElements = 0;

  giangVienList: GiangVien[] = [];
  linhVucOptions: string[] = [
    'Công nghệ thông tin',
    'Công nghệ phần mềm & IoT',
    'Trí tuệ nhân tạo',
    'Khoa học dữ liệu',
    'An toàn thông tin',
    'Mạng máy tính & Cloud',
    'Kinh tế & Quản trị',
    'Sư phạm & Giáo dục',
    'Khác'
  ];

  showCreateForm = false;
  editingTopic: { maDeTai: string; trangThai: string; tenDeTai: string; linhVuc: string; moTa: string; maGvhd: string; tenGvhd: string } | null = null;
  errorMsg = '';
  successMsg = '';

  myUnfinishedTopic: DeTai | null = null;
  myPendingTopic: DeTai | null = null;
  openPendingMaDeTai: string | null = null;
  pendingSearch = '';
  pendingList: ThanhVienDeTai[] = [];
  hoSoMap: Record<string, HoSoDeTaiStatus> = {};
  hoiDongList: HoiDong[] = [];
  deCuongAvgMap: Record<string, DiemTrungBinh> = {};
  baoVeAvgMap: Record<string, DiemTrungBinh> = {};
  activeDot: DotNghienCuu | null = null;
  dotList: DotNghienCuu[] = [];
  filterDot = '';

  newDeTai: TaoDeTaiRequest = {
    maDeTai: '',
    tenDeTai: '',
    moTa: '',
    linhVuc: 'Công nghệ thông tin',
    kinhPhiDuKien: 15000000,
    maSvChuNhiem: '',
    maGvhd: '',
    tenGvhd: '',
    soLuongToiDa: 3
  };

  constructor(
    private deTaiService: DeTaiService,
    private aiService: AiService,
    private userService: UserService,
    private taiLieuService: TaiLieuService,
    private hoiDongService: HoiDongService,
    private chamDiemService: ChamDiemService,
    private dotNckhService: DotNckhService,
    public authService: AuthService,
    private route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    this.dotNckhService.getActive().subscribe({
      next: (res) => { if (res.success) this.activeDot = res.data || null; },
      error: () => { this.activeDot = null; }
    });
    this.dotNckhService.getAll().subscribe({
      next: (res) => { if (res.success && res.data) this.dotList = res.data; },
      error: () => { this.dotList = []; }
    });
    if (this.authService.isLoggedIn()) {
      this.userService.getAllGiangVien().subscribe({
        next: (res) => {
          if (res.success && res.data) {
            this.giangVienList = res.data;
          }
        },
        error: () => {}
      });
      this.hoiDongService.getAll().subscribe({
        next: (res) => { if (res.success && res.data) this.hoiDongList = res.data; },
        error: () => { this.hoiDongList = []; }
      });
    }
    this.route.queryParams.subscribe(params => {
      if (params['q']) {
        this.searchText = params['q'];
      }
      if (params['mode'] === 'SEMANTIC') {
        this.searchMode = 'SEMANTIC';
      }
      this.refreshStudentTopicState();
      this.onSearch();
    });
  }

  get visibleDeTaiList(): DeTai[] {
    let items = this.deTaiList;
    if (this.filterDot) {
      items = items.filter(dt => dt.maDot === this.filterDot);
    }
    if (this.scopeFilter === 'ALL' || !this.authService.isLoggedIn()) {
      return items;
    }
    const maDinhDanh = this.authService.getCurrentUser()?.maDinhDanh;
    const isMine = (dt: DeTai) =>
      this.isTopicParticipant(dt) ||
      (!!maDinhDanh && !!dt.dangKyChoDuyetList?.some(p => p.maSv === maDinhDanh));
    return this.scopeFilter === 'MINE'
      ? items.filter(isMine)
      : items.filter(dt => !isMine(dt));
  }

  setScopeFilter(scope: 'ALL' | 'MINE' | 'COMMUNITY'): void {
    this.scopeFilter = scope;
  }

  onGvhdChange(): void {
    const selected = this.giangVienList.find(gv => gv.maGv === this.newDeTai.maGvhd);
    this.newDeTai.tenGvhd = selected ? selected.hoTen : '';
  }

  refreshStudentTopicState(): void {
    const user = this.authService.getCurrentUser();
    if (!user || user.vaiTro !== 'SINH_VIEN' || !user.maDinhDanh) {
      this.myUnfinishedTopic = null;
      this.myPendingTopic = null;
      return;
    }
    const maSv = user.maDinhDanh;
    this.deTaiService.getAll().subscribe({
      next: (res) => {
        if (!res.success || !res.data) return;
        const finished = new Set(['DA_NGHIEM_THU', 'DA_HUY']);
        this.myUnfinishedTopic = res.data.find(dt =>
          !finished.has(dt.trangThai) &&
          (dt.maSvChuNhiem === maSv || dt.thanhVienList?.some(tv => tv.maSv === maSv))
        ) || null;
        this.myPendingTopic = res.data.find(dt =>
          !finished.has(dt.trangThai) &&
          dt.dangKyChoDuyetList?.some(tv => tv.maSv === maSv)
        ) || null;
      }
    });
  }

  onSearch(page = 0): void {
    this.errorMsg = '';
    this.currentPage = page;

    if (this.searchMode === 'SEMANTIC' && this.searchText.trim()) {
      this.isSearching = true;
      this.aiService.semanticSearch(this.searchText.trim(), 'ALL', 15).subscribe({
        next: (res) => {
          this.isSearching = false;
          this.semanticResults = res.success && res.data ? res.data : [];
        },
        error: (err) => {
          this.isSearching = false;
          this.semanticResults = [];
          this.errorMsg = err?.error?.message || 'Tìm kiếm ngữ nghĩa thất bại.';
        }
      });
      return;
    }

    this.semanticResults = [];
    this.isSearching = true;
    this.deTaiService.timKiem(this.searchText, this.filterStatus, undefined, page, 20).subscribe({
      next: (res) => {
        this.isSearching = false;
        if (res.success && res.data) {
          this.deTaiList = res.data.content;
          this.totalPages = res.data.totalPages;
          this.totalElements = res.data.totalElements;
          this.loadTopicWorkflowStatuses(this.deTaiList);
        }
      },
      error: (err) => {
        this.isSearching = false;
        this.errorMsg = err?.error?.message || 'Không thể tải danh sách đề tài.';
      }
    });
  }

  loadTopicWorkflowStatuses(topics: DeTai[]): void {
    for (const dt of topics) {
      if (!dt.maDeTai || dt.trangThai === 'DA_HUY') continue;
      this.taiLieuService.getHoSoStatus(dt.maDeTai).subscribe({
        next: (st) => { if (st.success && st.data) this.hoSoMap[dt.maDeTai] = st.data; },
        error: () => {}
      });
      if (dt.trangThai === 'CHO_DUYET') {
        this.chamDiemService.getTrungBinh(dt.maDeTai, 'DE_CUONG').subscribe({
          next: (tb) => { if (tb.success && tb.data) this.deCuongAvgMap[dt.maDeTai] = tb.data; },
          error: () => {}
        });
      } else if (dt.trangThai === 'DA_DUYET' || dt.trangThai === 'DANG_THUC_HIEN' || dt.trangThai === 'CHO_NGHIEM_THU') {
        this.chamDiemService.getTrungBinh(dt.maDeTai, 'BAO_VE').subscribe({
          next: (tb) => { if (tb.success && tb.data) this.baoVeAvgMap[dt.maDeTai] = tb.data; },
          error: () => {}
        });
      }
    }
  }

  hasProposalSubmitted(maDeTai: string): boolean {
    return !!this.hoSoMap[maDeTai]?.hasThuyetMinh;
  }

  hasCompletedReportSubmitted(maDeTai: string): boolean {
    return !!this.hoSoMap[maDeTai]?.hasBaoCaoNghiemThu;
  }

  hasCouncilOfType(maDeTai: string, loaiHoiDong: 'DE_CUONG' | 'BAO_VE_CHINH_THUC'): boolean {
    return this.hoiDongList.some(hd =>
      hd.loaiHoiDong === loaiHoiDong &&
      (hd.deTaiList || hd.deTaiPhanCong || []).some(p => p.maDeTai === maDeTai)
    );
  }

  getOutlineAvg(maDeTai: string): DiemTrungBinh | undefined {
    const avg = this.deCuongAvgMap[maDeTai];
    return avg && avg.soLuongPhieuCham > 0 ? avg : undefined;
  }

  getDefenseAvg(maDeTai: string): DiemTrungBinh | undefined {
    const avg = this.baoVeAvgMap[maDeTai];
    return avg && avg.soLuongPhieuCham > 0 ? avg : undefined;
  }

  canManageOrStageCouncil(dt: DeTai, loaiHoiDong: 'DE_CUONG' | 'BAO_VE_CHINH_THUC'): boolean {
    if (this.canManageTopic(dt)) return true;
    const user = this.authService.getCurrentUser();
    if (!user || user.vaiTro !== 'GIANG_VIEN' || !user.maDinhDanh) return false;
    return this.hoiDongList.some(hd =>
      hd.loaiHoiDong === loaiHoiDong &&
      (hd.deTaiList || hd.deTaiPhanCong || []).some(p => p.maDeTai === dt.maDeTai) &&
      (hd.thanhVienList || hd.thanhVien || []).some(tv => tv.maGv === user.maDinhDanh)
    );
  }

  switchSearchMode(mode: 'DEFAULT' | 'SEMANTIC'): void {
    this.searchMode = mode;
    if (mode === 'DEFAULT' || this.searchText.trim()) {
      this.onSearch(0);
    }
  }

  canManageTopic(dt: DeTai): boolean {
    const user = this.authService.getCurrentUser();
    if (!user) return false;
    if (user.vaiTro === 'ADMIN' || user.vaiTro === 'QUAN_LY') return true;
    return user.vaiTro === 'GIANG_VIEN' && user.maDinhDanh === dt.maGvhd;
  }

  isTopicParticipant(dt: DeTai): boolean {
    const user = this.authService.getCurrentUser();
    if (!user) return false;
    if (user.vaiTro === 'ADMIN' || user.vaiTro === 'QUAN_LY') return true;
    if (user.vaiTro === 'GIANG_VIEN' && user.maDinhDanh === dt.maGvhd) return true;
    return user.maDinhDanh ? dt.thanhVienList?.some(tv => tv.maSv === user.maDinhDanh) ?? false : false;
  }

  canAccessTaskAndChat(dt: DeTai): boolean {
    const approved = new Set(['DA_DUYET', 'DANG_THUC_HIEN', 'CHO_NGHIEM_THU', 'DA_NGHIEM_THU']);
    return this.isTopicParticipant(dt) && approved.has(dt.trangThai);
  }

  hasCompleteTopicInfo(dt: DeTai): boolean {
    return !!(
      dt.tenDeTai?.trim() &&
      dt.linhVuc?.trim() &&
      dt.moTa?.trim() &&
      dt.maGvhd?.trim() &&
      dt.tenGvhd?.trim() &&
      Number(dt.kinhPhiDuKien) > 0 &&
      Number(dt.soLuongToiDa) >= 1
    );
  }

  canApproveMembers(dt: DeTai): boolean {
    if (this.canManageTopic(dt)) return true;
    const user = this.authService.getCurrentUser();
    if (!user || user.vaiTro !== 'SINH_VIEN' || !user.maDinhDanh) return false;
    if (user.maDinhDanh === dt.maSvChuNhiem) return true;
    return !!dt.thanhVienList?.some(tv =>
      tv.maSv === user.maDinhDanh && (tv.vaiTroThanhVien === 'DAI_DIEN' || tv.vaiTroThanhVien === 'CHU_NHIEM')
    );
  }

  canCancelTopic(dt: DeTai): boolean {
    if (dt.trangThai === 'DA_HUY' || dt.trangThai === 'DA_NGHIEM_THU' || dt.trangThai === 'CHO_HUY' || dt.trangThai === 'TU_CHOI') {
      return false;
    }
    if (this.canManageTopic(dt)) return true;
    return dt.trangThai === 'CHO_DUYET' && this.canApproveMembers(dt);
  }

  canUndoCancelTopic(dt: DeTai): boolean {
    return dt.trangThai === 'CHO_HUY' && this.canApproveMembers(dt);
  }

  canDeleteTopic(dt: DeTai): boolean {
    if (dt.trangThai === 'DA_HUY' || dt.trangThai === 'TU_CHOI') {
      return this.canApproveMembers(dt);
    }
    const role = this.authService.getRole();
    return role === 'ADMIN' || role === 'QUAN_LY';
  }

  getMyPendingRegistration(dt: DeTai): ThanhVienDeTai | null {
    const user = this.authService.getCurrentUser();
    if (!user || user.vaiTro !== 'SINH_VIEN' || !user.maDinhDanh) return null;
    return dt.dangKyChoDuyetList?.find(tv => tv.maSv === user.maDinhDanh) || null;
  }

  getMyWithdrawableRegistration(dt: DeTai): ThanhVienDeTai | null {
    const user = this.authService.getCurrentUser();
    if (!user || user.vaiTro !== 'SINH_VIEN' || !user.maDinhDanh) return null;
    const confirmed = dt.thanhVienList?.find(tv =>
      tv.maSv === user.maDinhDanh && tv.vaiTroThanhVien !== 'DAI_DIEN' && tv.vaiTroThanhVien !== 'CHU_NHIEM'
    );
    if (!confirmed) return null;
    if (confirmed.rutHenLuc) return confirmed;
    if (dt.trangThai !== 'CHO_DUYET') return null;
    if (this.activeDot && (!dt.maDot || dt.maDot === this.activeDot.maDot) && !this.activeDot.choPhepDangKy) {
      return null;
    }
    return confirmed;
  }

  formatRemaining(isoTime?: string): string {
    if (!isoTime) return '';
    const diffMs = new Date(isoTime).getTime() - Date.now();
    if (isNaN(diffMs) || diffMs <= 0) return 'Sắp hoàn tất';
    const totalMinutes = Math.ceil(diffMs / 60000);
    const hours = Math.floor(totalMinutes / 60);
    const mins = totalMinutes % 60;
    return hours > 0 ? `còn ${hours}g ${mins}p` : `còn ${mins}p`;
  }

  canRegisterForTopic(dt: DeTai): boolean {
    if (!this.authService.isLoggedIn() || this.authService.getRole() !== 'SINH_VIEN') return false;
    if (this.myUnfinishedTopic || this.myPendingTopic) return false;
    if (this.isTopicParticipant(dt)) return false;
    if (!this.hasCompleteTopicInfo(dt)) return false;
    const openStatuses = new Set(['CHO_DUYET', 'DA_DUYET', 'DANG_THUC_HIEN']);
    return openStatuses.has(dt.trangThai) && dt.soLuongHienTai < dt.soLuongToiDa;
  }

  private hasValidMaDeTai(maDeTai: string): boolean {
    if (maDeTai && maDeTai.trim()) return true;
    this.errorMsg = 'Đề tài này thiếu mã đề tài hợp lệ nên không thể thao tác. Vui lòng tải lại trang.';
    return false;
  }

  togglePendingPanel(dt: DeTai): void {
    if (!this.hasValidMaDeTai(dt.maDeTai)) return;
    if (this.openPendingMaDeTai === dt.maDeTai) {
      this.openPendingMaDeTai = null;
      this.pendingList = [];
      return;
    }
    this.openPendingMaDeTai = dt.maDeTai;
    this.pendingSearch = '';
    this.searchPending(dt.maDeTai);
  }

  searchPending(maDeTai: string): void {
    this.deTaiService.getDangKyChoDuyet(maDeTai, this.pendingSearch).subscribe({
      next: (res) => {
        this.pendingList = res.success && res.data ? res.data : [];
      },
      error: (err) => {
        this.errorMsg = err?.error?.message || 'Không thể tải danh sách sinh viên chờ duyệt.';
      }
    });
  }

  onDuyetThanhVien(maDeTai: string, dangKyId: number, chapNhan: boolean): void {
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.duyetThanhVien(maDeTai, dangKyId, chapNhan).subscribe({
      next: (res) => {
        this.successMsg = res.message || (chapNhan ? 'Đã duyệt thành viên vào nhóm.' : 'Đã từ chối yêu cầu tham gia.');
        this.searchPending(maDeTai);
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => {
        this.errorMsg = err?.error?.message || 'Xử lý duyệt thành viên thất bại.';
      }
    });
  }

  onNghiemThu(maDeTai: string): void {
    if (!this.hasValidMaDeTai(maDeTai)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.nghiemThu(maDeTai).subscribe({
      next: () => {
        this.successMsg = `Đề tài ${maDeTai} đã hoàn thành bảo vệ và nghiệm thu!`;
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => {
        this.errorMsg = err?.error?.message || 'Chưa thể nghiệm thu đề tài.';
      }
    });
  }

  onPhanCongDaiDien(maDeTai: string, maSv: string): void {
    if (!this.hasValidMaDeTai(maDeTai)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.phanCongDaiDien(maDeTai, maSv).subscribe({
      next: () => {
        this.successMsg = `Đã phân công sinh viên ${maSv} làm đại diện nhóm đề tài ${maDeTai}`;
        this.onSearch(this.currentPage);
      },
      error: (err) => {
        this.errorMsg = err?.error?.message || 'Không thể phân công đại diện nhóm.';
      }
    });
  }

  onKickThanhVien(maDeTai: string, tv: ThanhVienDeTai): void {
    if (!this.hasValidMaDeTai(maDeTai)) return;
    if (!confirm(`Bạn có chắc muốn xóa sinh viên ${tv.hoTen} (${tv.maSv}) khỏi nhóm đề tài ${maDeTai}?`)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.kickThanhVien(maDeTai, tv.id).subscribe({
      next: () => {
        this.successMsg = `Đã xóa sinh viên ${tv.hoTen} (${tv.maSv}) khỏi nhóm ${maDeTai}.`;
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => {
        this.errorMsg = err?.error?.message || 'Không thể xóa thành viên khỏi nhóm.';
      }
    });
  }

  openEditTopic(dt: DeTai): void {
    if (!this.hasValidMaDeTai(dt.maDeTai)) return;
    this.editingTopic = {
      maDeTai: dt.maDeTai,
      trangThai: dt.trangThai,
      tenDeTai: dt.tenDeTai,
      linhVuc: dt.linhVuc || this.linhVucOptions[0],
      moTa: dt.moTa || '',
      maGvhd: dt.maGvhd || '',
      tenGvhd: dt.tenGvhd || ''
    };
  }

  onEditGvhdChange(): void {
    if (!this.editingTopic) return;
    const selected = this.giangVienList.find(gv => gv.maGv === this.editingTopic!.maGvhd);
    this.editingTopic.tenGvhd = selected ? selected.hoTen : '';
  }

  saveEditTopic(): void {
    if (!this.editingTopic || !this.editingTopic.tenDeTai.trim()) {
      this.errorMsg = 'Tên đề tài không được để trống.';
      return;
    }
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.update(this.editingTopic.maDeTai, {
      tenDeTai: this.editingTopic.tenDeTai.trim(),
      linhVuc: this.editingTopic.linhVuc,
      moTa: this.editingTopic.moTa,
      maGvhd: this.editingTopic.maGvhd,
      tenGvhd: this.editingTopic.tenGvhd
    }).subscribe({
      next: () => {
        this.successMsg = `Đã cập nhật thông tin đề tài ${this.editingTopic?.maDeTai}.`;
        this.editingTopic = null;
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => {
        this.errorMsg = err?.error?.message || 'Cập nhật đề tài thất bại.';
      }
    });
  }

  onCreate(): void {
    this.errorMsg = '';
    this.successMsg = '';
    if (!this.newDeTai.tenDeTai?.trim() || !this.newDeTai.linhVuc?.trim()
        || !this.newDeTai.moTa?.trim() || !this.newDeTai.maGvhd?.trim()
        || !this.newDeTai.kinhPhiDuKien || this.newDeTai.kinhPhiDuKien <= 0
        || !this.newDeTai.soLuongToiDa || this.newDeTai.soLuongToiDa < 1) {
      this.errorMsg = 'Vui lòng điền đầy đủ thông tin đề tài (Tên, Lĩnh vực, Mô tả, Giảng viên hướng dẫn, Kinh phí > 0 và Sĩ số >= 1) trước khi đăng ký.';
      return;
    }
    const user = this.authService.getCurrentUser();
    if (user?.vaiTro === 'SINH_VIEN' && user.maDinhDanh) {
      this.newDeTai.maSvChuNhiem = user.maDinhDanh;
    }
    this.deTaiService.create({ ...this.newDeTai, maDeTai: '' }).subscribe({
      next: (res) => {
        const createdCode = res.data?.maDeTai || '';
        this.successMsg = `Tạo đề tài mới thành công${createdCode ? ' (Mã: ' + createdCode + ')' : ''}!`;
        this.showCreateForm = false;
        this.newDeTai.tenDeTai = '';
        this.newDeTai.moTa = '';
        this.refreshStudentTopicState();
        this.onSearch(0);
      },
      error: (err) => {
        this.errorMsg = err?.error?.message || 'Tạo đề tài thất bại.';
      }
    });
  }

  toggleCreateForm(): void {
    this.showCreateForm = !this.showCreateForm;
    if (this.showCreateForm) {
      const user = this.authService.getCurrentUser();
      if (user?.vaiTro === 'SINH_VIEN' && user.maDinhDanh) {
        this.newDeTai.maSvChuNhiem = user.maDinhDanh;
      } else if (user?.vaiTro === 'GIANG_VIEN' && user.maDinhDanh) {
        this.newDeTai.maGvhd = user.maDinhDanh;
        this.newDeTai.tenGvhd = user.hoTen || '';
      }
    }
  }

  onDuyet(maDeTai: string): void {
    if (!this.hasValidMaDeTai(maDeTai)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.xetDuyetThuyetMinh(maDeTai, true).subscribe({
      next: (res) => {
        this.successMsg = res.message || `Đã chấp nhận đề tài ${maDeTai} theo thuyết minh.`;
        this.onSearch(this.currentPage);
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Lỗi duyệt đề tài.'
    });
  }

  onTuChoi(maDeTai: string): void {
    if (!this.hasValidMaDeTai(maDeTai)) return;
    const lyDo = prompt(`Nhập lý do KHÔNG CHẤP NHẬN đề tài ${maDeTai}:`, 'Thuyết minh chưa đạt yêu cầu hội đồng');
    if (lyDo === null) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.xetDuyetThuyetMinh(maDeTai, false, lyDo.trim()).subscribe({
      next: (res) => {
        this.successMsg = res.message || `Đã từ chối đề tài ${maDeTai}.`;
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Lỗi xử lý từ chối đề tài.'
    });
  }

  onNopBaoCaoNghiemThu(maDeTai: string): void {
    if (!this.hasValidMaDeTai(maDeTai)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.nopBaoCaoNghiemThu(maDeTai).subscribe({
      next: (res) => {
        this.successMsg = res.message || `Đã chuyển đề tài ${maDeTai} sang trạng thái CHO_NGHIEM_THU.`;
        this.onSearch(this.currentPage);
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể gửi báo cáo hoàn thành.'
    });
  }

  onHuy(dt: DeTai): void {
    if (!this.hasValidMaDeTai(dt.maDeTai)) return;
    const isPending = dt.trangThai === 'CHO_DUYET';
    const confirmMsg = isPending
      ? `Đề tài ${dt.maDeTai} chưa được duyệt nên sẽ được HỦY NGAY LẬP TỨC (không cần chờ hết 24 giờ). Tiếp tục?`
      : `Đề tài ${dt.maDeTai} đã được duyệt nên sẽ chuyển sang chờ hủy và chính thức hủy sau 24 giờ (bạn vẫn có thể bấm "Bỏ hủy" trong vòng 24h để giữ nguyên đề tài). Tiếp tục?`;
    if (!confirm(confirmMsg)) {
      return;
    }
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.huy(dt.maDeTai).subscribe({
      next: (res) => {
        this.successMsg = res.message || (isPending
          ? `Đã hủy đề tài ${dt.maDeTai} thành công.`
          : `Đã đặt lịch hủy đề tài ${dt.maDeTai} sau 24 giờ.`);
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Lỗi hủy đề tài.'
    });
  }

  onBoHuy(maDeTai: string): void {
    if (!this.hasValidMaDeTai(maDeTai)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.boHuy(maDeTai).subscribe({
      next: () => {
        this.successMsg = `Đã bỏ thao tác hủy — đề tài ${maDeTai} đã được khôi phục nguyên vẹn!`;
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể bỏ hủy đề tài.'
    });
  }

  onDeleteTopic(dt: DeTai): void {
    if (!this.hasValidMaDeTai(dt.maDeTai)) return;
    if (!confirm(`Bạn có chắc muốn XÓA VĨNH VIỄN đề tài ${dt.maDeTai} khỏi hệ thống? Thao tác này không thể khôi phục.`)) {
      return;
    }
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.delete(dt.maDeTai).subscribe({
      next: (res) => {
        this.successMsg = res.message || `Đã xóa đề tài ${dt.maDeTai} khỏi hệ thống.`;
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể xóa đề tài.'
    });
  }

  onHuyXinThamGia(maDeTai: string, dangKyId: number): void {
    if (!confirm(`Hủy yêu cầu xin tham gia đề tài ${maDeTai}?`)) return;
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.huyDangKy(dangKyId).subscribe({
      next: () => {
        this.successMsg = `Đã hủy yêu cầu xin tham gia đề tài ${maDeTai}.`;
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể hủy yêu cầu xin tham gia.'
    });
  }

  onYeuCauRut(maDeTai: string, dangKyId: number): void {
    if (!confirm(`Bạn muốn rời khỏi nhóm đề tài ${maDeTai}? Yêu cầu sẽ có hiệu lực sau 3 giờ (trong 3 giờ bạn vẫn có thể bấm "Bỏ rời nhóm" để giữ nguyên).`)) {
      return;
    }
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.yeuCauRut(dangKyId).subscribe({
      next: () => {
        this.successMsg = `Đã gửi yêu cầu rời nhóm đề tài ${maDeTai} (tự hoàn tất sau 3 giờ). Bạn có thể bấm "Bỏ rời nhóm" nếu đổi ý.`;
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể gửi yêu cầu rời nhóm.'
    });
  }

  onBoRut(maDeTai: string, dangKyId: number): void {
    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.boRut(dangKyId).subscribe({
      next: () => {
        this.successMsg = `Đã hủy thao tác rời nhóm khỏi đề tài ${maDeTai} — tư cách thành viên vẫn còn nguyên vẹn!`;
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => this.errorMsg = err?.error?.message || 'Không thể bỏ thao tác rời nhóm.'
    });
  }

  onDangKy(maDeTai: string): void {
    if (!this.hasValidMaDeTai(maDeTai)) return;
    const user = this.authService.getCurrentUser();
    const maSv = user?.maDinhDanh || prompt('Nhập Mã Sinh Viên đăng ký tham gia:');
    if (!maSv) return;

    this.errorMsg = '';
    this.successMsg = '';
    this.deTaiService.dangKy({ maDeTai, maSv }).subscribe({
      next: () => {
        this.successMsg = `Đã gửi yêu cầu tham gia đề tài ${maDeTai}. Vui lòng chờ GVHD hoặc người đại diện nhóm duyệt!`;
        this.refreshStudentTopicState();
        this.onSearch(this.currentPage);
      },
      error: (err) => {
        this.errorMsg = err?.error?.message || 'Đăng ký đề tài thất bại.';
      }
    });
  }
}
