package com.soa.chat.service.interfaces;

import com.soa.chat.dto.ChatDTOs.*;
import java.util.List;

public interface IChatService {
    List<PhongChatDTO> getMyRooms(String authRole, String authMaDinhDanh);
    LichSuChatResponse getChatHistory(String maDeTai, String authRole, String authMaDinhDanh);
    TinNhanDTO sendMessage(String maDeTai, String noiDung, String authRole, String authMaDinhDanh, String authName);
    void markAsRead(String maDeTai, Long lastReadMsgId, String authRole, String authMaDinhDanh);
    List<TinNhanDTO> getUnreadMessages(String maDeTai, String authRole, String authMaDinhDanh);
}
