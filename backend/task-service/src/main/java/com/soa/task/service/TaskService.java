package com.soa.task.service;

import com.soa.common.dto.ApiResponse;
import com.soa.common.util.TopicAuthUtils;
import com.soa.task.client.DeTaiClient;
import com.soa.task.dto.TaskDTOs.*;
import com.soa.task.entity.BinhLuanCongViec;
import com.soa.task.entity.CongViec;
import com.soa.task.repository.BinhLuanRepository;
import com.soa.task.repository.CongViecRepository;
import feign.FeignException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class TaskService {

    private static final Set<String> VALID_COLUMNS = Set.of("CAN_LAM", "DANG_LAM", "CHO_DUYET", "HOAN_THANH");
    private static final Set<String> VALID_PRIORITIES = Set.of("THAP", "TRUNG_BINH", "CAO");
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

    private CongViec findTask(Long id) {
        return congViecRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy công việc: " + id));
    }

    private DeTaiClientDTO verifyParticipantAndFetchTopic(String maDeTai, String authRole, String authMaDinhDanh) {
        if (maDeTai == null || maDeTai.isBlank()) throw new IllegalArgumentException("Mã đề tài không được để trống");
        DeTaiClientDTO dt;
        try {
            ApiResponse<DeTaiClientDTO> res = deTaiClient.getDeTaiByMa(maDeTai);
            if (res == null || res.data() == null) throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
            dt = res.data();
        } catch (FeignException.NotFound e) {
            throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối đến detai-service: " + e.getMessage());
        }
        if (dt.trangThai() == null || !APPROVED_TOPIC_STATUSES.contains(dt.trangThai())) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa được duyệt nên chưa thể sử dụng bảng công việc (Task).");
        }
        List<String> memberIds = dt.thanhVienList() != null
                ? dt.thanhVienList().stream().map(ThanhVienClientDTO::maSv).toList() : List.of();
        if (!TopicAuthUtils.isParticipant(dt.maGvhd(), dt.maSvChuNhiem(), memberIds, authRole, authMaDinhDanh)) {
            throw new SecurityException("Chỉ thành viên nhóm đề tài và giảng viên hướng dẫn mới có quyền truy cập bảng công việc này");
        }
        return dt;
    }

    private String resolveMemberName(DeTaiClientDTO dt, String maSv, String providedName) {
        if (providedName != null && !providedName.isBlank()) return providedName.trim();
        if (maSv != null && dt != null && dt.thanhVienList() != null) {
            return dt.thanhVienList().stream()
                    .filter(tv -> maSv.equals(tv.maSv()) && tv.hoTen() != null && !tv.hoTen().isBlank())
                    .map(ThanhVienClientDTO::hoTen).findFirst().orElse(maSv);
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
        return new CongViecDTO(cv.getId(), cv.getMaDeTai(), cv.getTieuDe(), cv.getMoTa(), cv.getCotTrangThai(),
                cv.getThuTu(), cv.getMaSvPhuTrach(), cv.getTenSvPhuTrach(), cv.getDoUuTien(),
                cv.getHanHoanThanh(), cv.getTienDoPhanTram(), cv.getNguoiTao(), cv.getNgayTao(), cv.getNgayCapNhat());
    }

    private BinhLuanDTO toCommentDto(BinhLuanCongViec bl) {
        return new BinhLuanDTO(bl.getId(), bl.getCongViecId(), bl.getNguoiBinhLuan(),
                bl.getTenNguoiBinhLuan(), bl.getVaiTro(), bl.getNoiDung(), bl.getNgayTao());
    }

    public List<CongViecDTO> getTasksByDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        verifyParticipantAndFetchTopic(maDeTai, authRole, authMaDinhDanh);
        return congViecRepository.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc(maDeTai).stream().map(this::toDto).toList();
    }

    public TienDoDeTaiDTO getTienDoByDeTai(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTaiClientDTO dt = verifyParticipantAndFetchTopic(maDeTai, authRole, authMaDinhDanh);
        List<CongViec> tasks = congViecRepository.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc(maDeTai);

        int canLam = 0, dangLam = 0, choDuyet = 0, hoanThanh = 0;
        double sumProgress = 0;
        Map<String, List<CongViec>> byMember = new LinkedHashMap<>();
        if (dt.thanhVienList() != null) {
            for (ThanhVienClientDTO tv : dt.thanhVienList()) byMember.putIfAbsent(tv.maSv(), new ArrayList<>());
        }
        for (CongViec cv : tasks) {
            switch (cv.getCotTrangThai()) {
                case "CAN_LAM" -> canLam++;
                case "DANG_LAM" -> dangLam++;
                case "CHO_DUYET" -> choDuyet++;
                case "HOAN_THANH" -> hoanThanh++;
            }
            sumProgress += cv.getTienDoPhanTram() != null ? cv.getTienDoPhanTram() : 0;
            if (cv.getMaSvPhuTrach() != null && !cv.getMaSvPhuTrach().isBlank()) {
                byMember.computeIfAbsent(cv.getMaSvPhuTrach(), k -> new ArrayList<>()).add(cv);
            }
        }

        List<TienDoThanhVienDTO> memberStats = byMember.entrySet().stream().map(entry -> {
            String maSv = entry.getKey();
            List<CongViec> mTasks = entry.getValue();
            String fallbackName = null;
            int mDone = 0, mDoing = 0, mSum = 0;
            for (CongViec t : mTasks) {
                if (fallbackName == null && t.getTenSvPhuTrach() != null) {
                    fallbackName = t.getTenSvPhuTrach();
                }
                if ("HOAN_THANH".equals(t.getCotTrangThai())) {
                    mDone++;
                } else if ("DANG_LAM".equals(t.getCotTrangThai()) || "CHO_DUYET".equals(t.getCotTrangThai())) {
                    mDoing++;
                }
                mSum += t.getTienDoPhanTram() != null ? t.getTienDoPhanTram() : 0;
            }
            double mAvg = mTasks.isEmpty() ? 0.0 : (double) mSum / mTasks.size();
            return new TienDoThanhVienDTO(maSv, resolveMemberName(dt, maSv, fallbackName),
                    mTasks.size(), mDone, mDoing, Math.round(mAvg * 10.0) / 10.0);
        }).toList();

        double totalAvg = tasks.isEmpty() ? 0.0 : Math.round((sumProgress / tasks.size()) * 10.0) / 10.0;
        return new TienDoDeTaiDTO(maDeTai, tasks.size(), canLam, dangLam, choDuyet, hoanThanh, totalAvg, memberStats);
    }

    @Transactional
    public CongViecDTO createTask(TaoCongViecRequest req, String authRole, String authMaDinhDanh) {
        if (req.tieuDe() == null || req.tieuDe().isBlank()) throw new IllegalArgumentException("Tiêu đề công việc không được để trống");
        DeTaiClientDTO dt = verifyParticipantAndFetchTopic(req.maDeTai(), authRole, authMaDinhDanh);
        String col = normalizeColumn(req.cotTrangThai());
        String priority = (req.doUuTien() != null && VALID_PRIORITIES.contains(req.doUuTien().trim().toUpperCase(Locale.ROOT)))
                ? req.doUuTien().trim().toUpperCase(Locale.ROOT) : "TRUNG_BINH";

        CongViec cv = new CongViec();
        cv.setMaDeTai(req.maDeTai());
        cv.setTieuDe(req.tieuDe().trim());
        cv.setMoTa(req.moTa());
        cv.setCotTrangThai(col);
        cv.setThuTu(congViecRepository.countByMaDeTaiAndCotTrangThai(req.maDeTai(), col));
        cv.setMaSvPhuTrach(req.maSvPhuTrach());
        cv.setTenSvPhuTrach(resolveMemberName(dt, req.maSvPhuTrach(), req.tenSvPhuTrach()));
        cv.setDoUuTien(priority);
        cv.setHanHoanThanh(req.hanHoanThanh());
        cv.setTienDoPhanTram(clampProgress(req.tienDoPhanTram(), col));
        cv.setNguoiTao(authMaDinhDanh);
        return toDto(congViecRepository.save(cv));
    }

    @Transactional
    public CongViecDTO updateTask(Long id, TaoCongViecRequest req, String authRole, String authMaDinhDanh) {
        CongViec cv = findTask(id);
        DeTaiClientDTO dt = verifyParticipantAndFetchTopic(cv.getMaDeTai(), authRole, authMaDinhDanh);

        if (req.tieuDe() != null && !req.tieuDe().isBlank()) cv.setTieuDe(req.tieuDe().trim());
        if (req.moTa() != null) cv.setMoTa(req.moTa());
        if (req.cotTrangThai() != null && !req.cotTrangThai().isBlank()) cv.setCotTrangThai(normalizeColumn(req.cotTrangThai()));
        if (req.maSvPhuTrach() != null) {
            cv.setMaSvPhuTrach(req.maSvPhuTrach());
            cv.setTenSvPhuTrach(resolveMemberName(dt, req.maSvPhuTrach(), req.tenSvPhuTrach()));
        }
        if (req.doUuTien() != null && !req.doUuTien().isBlank()) {
            String upper = req.doUuTien().trim().toUpperCase(Locale.ROOT);
            if (!VALID_PRIORITIES.contains(upper)) {
                throw new IllegalArgumentException("Độ ưu tiên không hợp lệ. Chỉ chấp nhận: " + VALID_PRIORITIES);
            }
            cv.setDoUuTien(upper);
        }
        if (req.hanHoanThanh() != null) cv.setHanHoanThanh(req.hanHoanThanh());
        if (req.tienDoPhanTram() != null || "HOAN_THANH".equals(cv.getCotTrangThai())) {
            cv.setTienDoPhanTram(clampProgress(req.tienDoPhanTram(), cv.getCotTrangThai()));
        }
        return toDto(congViecRepository.save(cv));
    }

    @Transactional
    public CongViecDTO moveTask(Long id, DiChuyenCongViecRequest req, String authRole, String authMaDinhDanh) {
        CongViec cv = findTask(id);
        verifyParticipantAndFetchTopic(cv.getMaDeTai(), authRole, authMaDinhDanh);

        String targetCol = normalizeColumn(req != null ? req.cotTrangThai() : null);
        cv.setCotTrangThai(targetCol);
        if (req != null && req.thuTu() != null) cv.setThuTu(Math.max(0, req.thuTu()));

        int current = cv.getTienDoPhanTram() != null ? cv.getTienDoPhanTram() : 0;
        int nextPct = switch (targetCol) {
            case "HOAN_THANH" -> 100;
            case "CHO_DUYET" -> current == 100 ? 85 : Math.max(current, 85);
            case "DANG_LAM" -> current == 100 ? 50 : Math.max(current, 30);
            default -> 0;
        };
        cv.setTienDoPhanTram(nextPct);
        return toDto(congViecRepository.save(cv));
    }

    @Transactional
    public void deleteTask(Long id, String authRole, String authMaDinhDanh) {
        CongViec cv = findTask(id);
        verifyParticipantAndFetchTopic(cv.getMaDeTai(), authRole, authMaDinhDanh);
        binhLuanRepository.deleteByCongViecId(id);
        congViecRepository.delete(cv);
    }

    public List<BinhLuanDTO> getComments(Long taskId, String authRole, String authMaDinhDanh) {
        CongViec cv = findTask(taskId);
        verifyParticipantAndFetchTopic(cv.getMaDeTai(), authRole, authMaDinhDanh);
        return binhLuanRepository.findByCongViecIdOrderByNgayTaoAsc(taskId).stream().map(this::toCommentDto).toList();
    }

    @Transactional
    public BinhLuanDTO addComment(Long taskId, ThemBinhLuanRequest req, String authRole, String authMaDinhDanh, String authName) {
        if (req == null || req.noiDung() == null || req.noiDung().isBlank()) {
            throw new IllegalArgumentException("Nội dung bình luận không được để trống");
        }
        CongViec cv = findTask(taskId);
        verifyParticipantAndFetchTopic(cv.getMaDeTai(), authRole, authMaDinhDanh);

        BinhLuanCongViec bl = new BinhLuanCongViec();
        bl.setCongViecId(taskId);
        bl.setNguoiBinhLuan(authMaDinhDanh);
        bl.setTenNguoiBinhLuan(authName != null && !authName.isBlank() ? authName : authMaDinhDanh);
        bl.setVaiTro(authRole);
        bl.setNoiDung(req.noiDung().trim());
        return toCommentDto(binhLuanRepository.save(bl));
    }
}
