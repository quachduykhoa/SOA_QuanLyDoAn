package com.soa.chat.service;

import com.soa.chat.client.DeTaiClient;
import com.soa.chat.dto.ChatDTOs.*;
import com.soa.chat.entity.ChatDaDoc;
import com.soa.chat.entity.TinNhan;
import com.soa.chat.repository.ChatDaDocRepository;
import com.soa.chat.repository.TinNhanRepository;
import com.soa.common.dto.ApiResponse;
import com.soa.common.util.TopicAuthUtils;
import feign.FeignException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ChatService {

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

    public DeTaiClientDTO verifyParticipant(String maDeTai, String authRole, String authMaDinhDanh) {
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
            throw new IllegalStateException("Đề tài " + maDeTai + " chưa được duyệt nên chưa mở phòng chat nhóm.");
        }
        List<String> memberIds = dt.thanhVienList() != null
                ? dt.thanhVienList().stream().map(ThanhVienClientDTO::maSv).toList() : List.of();
        if (!TopicAuthUtils.isParticipant(dt.maGvhd(), dt.maSvChuNhiem(), memberIds, authRole, authMaDinhDanh)) {
            throw new SecurityException("Bạn không thuộc nhóm đề tài " + maDeTai + " nên không thể vào phòng chat này");
        }
        return dt;
    }

    private TinNhanDTO toDto(TinNhan tn) {
        return new TinNhanDTO(tn.getId(), tn.getMaDeTai(), tn.getMaNguoiGui(),
                tn.getTenNguoiGui(), tn.getVaiTro(), tn.getNoiDung(), tn.getThoiGian());
    }

    private long getLastReadId(String maDeTai, String maNguoiDung) {
        if (maNguoiDung == null || maNguoiDung.isBlank()) return 0L;
        return chatDaDocRepository.findByMaDeTaiAndMaNguoiDung(maDeTai, maNguoiDung)
                .map(ChatDaDoc::getLastReadMsgId).orElse(0L);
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

    public List<PhongChatDTO> getMyRooms(String authRole, String authMaDinhDanh) {
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) return List.of();
        ApiResponse<List<DeTaiClientDTO>> res;
        try {
            res = deTaiClient.getDeTaiCuaToi(authRole != null ? authRole : "", authMaDinhDanh);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể tải danh sách phòng chat từ detai-service: " + e.getMessage());
        }
        List<DeTaiClientDTO> topics = (res != null && res.data() != null) ? res.data() : List.of();

        List<DeTaiClientDTO> approvedTopics = topics.stream()
                .filter(dt -> dt.maDeTai() != null && !dt.maDeTai().isBlank()
                        && dt.trangThai() != null && APPROVED_TOPIC_STATUSES.contains(dt.trangThai()))
                .toList();
        if (approvedTopics.isEmpty()) return List.of();

        List<String> topicIds = approvedTopics.stream().map(DeTaiClientDTO::maDeTai).toList();
        Map<String, Long> lastReadMap = new HashMap<>();
        for (ChatDaDoc doc : chatDaDocRepository.findByMaNguoiDungAndMaDeTaiIn(authMaDinhDanh, topicIds)) {
            lastReadMap.put(doc.getMaDeTai(), doc.getLastReadMsgId() != null ? doc.getLastReadMsgId() : 0L);
        }

        List<PhongChatDTO> rooms = new ArrayList<>();
        for (DeTaiClientDTO dt : approvedTopics) {
            long lastReadId = lastReadMap.getOrDefault(dt.maDeTai(), 0L);
            long unread = tinNhanRepository.countByMaDeTaiAndIdGreaterThanAndMaNguoiGuiNot(dt.maDeTai(), lastReadId, authMaDinhDanh);
            String lastText = tinNhanRepository.findTopByMaDeTaiOrderByIdDesc(dt.maDeTai()).map(TinNhan::getNoiDung).orElse("");
            rooms.add(new PhongChatDTO(dt.maDeTai(), dt.tenDeTai(), dt.tenGvhd(), unread, lastText));
        }
        return rooms;
    }

    public LichSuChatResponse getChatHistory(String maDeTai, String authRole, String authMaDinhDanh) {
        DeTaiClientDTO dt = verifyParticipant(maDeTai, authRole, authMaDinhDanh);
        List<TinNhanDTO> msgs = tinNhanRepository.findByMaDeTaiOrderByIdAsc(maDeTai).stream().map(this::toDto).toList();
        long lastReadId = getLastReadId(maDeTai, authMaDinhDanh);
        long unread = (authMaDinhDanh != null && !authMaDinhDanh.isBlank())
                ? tinNhanRepository.countByMaDeTaiAndIdGreaterThanAndMaNguoiGuiNot(maDeTai, lastReadId, authMaDinhDanh) : 0L;
        return new LichSuChatResponse(maDeTai, dt.tenDeTai(), lastReadId, unread, msgs);
    }

    @Transactional
    public TinNhanDTO sendMessage(String maDeTai, String noiDung, String authRole, String authMaDinhDanh, String authName) {
        if (noiDung == null || noiDung.isBlank()) throw new IllegalArgumentException("Nội dung tin nhắn không được để trống");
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

    @Transactional
    public void markAsRead(String maDeTai, Long lastReadMsgId, String authRole, String authMaDinhDanh) {
        verifyParticipant(maDeTai, authRole, authMaDinhDanh);
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) return;
        long targetId = (lastReadMsgId != null && lastReadMsgId > 0)
                ? lastReadMsgId
                : tinNhanRepository.findTopByMaDeTaiOrderByIdDesc(maDeTai).map(TinNhan::getId).orElse(0L);
        upsertLastRead(maDeTai, authMaDinhDanh, targetId);
    }

    public List<TinNhanDTO> getUnreadMessages(String maDeTai, String authRole, String authMaDinhDanh) {
        verifyParticipant(maDeTai, authRole, authMaDinhDanh);
        long lastReadId = getLastReadId(maDeTai, authMaDinhDanh);
        return tinNhanRepository.findByMaDeTaiAndIdGreaterThanOrderByIdAsc(maDeTai, lastReadId).stream().map(this::toDto).toList();
    }
}
