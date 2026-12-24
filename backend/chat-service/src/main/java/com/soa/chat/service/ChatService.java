package com.soa.chat.service;

import com.soa.chat.client.DeTaiClient;
import com.soa.chat.dto.ApiResponse;
import com.soa.chat.dto.ChatDTOs.*;
import com.soa.chat.entity.ChatDaDoc;
import com.soa.chat.entity.TinNhan;
import com.soa.chat.repository.ChatDaDocRepository;
import com.soa.chat.repository.TinNhanRepository;
import com.soa.chat.service.interfaces.IChatService;
import feign.FeignException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ChatService implements IChatService {

    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN", "QUAN_LY");
    private static final Set<String> APPROVED_TOPIC_STATUSES = Set.of("DA_DUYET", "DANG_THUC_HIEN", "CHO_NGHIEM_THU", "DA_NGHIEM_THU");

    private final TinNhanRepository tinNhanRepository;
    private final ChatDaDocRepository chatDaDocRepository;
    private final DeTaiClient deTaiClient;

    public ChatService(TinNhanRepository tinNhanRepository,
                       ChatDaDocRepository chatDaDocRepository,
                       DeTaiClient deTaiClient) {
        this.tinNhanRepository = tinNhanRepository;
        this.chatDaDocRepository = chatDaDocRepository;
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

    public DeTaiClientDTO verifyParticipant(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTaiClientDTO dt = layDeTai(maDeTai);
        if (dt.getTrangThai() == null || !APPROVED_TOPIC_STATUSES.contains(dt.getTrangThai())) {
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa được duyệt nên chưa mở phòng chat nhóm.");
        }
        if (authRole != null && ADMIN_ROLES.contains(authRole)) {
            return dt;
        }
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            throw new SecurityException("Bạn cần đăng nhập để vào phòng chat của đề tài");
        }
        if (!laThanhVienDeTai(dt, authRole, authMaDinhDanh)) {
            throw new SecurityException("Bạn không thuộc nhóm đề tài " + maDeTai + " nên không thể vào phòng chat này");
        }
        return dt;
    }

    private TinNhanDTO toDto(TinNhan tn) {
        TinNhanDTO dto = new TinNhanDTO();
        dto.setId(tn.getId());
        dto.setMaDeTai(tn.getMaDeTai());
        dto.setMaNguoiGui(tn.getMaNguoiGui());
        dto.setTenNguoiGui(tn.getTenNguoiGui());
        dto.setVaiTro(tn.getVaiTro());
        dto.setNoiDung(tn.getNoiDung());
        dto.setThoiGian(tn.getThoiGian());
        return dto;
    }

    private long getLastReadId(String maDeTai, String maNguoiDung) {
        if (maNguoiDung == null || maNguoiDung.isBlank()) return 0L;
        return chatDaDocRepository.findByMaDeTaiAndMaNguoiDung(maDeTai, maNguoiDung)
                .map(ChatDaDoc::getLastReadMsgId)
                .orElse(0L);
    }

    private PhongChatDTO taoThongTinPhongChat(DeTaiClientDTO dt, String authMaDinhDanh) {
        long lastReadId = getLastReadId(dt.getMaDeTai(), authMaDinhDanh);
        long unread = tinNhanRepository.countByMaDeTaiAndIdGreaterThanAndMaNguoiGuiNot(
                dt.getMaDeTai(), lastReadId, authMaDinhDanh);
        String lastText = tinNhanRepository.findTopByMaDeTaiOrderByIdDesc(dt.getMaDeTai())
                .map(TinNhan::getNoiDung)
                .orElse("");

        PhongChatDTO room = new PhongChatDTO();
        room.setMaDeTai(dt.getMaDeTai());
        room.setTenDeTai(dt.getTenDeTai());
        room.setTenGvhd(dt.getTenGvhd());
        room.setSoTinChuaDoc(unread);
        room.setTinNhanCuoi(lastText);
        return room;
    }

    @Override
    public List<PhongChatDTO> getMyRooms(String authRole, String authMaDinhDanh) {
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            return List.of();
        }
        ApiResponse<List<DeTaiClientDTO>> res;
        try {
            res = deTaiClient.getDeTaiCuaToi(authRole != null ? authRole : "", authMaDinhDanh);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể tải danh sách phòng chat từ detai-service: " + e.getMessage());
        }
        List<DeTaiClientDTO> topics = res != null && res.getData() != null ? res.getData() : List.of();

        List<PhongChatDTO> rooms = new ArrayList<>();
        for (DeTaiClientDTO dt : topics) {
            if (dt.getMaDeTai() == null || dt.getMaDeTai().isBlank() || !APPROVED_TOPIC_STATUSES.contains(dt.getTrangThai())) {
                continue;
            }
            rooms.add(taoThongTinPhongChat(dt, authMaDinhDanh));
        }
        return rooms;
    }

    @Override
    public LichSuChatResponse getChatHistory(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTaiClientDTO dt = verifyParticipant(maDeTai, authRole, authMaDinhDanh);
        List<TinNhan> msgs = tinNhanRepository.findByMaDeTaiOrderByIdAsc(maDeTai);
        long lastReadId = getLastReadId(maDeTai, authMaDinhDanh);
        long unread = authMaDinhDanh != null && !authMaDinhDanh.isBlank()
                ? tinNhanRepository.countByMaDeTaiAndIdGreaterThanAndMaNguoiGuiNot(maDeTai, lastReadId, authMaDinhDanh)
                : 0L;

        LichSuChatResponse resp = new LichSuChatResponse();
        resp.setMaDeTai(maDeTai);
        resp.setTenDeTai(dt.getTenDeTai());
        resp.setLastReadMsgId(lastReadId);
        resp.setSoTinChuaDoc(unread);
        resp.setMessages(msgs.stream().map(this::toDto).collect(Collectors.toList()));
        return resp;
    }

    @Override
    @Transactional
    public TinNhanDTO sendMessage(String maDeTai, String noiDung, String authRole, String authMaDinhDanh, String authName) {
        if (noiDung == null || noiDung.isBlank()) {
            throw new IllegalArgumentException("Nội dung tin nhắn không được để trống");
        }
        verifyParticipant(maDeTai, authRole, authMaDinhDanh);

        TinNhan tn = new TinNhan();
        tn.setMaDeTai(maDeTai);
        tn.setMaNguoiGui(authMaDinhDanh);
        tn.setTenNguoiGui(authName != null && !authName.isBlank() ? authName : authMaDinhDanh);
        tn.setVaiTro(authRole != null && !authRole.isBlank() ? authRole : "THANH_VIEN");
        tn.setNoiDung(noiDung.trim());

        TinNhan saved = tinNhanRepository.save(tn);
        upsertLastRead(maDeTai, authMaDinhDanh, saved.getId());
        return toDto(saved);
    }

    @Override
    @Transactional
    public void markAsRead(String maDeTai, Long lastReadMsgId, String authRole, String authMaDinhDanh) {
        verifyParticipant(maDeTai, authRole, authMaDinhDanh);
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) return;

        long targetId = lastReadMsgId != null ? lastReadMsgId : 0L;
        if (targetId <= 0) {
            targetId = tinNhanRepository.findTopByMaDeTaiOrderByIdDesc(maDeTai)
                    .map(TinNhan::getId)
                    .orElse(0L);
        }
        upsertLastRead(maDeTai, authMaDinhDanh, targetId);
    }

    private void upsertLastRead(String maDeTai, String maNguoiDung, long msgId) {
        if (maNguoiDung == null || maNguoiDung.isBlank()) return;
        ChatDaDoc record = chatDaDocRepository.findByMaDeTaiAndMaNguoiDung(maDeTai, maNguoiDung)
                .orElseGet(() -> {
                    ChatDaDoc created = new ChatDaDoc();
                    created.setMaDeTai(maDeTai);
                    created.setMaNguoiDung(maNguoiDung);
                    created.setLastReadMsgId(0L);
                    return created;
                });
        if (msgId > record.getLastReadMsgId()) {
            record.setLastReadMsgId(msgId);
            chatDaDocRepository.save(record);
        }
    }

    @Override
    public List<TinNhanDTO> getUnreadMessages(String maDeTai, String authRole, String authMaDinhDanh) {
        verifyParticipant(maDeTai, authRole, authMaDinhDanh);
        long lastReadId = getLastReadId(maDeTai, authMaDinhDanh);
        return tinNhanRepository.findByMaDeTaiAndIdGreaterThanOrderByIdAsc(maDeTai, lastReadId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }
}
