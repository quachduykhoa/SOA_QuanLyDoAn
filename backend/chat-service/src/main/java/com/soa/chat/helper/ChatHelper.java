package com.soa.chat.helper;

import com.soa.chat.client.DeTaiClient;
import com.soa.chat.dto.ChatDTOs.*;
import com.soa.chat.entity.ChatDaDoc;
import com.soa.chat.entity.TinNhan;
import com.soa.chat.repository.ChatDaDocRepository;
import com.soa.chat.repository.TinNhanRepository;
import com.soa.common.dto.ApiResponse;
import com.soa.common.util.TopicAuthUtils;
import feign.FeignException;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class ChatHelper {

    public static final Set<String> APPROVED_TOPIC_STATUSES = Set.of("DA_DUYET", "DANG_THUC_HIEN", "CHO_NGHIEM_THU", "DA_NGHIEM_THU");

    private final TinNhanRepository tinNhanRepository;
    private final ChatDaDocRepository chatDaDocRepository;
    private final DeTaiClient deTaiClient;

    public ChatHelper(TinNhanRepository tinNhanRepository, ChatDaDocRepository chatDaDocRepository, DeTaiClient deTaiClient) {
        this.tinNhanRepository = tinNhanRepository;
        this.chatDaDocRepository = chatDaDocRepository;
        this.deTaiClient = deTaiClient;
    }

    public DeTaiClientDTO layDeTaiHopLe(String maDeTai, String authRole, String authMaDinhDanh) {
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
        List<String> memberIds = dt.thanhVienList() != null
                ? dt.thanhVienList().stream().map(ThanhVienClientDTO::maSv).toList() : List.of();
        TopicAuthUtils.assertApprovedParticipant(maDeTai, dt.trangThai(), dt.maGvhd(), dt.maSvChuNhiem(), memberIds,
                authRole, authMaDinhDanh,
                "Đề tài " + maDeTai + " chưa được duyệt nên chưa mở phòng chat nhóm.",
                "Bạn không thuộc nhóm đề tài " + maDeTai + " nên không thể vào phòng chat này");
        return dt;
    }

    public TinNhanDTO toDto(TinNhan tn) {
        return new TinNhanDTO(tn.getId(), tn.getMaDeTai(), tn.getMaNguoiGui(),
                tn.getTenNguoiGui(), tn.getVaiTro(), tn.getNoiDung(), tn.getThoiGian());
    }

    public long getLastReadMessageId(String maDeTai, String maNguoiDung) {
        if (maNguoiDung == null || maNguoiDung.isBlank()) return 0L;
        return chatDaDocRepository.findByMaDeTaiAndMaNguoiDung(maDeTai, maNguoiDung)
                .map(ChatDaDoc::getLastReadMsgId).orElse(0L);
    }

    public void updateLastReadMessageId(String maDeTai, String maNguoiDung, long msgId) {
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

    public List<TinNhanDTO> toDtoList(List<TinNhan> list) {
        return list.stream().map(this::toDto).toList();
    }

    public TinNhan buildMessage(String maDeTai, String noiDung, String role, String maUser, String tenUser) {
        String cleanText = TopicAuthUtils.requireText(noiDung, "Nội dung tin nhắn không được để trống");
        TinNhan tn = new TinNhan();
        tn.setMaDeTai(maDeTai);
        tn.setMaNguoiGui(maUser);
        tn.setTenNguoiGui(TopicAuthUtils.isBlank(tenUser) ? maUser : tenUser);
        tn.setVaiTro(TopicAuthUtils.isBlank(role) ? "THANH_VIEN" : role);
        tn.setNoiDung(cleanText);
        return tn;
    }

    public long resolveLastMessageId(String maDeTai, Long lastReadMsgId) {
        if (lastReadMsgId != null && lastReadMsgId > 0) return lastReadMsgId;
        return tinNhanRepository.findTopByMaDeTaiOrderByIdDesc(maDeTai)
                .map(TinNhan::getId)
                .orElse(0L);
    }

    public List<PhongChatDTO> buildMyRooms(String authRole, String maUser) {
        if (TopicAuthUtils.isBlank(maUser)) return List.of();
        List<DeTaiClientDTO> topics = fetchMyTopics(authRole, maUser);
        List<DeTaiClientDTO> approved = topics.stream()
                .filter(dt -> !TopicAuthUtils.isBlank(dt.maDeTai())
                        && dt.trangThai() != null && APPROVED_TOPIC_STATUSES.contains(dt.trangThai()))
                .toList();
        if (approved.isEmpty()) return List.of();

        List<String> ids = approved.stream().map(DeTaiClientDTO::maDeTai).toList();
        Map<String, Long> lastReadMap = new HashMap<>();
        for (ChatDaDoc doc : chatDaDocRepository.findByMaNguoiDungAndMaDeTaiIn(maUser, ids)) {
            lastReadMap.put(doc.getMaDeTai(), doc.getLastReadMsgId() != null ? doc.getLastReadMsgId() : 0L);
        }

        List<PhongChatDTO> rooms = new ArrayList<>();
        for (DeTaiClientDTO dt : approved) {
            long lastRead = lastReadMap.getOrDefault(dt.maDeTai(), 0L);
            long unread = tinNhanRepository.countByMaDeTaiAndIdGreaterThanAndMaNguoiGuiNot(dt.maDeTai(), lastRead, maUser);
            String lastText = tinNhanRepository.findTopByMaDeTaiOrderByIdDesc(dt.maDeTai()).map(TinNhan::getNoiDung).orElse("");
            rooms.add(new PhongChatDTO(dt.maDeTai(), dt.tenDeTai(), dt.tenGvhd(), unread, lastText));
        }
        return rooms;
    }

    private List<DeTaiClientDTO> fetchMyTopics(String authRole, String maUser) {
        try {
            ApiResponse<List<DeTaiClientDTO>> res = deTaiClient.getDeTaiCuaToi(authRole != null ? authRole : "", maUser);
            return (res != null && res.data() != null) ? res.data() : List.of();
        } catch (Exception e) {
            throw new IllegalStateException("Không thể tải danh sách phòng chat từ detai-service: " + e.getMessage());
        }
    }
}
