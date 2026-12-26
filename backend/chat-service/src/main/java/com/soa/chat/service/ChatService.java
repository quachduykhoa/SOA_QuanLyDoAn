package com.soa.chat.service;

import com.soa.chat.client.DeTaiClient;
import com.soa.chat.dto.ChatDTOs.*;
import com.soa.chat.entity.TinNhan;
import com.soa.chat.helper.ChatHelper;
import com.soa.chat.repository.ChatDaDocRepository;
import com.soa.chat.repository.TinNhanRepository;
import com.soa.common.util.TopicAuthUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ChatService {

    private final TinNhanRepository tinNhanRepo;
    private final ChatHelper helper;

    @Autowired
    public ChatService(TinNhanRepository tinNhanRepo, ChatHelper helper) {
        this.tinNhanRepo = tinNhanRepo;
        this.helper = helper;
    }

    public ChatService(TinNhanRepository tinNhanRepo,
                       ChatDaDocRepository chatDaDocRepo,
                       DeTaiClient deTaiClient) {
        this(tinNhanRepo, new ChatHelper(tinNhanRepo, chatDaDocRepo, deTaiClient));
    }

    public DeTaiClientDTO verifyParticipant(String maDeTai, String role, String maUser) {
        return helper.layDeTaiHopLe(maDeTai, role, maUser);
    }

    public List<PhongChatDTO> getMyRooms(String role, String maUser) {
        return helper.buildMyRooms(role, maUser);
    }

    public LichSuChatResponse getChatHistory(String maDeTai, String role, String maUser) {
        DeTaiClientDTO dt = helper.layDeTaiHopLe(maDeTai, role, maUser);
        List<TinNhan> all = tinNhanRepo.findByMaDeTaiOrderByIdAsc(maDeTai);
        long lastReadId = helper.getLastReadMessageId(maDeTai, maUser);
        long unread = TopicAuthUtils.isBlank(maUser) ? 0L
                : tinNhanRepo.countByMaDeTaiAndIdGreaterThanAndMaNguoiGuiNot(maDeTai, lastReadId, maUser);
        return new LichSuChatResponse(maDeTai, dt.tenDeTai(), lastReadId, unread, helper.toDtoList(all));
    }

    @Transactional
    public TinNhanDTO sendMessage(String maDeTai, String noiDung,
                                  String role, String maUser, String tenUser) {
        TinNhan msg = helper.buildMessage(maDeTai, noiDung, role, maUser, tenUser);
        helper.layDeTaiHopLe(maDeTai, role, maUser);
        TinNhan saved = tinNhanRepo.save(msg);
        helper.updateLastReadMessageId(maDeTai, maUser, saved.getId());
        return helper.toDto(saved);
    }

    @Transactional
    public void markAsRead(String maDeTai, Long lastReadMsgId, String role, String maUser) {
        helper.layDeTaiHopLe(maDeTai, role, maUser);
        if (TopicAuthUtils.isBlank(maUser)) return;
        long targetId = helper.resolveLastMessageId(maDeTai, lastReadMsgId);
        helper.updateLastReadMessageId(maDeTai, maUser, targetId);
    }

    public List<TinNhanDTO> getUnreadMessages(String maDeTai, String role, String maUser) {
        helper.layDeTaiHopLe(maDeTai, role, maUser);
        long lastReadId = helper.getLastReadMessageId(maDeTai, maUser);
        List<TinNhan> unread = tinNhanRepo.findByMaDeTaiAndIdGreaterThanOrderByIdAsc(maDeTai, lastReadId);
        return helper.toDtoList(unread);
    }
}
