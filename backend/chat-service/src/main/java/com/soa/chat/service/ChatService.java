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
    private final ChatHelper chatHelper;

    @Autowired
    public ChatService(TinNhanRepository tinNhanRepo, ChatHelper chatHelper) {
        this.tinNhanRepo = tinNhanRepo;
        this.chatHelper = chatHelper;
    }

    public ChatService(TinNhanRepository tinNhanRepo,
                       ChatDaDocRepository chatDaDocRepo,
                       DeTaiClient deTaiClient) {
        this(tinNhanRepo, new ChatHelper(tinNhanRepo, chatDaDocRepo, deTaiClient));
    }

    public DeTaiClientDTO verifyParticipant(String maDeTai, String role, String maUser) {
        return chatHelper.layDeTaiHopLe(maDeTai, role, maUser);
    }

    public List<PhongChatDTO> getMyRooms(String role, String maUser) {
        return chatHelper.buildMyRooms(role, maUser);
    }

    public LichSuChatResponse getChatHistory(String maDeTai, String role, String maUser) {
        DeTaiClientDTO dt = chatHelper.layDeTaiHopLe(maDeTai, role, maUser);
        List<TinNhan> all = tinNhanRepo.findByMaDeTaiOrderByIdAsc(maDeTai);
        long lastReadId = chatHelper.getLastReadMessageId(maDeTai, maUser);
        long unread = TopicAuthUtils.isBlank(maUser) ? 0L
                : tinNhanRepo.countByMaDeTaiAndIdGreaterThanAndMaNguoiGuiNot(maDeTai, lastReadId, maUser);
        return new LichSuChatResponse(maDeTai, dt.tenDeTai(), lastReadId, unread, chatHelper.toDtoList(all));
    }

    @Transactional
    public TinNhanDTO sendMessage(String maDeTai, String noiDung,
                                  String role, String maUser, String tenUser) {
        TinNhan msg = chatHelper.buildMessage(maDeTai, noiDung, role, maUser, tenUser);
        chatHelper.layDeTaiHopLe(maDeTai, role, maUser);
        TinNhan saved = tinNhanRepo.save(msg);
        chatHelper.updateLastReadMessageId(maDeTai, maUser, saved.getId());
        return chatHelper.toDto(saved);
    }

    @Transactional
    public void markAsRead(String maDeTai, Long lastReadMsgId, String role, String maUser) {
        chatHelper.layDeTaiHopLe(maDeTai, role, maUser);
        if (TopicAuthUtils.isBlank(maUser)) return;
        long targetId = chatHelper.resolveLastMessageId(maDeTai, lastReadMsgId);
        chatHelper.updateLastReadMessageId(maDeTai, maUser, targetId);
    }

    public List<TinNhanDTO> getUnreadMessages(String maDeTai, String role, String maUser) {
        chatHelper.layDeTaiHopLe(maDeTai, role, maUser);
        long lastReadId = chatHelper.getLastReadMessageId(maDeTai, maUser);
        List<TinNhan> unread = tinNhanRepo.findByMaDeTaiAndIdGreaterThanOrderByIdAsc(maDeTai, lastReadId);
        return chatHelper.toDtoList(unread);
    }
}
