package com.soa.detai.service;

import com.soa.common.util.TopicAuthUtils;
import com.soa.detai.client.CouncilClient;
import com.soa.detai.client.GradingClient;
import com.soa.detai.client.StorageClient;
import com.soa.detai.client.UserClient;
import com.soa.detai.dto.DeTaiDTOs.*;
import com.soa.detai.entity.DangKy;
import com.soa.detai.entity.DeTai;
import com.soa.detai.helper.DeTaiMapperHelper;
import com.soa.detai.helper.DeTaiRuleHelper;
import com.soa.detai.repository.DangKyRepository;
import com.soa.detai.repository.DeTaiRepository;
import com.soa.detai.repository.DotNghienCuuRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class DeTaiService {

    private static final Logger log = LoggerFactory.getLogger(DeTaiService.class);

    private final DeTaiRepository deTaiRepo;
    private final DangKyRepository dangKyRepo;
    private final NotificationEventPublisher notificationPublisher;
    private final DeTaiRuleHelper ruleHelper;
    private final DeTaiMapperHelper mapperHelper;

    @Autowired(required = false)
    private CacheManager cacheManager;

    @Autowired
    public DeTaiService(DeTaiRepository deTaiRepo,
                        DangKyRepository dangKyRepo,
                        DeTaiRuleHelper ruleHelper,
                        DeTaiMapperHelper mapperHelper,
                        @Autowired(required = false) NotificationEventPublisher notificationPublisher) {
        this.deTaiRepo = deTaiRepo;
        this.dangKyRepo = dangKyRepo;
        this.ruleHelper = ruleHelper;
        this.mapperHelper = mapperHelper;
        this.notificationPublisher = notificationPublisher;
    }

    public DeTaiService(DeTaiRepository deTaiRepo,
                        DangKyRepository dangKyRepo,
                        UserClient userClient,
                        GradingClient gradingClient,
                        StorageClient storageClient,
                        CouncilClient councilClient,
                        DotNghienCuuRepository dotRepo,
                        NotificationEventPublisher notificationPublisher) {
        this(deTaiRepo, dangKyRepo,
                new DeTaiRuleHelper(deTaiRepo, dangKyRepo, userClient,
                        gradingClient, storageClient, councilClient, dotRepo),
                new DeTaiMapperHelper(dangKyRepo, userClient, dotRepo),
                notificationPublisher);
    }

    @Cacheable(value = "danhSachDeTai", key = "(#trangThai != null ? #trangThai.trim().toUpperCase() : 'ALL') + '_' + (#maKhoa != null && !#maKhoa.isBlank() ? #maKhoa.trim().toUpperCase() : 'ALL') + '_' + (#authRole != null && !#authRole.isBlank() ? 'AUTH' : 'PUB')")
    public List<DeTaiDTO> getAllDeTai(String trangThai, String maKhoa, String authRole) {
        List<DeTai> list = ruleHelper.fetchTopicsByFilter(trangThai, maKhoa);
        return mapperHelper.toDtoList(list, !TopicAuthUtils.isBlank(authRole));
    }

    public PageResult<DeTaiDTO> timKiemDeTai(String q, String trangThai, String linhVuc,
                                             String maKhoa, int page, int size, String authRole) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        Page<DeTai> dbPage = deTaiRepo.findAll(
                mapperHelper.buildSearchSpec(q, trangThai, linhVuc, maKhoa),
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "ngayTao")));
        List<DeTaiDTO> content = mapperHelper.toDtoList(dbPage.getContent(), !TopicAuthUtils.isBlank(authRole));
        return new PageResult<>(content, safePage, safeSize, dbPage.getTotalElements(), dbPage.getTotalPages());
    }

    public DeTaiDTO getDeTaiByMa(String maDeTai) {
        return mapperHelper.toDto(ruleHelper.findTopicOrThrow(maDeTai));
    }

    public List<ThanhVienDeTaiDTO> getThanhVienDeTai(String maDeTai) {
        ruleHelper.findTopicOrThrow(maDeTai);
        return mapperHelper.mapMembers(dangKyRepo.findByMaDeTai(maDeTai), "XAC_NHAN", null);
    }

    public List<DeTaiDTO> getDeTaiCuaToi(String maDinhDanh, String role) {
        if ("ADMIN".equals(role) || "QUAN_LY".equals(role)) return getAllDeTai(null, null, role);
        if (TopicAuthUtils.isBlank(maDinhDanh)) return List.of();
        List<DeTai> list = "GIANG_VIEN".equals(role)
                ? deTaiRepo.findByMaGvhd(maDinhDanh)
                : ruleHelper.fetchStudentTopics(maDinhDanh);
        return mapperHelper.toDtoList(list, true);
    }

    public List<ThanhVienDeTaiDTO> getDanhSachChoDuyet(String maDeTai, String q,
                                                       String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        ruleHelper.requireCanManageTopic(dt, role, maUser,
                "Chỉ giảng viên hướng dẫn hoặc người đại diện nhóm mới có quyền xem danh sách chờ duyệt");
        List<ThanhVienDeTaiDTO> pending = mapperHelper.mapMembers(
                dangKyRepo.findByMaDeTai(maDeTai), "CHO_DUYET", null);
        return mapperHelper.filterPendingMembers(pending, q);
    }

    public Map<String, Object> getNhanSuKhaDung(String loaiDeTai, String authRole) {
        return mapperHelper.findAvailablePeople(loaiDeTai, authRole, deTaiRepo.findAll());
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO createDeTai(TaoDeTaiRequest req, String role, String maUser, String maKhoa) {
        ruleHelper.requireNotAdminForCreate(role);
        String maSv = ruleHelper.resolveLeaderForCreate(req, role, maUser);
        String maGvhd = ruleHelper.resolveAdvisorForCreate(req, role, maUser);
        int maxMembers = (req != null && req.soLuongToiDa() != null)
                ? req.soLuongToiDa() : DeTaiRuleHelper.MAX_MEMBERS_QNU;
        double budget = (req != null && req.kinhPhiDuKien() != null) ? req.kinhPhiDuKien() : 15000000.0;

        ruleHelper.validateCreateInput(req, maGvhd, budget, maxMembers);
        String maDeTai = ruleHelper.resolveNewTopicCode(req.maDeTai());
        String maDot = ruleHelper.resolveOpenCycleCode(req.maDot());
        String loaiDeTai = ruleHelper.resolveTopicType(req.loaiDeTai(), role);
        String khoa = ruleHelper.resolveFaculty(req.maKhoa(), maKhoa);

        ruleHelper.checkAdvisorQuota(maGvhd, loaiDeTai, maDot, null);
        if (maSv != null) ruleHelper.checkStudentCanRegister(maSv, null, Optional.empty());

        DeTai topic = mapperHelper.buildNewTopic(
                maDeTai, maDot, loaiDeTai, maSv, maGvhd, khoa, budget, maxMembers, req);
        DeTai saved = deTaiRepo.save(topic);
        if (maSv != null) {
            dangKyRepo.save(mapperHelper.buildRegistration(
                    null, saved.getMaDeTai(), maSv, "CHU_NHIEM", "XAC_NHAN"));
        }
        return mapperHelper.toDto(saved);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO updateDeTai(String maDeTai, TaoDeTaiRequest req, String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        ruleHelper.checkCanUpdate(dt, role, maUser);
        mapperHelper.applyTopicUpdates(dt, req, ruleHelper);
        return mapperHelper.toDto(deTaiRepo.save(dt));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public void deleteDeTai(String maDeTai, String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        ruleHelper.checkCanDelete(dt, role, maUser);
        dangKyRepo.deleteByMaDeTai(maDeTai);
        deTaiRepo.delete(dt);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO xetDuyetThuyetMinh(String maDeTai, boolean chapNhan, String lyDo,
                                       String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        double avg = ruleHelper.tinhDiemHoiDong(
                dt, "CHAM_DE_CUONG", "DE_CUONG", "DE_CUONG", "Đề cương", role, maUser);
        ruleHelper.applyReviewDecision(dt, chapNhan, lyDo, avg);
        DeTai saved = deTaiRepo.save(dt);
        notifyLeader(dt, ruleHelper.reviewTitle(maDeTai, chapNhan),
                ruleHelper.reviewContent(chapNhan, avg, saved.getLyDoTuChoi()));
        return mapperHelper.toDto(saved);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO nopBaoCaoNghiemThu(String maDeTai, String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        ruleHelper.checkCanSubmitReport(dt, role, maUser);
        dt.setTrangThai("CHO_NGHIEM_THU");
        return mapperHelper.toDto(deTaiRepo.save(dt));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO nghiemThuDeTai(String maDeTai, String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        double avg = ruleHelper.tinhDiemHoiDong(
                dt, "CHAM_NGHIEM_THU", "BAO_VE_CHINH_THUC", "BAO_VE", "Bảo vệ", role, maUser);
        ruleHelper.checkPassingDefense(avg);
        dt.setTrangThai("DA_NGHIEM_THU");
        DeTai saved = deTaiRepo.save(dt);
        notifyLeader(dt, "Đề tài " + maDeTai + " đã hoàn thành nghiệm thu",
                "Chúc mừng! Đề tài đã được nghiệm thu thành công với ĐTB Bảo vệ " + avg + ".");
        return mapperHelper.toDto(saved);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO huyDeTai(String maDeTai, String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        ruleHelper.checkCanCancelTopic(dt, role, maUser);
        ruleHelper.xuLyHuyDeTai(dt);
        return mapperHelper.toDto(deTaiRepo.save(dt));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO boHuyDeTai(String maDeTai, String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        ruleHelper.restoreFromCancel(dt, role, maUser);
        return mapperHelper.toDto(deTaiRepo.save(dt));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO giaHanDeTai(String maDeTai, String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        ruleHelper.checkCanExtend(dt);
        dt.setTrangThai("DANG_THUC_HIEN");
        return mapperHelper.toDto(deTaiRepo.save(dt));
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void xuLyHuyDeTaiTheoLich() {
        List<DeTai> dueTopics = deTaiRepo.findByTrangThaiAndHuyHenLucLessThanEqual(
                "CHO_HUY", LocalDateTime.now());
        if (dueTopics.isEmpty()) return;
        for (DeTai dt : dueTopics) {
            dt.setTrangThai("DA_HUY");
            dt.setHuyHenLuc(null);
            deTaiRepo.save(dt);
            log.info("Đã tự động hoàn tất hủy đề tài {} sau 24h", dt.getMaDeTai());
        }
        xoaCacheDeTaiSauLuu();
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO phanCongDaiDien(String maDeTai, String maSv, String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        ruleHelper.checkCanAssignRep(dt, maSv, role, maUser);
        ruleHelper.chuyenQuyenDaiDien(dt, dangKyRepo.findByMaDeTai(maDeTai), maSv);
        return mapperHelper.toDto(deTaiRepo.save(dt));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DangKyDTO dangKyDeTai(DangKyRequest req) {
        ruleHelper.validateRegisterRequest(req);
        String maDeTai = req.maDeTai().trim();
        String maSv = req.maSv().trim();
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        ruleHelper.checkCycleWindow(ruleHelper.findCycleForTopic(dt), "DANG_KY");
        ruleHelper.kiemTraMoDangKy(dt);

        Optional<DangKy> existing = dangKyRepo.findByMaSvAndMaDeTai(maSv, maDeTai);
        ruleHelper.checkStudentCanRegister(maSv, maDeTai, existing);
        DangKy saved = dangKyRepo.save(mapperHelper.buildRegistration(
                existing.orElse(null), maDeTai, maSv, "THANH_VIEN", "CHO_DUYET"));
        return new DangKyDTO(saved.getId(), saved.getMaDeTai(), saved.getMaSv(),
                saved.getVaiTroThanhVien(), saved.getTrangThai(), saved.getNgayDangKy());
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO duyetThanhVien(String maDeTai, Long dangKyId, boolean chapNhan,
                                   String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        ruleHelper.checkCycleWindow(ruleHelper.findCycleForTopic(dt), "DANG_KY");
        ruleHelper.requireCanManageTopic(dt, role, maUser,
                "Chỉ giảng viên hướng dẫn hoặc người đại diện nhóm mới có quyền duyệt thành viên vào nhóm");
        DangKy dk = ruleHelper.findRegistrationInTopic(maDeTai, dangKyId,
                "Không tìm thấy yêu cầu đăng ký: ", "Yêu cầu đăng ký không thuộc đề tài ");
        ruleHelper.applyMemberApproval(dt, dk, chapNhan);
        if (chapNhan) deTaiRepo.save(dt);
        dangKyRepo.save(dk);
        return mapperHelper.toDto(dt);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DeTaiDTO kickThanhVien(String maDeTai, Long dangKyId, String role, String maUser) {
        DeTai dt = ruleHelper.findTopicOrThrow(maDeTai);
        ruleHelper.requireCanManageTopic(dt, role, maUser,
                "Chỉ giảng viên hướng dẫn hoặc người đại diện nhóm mới có quyền xóa thành viên khỏi nhóm");
        DangKy dk = ruleHelper.findRegistrationInTopic(maDeTai, dangKyId,
                "Không tìm thấy thành viên đăng ký: ", "Thành viên không thuộc đề tài ");
        ruleHelper.checkCanKickMember(dk);
        ruleHelper.giamSoLuongThanhVien(dt, dk);
        dangKyRepo.delete(dk);
        return mapperHelper.toDto(dt);
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public void huyDangKy(Long id, String role, String maSv) {
        DangKy dk = dangKyRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lượt đăng ký: " + id));
        DeTai dt = deTaiRepo.findByMaDeTai(dk.getMaDeTai()).orElse(null);
        ruleHelper.checkCanCancelRegistration(dk, dt, role, maSv);
        ruleHelper.giamSoLuongThanhVien(dt, dk);
        dangKyRepo.delete(dk);
    }

    private void notifyLeader(DeTai dt, String title, String content) {
        if (notificationPublisher != null && !TopicAuthUtils.isBlank(dt.getMaSvChuNhiem())) {
            notificationPublisher.publish(dt.getMaSvChuNhiem(), title, content);
        }
    }

    private void xoaCacheDeTaiSauLuu() {
        if (cacheManager == null) return;
        Cache cache = cacheManager.getCache("danhSachDeTai");
        if (cache == null) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cache.clear();
                }
            });
        } else {
            cache.clear();
        }
    }
}
