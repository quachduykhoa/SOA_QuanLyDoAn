package com.soa.chat.controller;

import com.soa.chat.dto.ApiResponse;
import com.soa.chat.dto.ChatDTOs.*;
import com.soa.chat.service.WsTicketService;
import com.soa.chat.service.interfaces.IChatService;
import com.soa.common.util.AuthHeaderUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

    private final IChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;
    private final WsTicketService wsTicketService;

    public ChatController(IChatService chatService,
                          SimpMessagingTemplate messagingTemplate,
                          WsTicketService wsTicketService) {
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
        this.wsTicketService = wsTicketService;
    }

    @PostMapping("/ws-ticket")
    public ResponseEntity<ApiResponse<Map<String, Object>>> issueWsTicket(
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh,
            @RequestHeader(value = "X-Auth-Name", required = false) String authName,
            @RequestHeader(value = "X-Auth-Name-B64", required = false) String authNameB64) {
        String ticket = wsTicketService.issueTicket(authRole, authMaDinhDanh, AuthHeaderUtils.decodeAuthName(authNameB64, authName));
        return ResponseEntity.ok(ApiResponse.ok("Cấp vé WebSocket thành công",
                Map.of("ticket", ticket, "expiresInSeconds", WsTicketService.TICKET_TTL_SECONDS)));
    }

    @GetMapping("/phong-cua-toi")
    public ResponseEntity<ApiResponse<List<PhongChatDTO>>> getMyRooms(
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(chatService.getMyRooms(authRole, authMaDinhDanh)));
    }

    @GetMapping("/{maDeTai}/tin-nhan")
    public ResponseEntity<ApiResponse<LichSuChatResponse>> getHistory(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(chatService.getChatHistory(maDeTai, authRole, authMaDinhDanh)));
    }

    @PostMapping("/{maDeTai}/tin-nhan")
    public ResponseEntity<ApiResponse<TinNhanDTO>> sendMessageRest(
            @PathVariable String maDeTai,
            @RequestBody GuiTinNhanRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh,
            @RequestHeader(value = "X-Auth-Name", required = false) String authName,
            @RequestHeader(value = "X-Auth-Name-B64", required = false) String authNameB64) {
        TinNhanDTO saved = chatService.sendMessage(maDeTai, req != null ? req.getNoiDung() : null,
                authRole, authMaDinhDanh, AuthHeaderUtils.decodeAuthName(authNameB64, authName));
        messagingTemplate.convertAndSend("/topic/detai/" + maDeTai, saved);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Gửi tin nhắn thành công", saved));
    }

    @PutMapping("/{maDeTai}/da-doc")
    public ResponseEntity<ApiResponse<Void>> markAsRead(
            @PathVariable String maDeTai,
            @RequestBody(required = false) DanhDauDaDocRequest req,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        chatService.markAsRead(maDeTai, req != null ? req.getLastReadMsgId() : null, authRole, authMaDinhDanh);
        return ResponseEntity.ok(ApiResponse.ok("Đã đánh dấu đã đọc", null));
    }

    @GetMapping("/{maDeTai}/chua-doc")
    public ResponseEntity<ApiResponse<List<TinNhanDTO>>> getUnreadMessages(
            @PathVariable String maDeTai,
            @RequestHeader(value = "X-Auth-Role", required = false) String authRole,
            @RequestHeader(value = "X-Auth-MaDinhDanh", required = false) String authMaDinhDanh) {
        return ResponseEntity.ok(ApiResponse.ok(chatService.getUnreadMessages(maDeTai, authRole, authMaDinhDanh)));
    }

    @MessageMapping("/chat/{maDeTai}")
    public void handleWebSocketMessage(
            @DestinationVariable String maDeTai,
            @Payload GuiTinNhanRequest payload,
            SimpMessageHeaderAccessor headerAccessor) {
        Map<String, Object> sessionAttrs = headerAccessor.getSessionAttributes();
        String authRole = sessionAttrs != null ? String.valueOf(sessionAttrs.getOrDefault("authRole", "")) : "";
        String authMaDinhDanh = sessionAttrs != null ? String.valueOf(sessionAttrs.getOrDefault("authMaDinhDanh", "")) : "";
        String authName = sessionAttrs != null ? String.valueOf(sessionAttrs.getOrDefault("authName", "")) : "";

        TinNhanDTO saved = chatService.sendMessage(maDeTai, payload != null ? payload.getNoiDung() : null,
                authRole, authMaDinhDanh, authName);
        messagingTemplate.convertAndSend("/topic/detai/" + maDeTai, saved);
    }
}
