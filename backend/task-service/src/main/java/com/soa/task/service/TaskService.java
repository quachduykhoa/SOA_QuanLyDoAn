package com.soa.task.service;

import com.soa.task.client.DeTaiClient;
import com.soa.task.dto.ApiResponse;
import com.soa.task.dto.TaskDTOs.*;
import com.soa.task.entity.BinhLuanCongViec;
import com.soa.task.entity.CongViec;
import com.soa.task.repository.BinhLuanRepository;
import com.soa.task.repository.CongViecRepository;
import com.soa.task.service.interfaces.ITaskService;
import feign.FeignException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class TaskService implements ITaskService {

    private static final Set<String> VALID_COLUMNS = Set.of("CAN_LAM", "DANG_LAM", "CHO_DUYET", "HOAN_THANH");
    private static final Set<String> VALID_PRIORITIES = Set.of("THAP", "TRUNG_BINH", "CAO");
    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN", "QUAN_LY");
    private static final Set<String> APPROVED_TOPIC_STATUSES = Set.of("DA_DUYET", "DANG_THUC_HIEN", "CHO_NGHIEM_THU", "DA_NGHIEM_THU");

    private final CongViecRepository congViecRepository;
    private final BinhLuanRepository binhLuanRepository;
    private final DeTaiClient deTaiClient;

    public TaskService(CongViecRepository congViecRepository,
                       BinhLuanRepository binhLuanRepository,
                       DeTaiClient deTaiClient) {
        this.congViecRepository = congViecRepository;
        this.binhLuanRepository = binhLuanRepository;
        this.deTaiClient = deTaiClient;
    }

    private DeTaiClientDTO layDeTai(String maDeTai) {
        if (maDeTai == null || maDeTai.isBlank()) {
            throw new IllegalArgumentException("Mã đề tài không được để trống");
        }
        try {
            ApiResponse<DeTaiClientDTO> res = deTaiClient.getDeTaiByMa(maDeTai);
            if (res == null || res.getData() == null) {
                throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
            }
            return res.getData();
        } catch (FeignException.NotFound e) {
            throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối đến detai-service: " + e.getMessage());
        }
    }

    private boolean laThanhVienDeTai(DeTaiClientDTO dt, String authRole, String authMaDinhDanh) {
        if ("GIANG_VIEN".equals(authRole) && authMaDinhDanh.equals(dt.getMaGvhd())) {
            return true;
        }
        if (!"SINH_VIEN".equals(authRole)) {
            return false;
        }
        if (authMaDinhDanh.equals(dt.getMaSvChuNhiem())) {
            return true;
        }
        return dt.getThanhVienList() != null
                && dt.getThanhVienList().stream().anyMatch(tv -> authMaDinhDanh.equals(tv.getMaSv()));
    }

    private DeTaiClientDTO verifyParticipantAndFetchTopic(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTaiClientDTO dt = layDeTai(maDeTai);
        if (dt.getTrangThai() == null || !APPROVED_TOPIC_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa được duyệt nên chưa thể sử dụng bảng công việc (Task).");
        }
        if (authRole != null && ADMIN_ROLES.contains(authRole)) {
            return dt;
        }
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            throw new SecurityException("Bạn cần đăng nhập để truy cập bảng công việc của đề tài");
        }
        if (!laThanhVienDeTai(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ thành viên nhóm đề tài và giảng viên hướng dẫn mới có quyền truy cập bảng công việc này");
        }
        return dt;
    }

    private String resolveMemberName(DeTaiClientDTO dt, String maSv, String providedName) {
        if (providedName != null && !providedName.isBlank()) {
            return providedName.trim();
        }
        if (maSv != null && dt != null && dt.getThanhVienList() != null) {
            return dt.getThanhVienList().stream()
                    .filter(tv -> maSv.equals(tv.getMaSv()) && tv.getHoTen() != null && !tv.getHoTen().isBlank())
                    .map(ThanhVienClientDTO::getHoTen)
                    .findFirst()
                    .orElse(maSv);
        }
        return maSv;
    }

    private String normalizeColumn(String col) {
        if (col == null || col.isBlank()) return "CAN_LAM";
        String upper = col.trim().toUpperCase(Locale.ROOT);
        if (!VALID_COLUMNS.contains(upper)) {
            throw new IllegalArgumentException("Cột trạng thái không hợp lệ. Chỉ chấp nhận: " + VALID_COLUMNS);
        }
        return upper;
    }

    private String normalizePriority(String priority) {
        if (priority == null || priority.isBlank()) return "TRUNG_BINH";
        String upper = priority.trim().toUpperCase(Locale.ROOT);
        return VALID_PRIORITIES.contains(upper) ? upper : "TRUNG_BINH";
    }

    private int clampProgress(Integer progress, String column) {
        if ("HOAN_THANH".equals(column)) return 100;
        if (progress == null) {
            return switch (column) {
                case "DANG_LAM" -> 50;
                case "CHO_DUYET" -> 85;
                default -> 0;
            };
        }
        return Math.max(0, Math.min(100, progress));
    }

    private CongViecDTO toDto(CongViec cv) {
        CongViecDTO dto = new CongViecDTO();
        dto.setId(cv.getId());
        dto.setMaDeTai(cv.getMaDeTai());
        dto.setTieuDe(cv.getTieuDe());
        dto.setMoTa(cv.getMoTa());
        dto.setCotTrangThai(cv.getCotTrangThai());
        dto.setThuTu(cv.getThuTu());
        dto.setMaSvPhuTrach(cv.getMaSvPhuTrach());
        dto.setTenSvPhuTrach(cv.getTenSvPhuTrach());
        dto.setDoUuTien(cv.getDoUuTien());
        dto.setHanHoanThanh(cv.getHanHoanThanh());
        dto.setTienDoPhanTram(cv.getTienDoPhanTram());
        dto.setNguoiTao(cv.getNguoiTao());
        dto.setNgayTao(cv.getNgayTao());
        dto.setNgayCapNhat(cv.getNgayCapNhat());
        return dto;
    }

    private BinhLuanDTO toCommentDto(BinhLuanCongViec bl) {
        BinhLuanDTO dto = new BinhLuanDTO();
        dto.setId(bl.getId());
        dto.setCongViecId(bl.getCongViecId());
        dto.setNguoiBinhLuan(bl.getNguoiBinhLuan());
        dto.setTenNguoiBinhLuan(bl.getTenNguoiBinhLuan());
        dto.setVaiTro(bl.getVaiTro());
        dto.setNoiDung(bl.getNoiDung());
        dto.setNgayTao(bl.getNgayTao());
        return dto;
    }

    @Override
    public List<CongViecDTO> getTasksByDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        verifyParticipantAndFetchTopic(maDeTai, authRole, authMaDinhDanh);
        return congViecRepository.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc(maDeTai).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private Map<String, List<CongViec>> nhomCongViecTheoSv(DeTaiClientDTO dt, List<CongViec> tasks) {
        Map<String, List<CongViec>> byMember = new LinkedHashMap<>();
        if (dt.getThanhVienList() != null) {
            for (ThanhVienClientDTO tv : dt.getThanhVienList()) {
                byMember.putIfAbsent(tv.getMaSv(), new ArrayList<>());
            }
        }
        for (CongViec cv : tasks) {
            if (cv.getMaSvPhuTrach() != null && !cv.getMaSvPhuTrach().isBlank()) {
                byMember.computeIfAbsent(cv.getMaSvPhuTrach(), k -> new ArrayList<>()).add(cv);
            }
        }
        return byMember;
    }

    private TienDoThanhVienDTO tinhTienDoThanhVien(DeTaiClientDTO dt, String maSv, List<CongViec> memberTasks) {
        TienDoThanhVienDTO mDto = new TienDoThanhVienDTO();
        mDto.setMaSv(maSv);
        mDto.setHoTen(resolveMemberName(dt, maSv,
                memberTasks.stream().map(CongViec::getTenSvPhuTrach).filter(Objects::nonNull).findFirst().orElse(null)));
        mDto.setTongCongViec(memberTasks.size());
        mDto.setHoanThanh((int) memberTasks.stream().filter(t -> "HOAN_THANH".equals(t.getCotTrangThai())).count());
        mDto.setDangLam((int) memberTasks.stream().filter(t -> "DANG_LAM".equals(t.getCotTrangThai()) || "CHO_DUYET".equals(t.getCotTrangThai())).count());
        double memberAvg = memberTasks.isEmpty()
                ? 0.0
                : memberTasks.stream().mapToInt(t -> t.getTienDoPhanTram() != null ? t.getTienDoPhanTram() : 0).average().orElse(0.0);
        mDto.setPhanTramTrungBinh(Math.round(memberAvg * 10.0) / 10.0);
        return mDto;
    }

    @Override
    public TienDoDeTaiDTO getTienDoByDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTaiClientDTO dt = verifyParticipantAndFetchTopic(maDeTai, authRole, authMaDinhDanh);
        List<CongViec> tasks = congViecRepository.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc(maDeTai);

        int canLam = 0, dangLam = 0, choDuyet = 0, hoanThanh = 0;
        double sumProgress = 0;
        for (CongViec cv : tasks) {
            switch (cv.getCotTrangThai()) {
                case "CAN_LAM" -> canLam++;
                case "DANG_LAM" -> dangLam++;
                case "CHO_DUYET" -> choDuyet++;
                case "HOAN_THANH" -> hoanThanh++;
            }
            sumProgress += cv.getTienDoPhanTram() != null ? cv.getTienDoPhanTram() : 0;
        }

        TienDoDeTaiDTO result = new TienDoDeTaiDTO();
        result.setMaDeTai(maDeTai);
        result.setTongCongViec(tasks.size());
        result.setCanLam(canLam);
        result.setDangLam(dangLam);
        result.setChoDuyet(choDuyet);
        result.setHoanThanh(hoanThanh);
        result.setPhanTramTongThe(tasks.isEmpty() ? 0.0 : Math.round((sumProgress / tasks.size()) * 10.0) / 10.0);

        Map<String, List<CongViec>> byMember = nhomCongViecTheoSv(dt, tasks);
        List<TienDoThanhVienDTO> memberStats = byMember.entrySet().stream()
                .map(e -> tinhTienDoThanhVien(dt, e.getKey(), e.getValue()))
                .collect(Collectors.toList());
        result.setTheoThanhVien(memberStats);
        return result;
    }

    @Override
    @Transactional
    public CongViecDTO createTask(TaoCongViecRequest req, String authRole, String authMaDinhDanh) {
        if (req.getTieuDe() == null || req.getTieuDe().isBlank()) {
            throw new IllegalArgumentException("Tiêu đề công việc không được để trống");
        }
        DeTaiClientDTO dt = verifyParticipantAndFetchTopic(req.getMaDeTai(), authRole, authMaDinhDanh);
        String col = normalizeColumn(req.getCotTrangThai());

        int nextOrder = (int) congViecRepository.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc(req.getMaDeTai())
                .stream().filter(t -> col.equals(t.getCotTrangThai())).count();

        CongViec cv = new CongViec();
        cv.setMaDeTai(req.getMaDeTai());
        cv.setTieuDe(req.getTieuDe().trim());
        cv.setMoTa(req.getMoTa());
        cv.setCotTrangThai(col);
        cv.setThuTu(nextOrder);
        cv.setMaSvPhuTrach(req.getMaSvPhuTrach());
        cv.setTenSvPhuTrach(resolveMemberName(dt, req.getMaSvPhuTrach(), req.getTenSvPhuTrach()));
        cv.setDoUuTien(normalizePriority(req.getDoUuTien()));
        cv.setHanHoanThanh(req.getHanHoanThanh());
        cv.setTienDoPhanTram(clampProgress(req.getTienDoPhanTram(), col));
        cv.setNguoiTao(authMaDinhDanh);

        return toDto(congViecRepository.save(cv));
    }

    @Override
    @Transactional
    public CongViecDTO updateTask(Long id, TaoCongViecRequest req, String authRole, String authMaDinhDanh) {
        CongViec cv = congViecRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy công việc: " + id));
        DeTaiClientDTO dt = verifyParticipantAndFetchTopic(cv.getMaDeTai(), authRole, authMaDinhDanh);

        if (req.getTieuDe() != null && !req.getTieuDe().isBlank()) cv.setTieuDe(req.getTieuDe().trim());
        if (req.getMoTa() != null) cv.setMoTa(req.getMoTa());
        if (req.getCotTrangThai() != null && !req.getCotTrangThai().isBlank()) {
            cv.setCotTrangThai(normalizeColumn(req.getCotTrangThai()));
        }
        if (req.getMaSvPhuTrach() != null) {
            cv.setMaSvPhuTrach(req.getMaSvPhuTrach());
            cv.setTenSvPhuTrach(resolveMemberName(dt, req.getMaSvPhuTrach(), req.getTenSvPhuTrach()));
        }
        if (req.getDoUuTien() != null) cv.setDoUuTien(normalizePriority(req.getDoUuTien()));
        if (req.getHanHoanThanh() != null) cv.setHanHoanThanh(req.getHanHoanThanh());
        if (req.getTienDoPhanTram() != null || "HOAN_THANH".equals(cv.getCotTrangThai())) {
            cv.setTienDoPhanTram(clampProgress(req.getTienDoPhanTram(), cv.getCotTrangThai()));
        }

        return toDto(congViecRepository.save(cv));
    }

    private int tinhPhanTramKhiChuyenCot(String targetCol, Integer currentPct) {
        int current = currentPct != null ? currentPct : 0;
        return switch (targetCol) {
            case "HOAN_THANH" -> 100;
            case "CHO_DUYET" -> current == 100 ? 85 : Math.max(current, 85);
            case "DANG_LAM" -> current == 100 ? 50 : Math.max(current, 30);
            default -> 0;
        };
    }

    @Override
    @Transactional
    public CongViecDTO moveTask(Long id, DiChuyenCongViecRequest req, String authRole, String authMaDinhDanh) {
        CongViec cv = congViecRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy công việc: " + id));
        verifyParticipantAndFetchTopic(cv.getMaDeTai(), authRole, authMaDinhDanh);

        String targetCol = normalizeColumn(req != null ? req.getCotTrangThai() : null);
        cv.setCotTrangThai(targetCol);
        if (req != null && req.getThuTu() != null) {
            cv.setThuTu(Math.max(0, req.getThuTu()));
        }
        cv.setTienDoPhanTram(tinhPhanTramKhiChuyenCot(targetCol, cv.getTienDoPhanTram()));

        return toDto(congViecRepository.save(cv));
    }

    @Override
    @Transactional
    public void deleteTask(Long id, String authRole, String authMaDinhDanh) {
        CongViec cv = congViecRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy công việc: " + id));
        verifyParticipantAndFetchTopic(cv.getMaDeTai(), authRole, authMaDinhDanh);
        binhLuanRepository.deleteByCongViecId(id);
        congViecRepository.delete(cv);
    }

    @Override
    public List<BinhLuanDTO> getComments(Long taskId, String authRole, String authMaDinhDanh) {
        CongViec cv = congViecRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy công việc: " + taskId));
        verifyParticipantAndFetchTopic(cv.getMaDeTai(), authRole, authMaDinhDanh);
        return binhLuanRepository.findByCongViecIdOrderByNgayTaoAsc(taskId).stream()
                .map(this::toCommentDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public BinhLuanDTO addComment(Long taskId, ThemBinhLuanRequest req, String authRole, String authMaDinhDanh, String authName) {
        if (req == null || req.getNoiDung() == null || req.getNoiDung().isBlank()) {
            throw new IllegalArgumentException("Nội dung bình luận không được để trống");
        }
        CongViec cv = congViecRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy công việc: " + taskId));
        verifyParticipantAndFetchTopic(cv.getMaDeTai(), authRole, authMaDinhDanh);

        BinhLuanCongViec bl = new BinhLuanCongViec();
        bl.setCongViecId(taskId);
        bl.setNguoiBinhLuan(authMaDinhDanh);
        bl.setTenNguoiBinhLuan(authName != null && !authName.isBlank() ? authName : authMaDinhDanh);
        bl.setVaiTro(authRole);
        bl.setNoiDung(req.getNoiDung().trim());

        return toCommentDto(binhLuanRepository.save(bl));
    }
}
