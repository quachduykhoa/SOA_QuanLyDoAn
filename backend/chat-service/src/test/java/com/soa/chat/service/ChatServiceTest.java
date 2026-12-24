package com.soa.chat.service;

import com.soa.chat.client.DeTaiClient;
import com.soa.chat.dto.ApiResponse;
import com.soa.chat.dto.ChatDTOs.*;
import com.soa.chat.entity.ChatDaDoc;
import com.soa.chat.entity.TinNhan;
import com.soa.chat.repository.ChatDaDocRepository;
import com.soa.chat.repository.TinNhanRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock private TinNhanRepository tinNhanRepository;
    @Mock private ChatDaDocRepository chatDaDocRepository;
    @Mock private DeTaiClient deTaiClient;

    @InjectMocks
    private ChatService chatService;

    private DeTaiClientDTO sampleTopic() {
        DeTaiClientDTO dt = new DeTaiClientDTO();
        dt.setMaDeTai("DT01");
        dt.setTenDeTai("IoT Smart Farm");
        dt.setMaGvhd("GV001");
        dt.setMaSvChuNhiem("SV001");
        dt.setMaKhoa("CNTT");
        dt.setTrangThai("DA_DUYET");

        ThanhVienClientDTO tv = new ThanhVienClientDTO();
        tv.setMaSv("SV001");
        tv.setHoTen("Võ Đại Lộc");
        dt.setThanhVienList(List.of(tv));
        return dt;
    }

    @Test
    void groupMemberAndAdvisorCanSendAndReadUnreadMessages() {
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(sampleTopic()));

        TinNhan saved = new TinNhan();
        saved.setId(5L);
        saved.setMaDeTai("DT01");
        saved.setMaNguoiGui("GV001");
        saved.setTenNguoiGui("TS. Hùng");
        saved.setVaiTro("GIANG_VIEN");
        saved.setNoiDung("Kiểm tra tiến độ nhé");

        when(tinNhanRepository.save(any(TinNhan.class))).thenReturn(saved);
        when(chatDaDocRepository.findByMaDeTaiAndMaNguoiDung(any(), any())).thenReturn(Optional.empty());

        TinNhanDTO dto = chatService.sendMessage("DT01", "Kiểm tra tiến độ nhé", "GIANG_VIEN", "GV001", "TS. Hùng");
        assertEquals(5L, dto.getId());

        ChatDaDoc readStatus = new ChatDaDoc();
        readStatus.setLastReadMsgId(2L);
        when(chatDaDocRepository.findByMaDeTaiAndMaNguoiDung("DT01", "SV001")).thenReturn(Optional.of(readStatus));
        when(tinNhanRepository.findByMaDeTaiAndIdGreaterThanOrderByIdAsc("DT01", 2L)).thenReturn(List.of(saved));

        List<TinNhanDTO> unread = chatService.getUnreadMessages("DT01", "SINH_VIEN", "SV001");
        assertEquals(1, unread.size());
        assertEquals(5L, unread.get(0).getId());
    }

    @Test
    void outsiderBlockedAndUniversityManagerAllowedInGroupChat() {
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(sampleTopic()));
        when(tinNhanRepository.findByMaDeTaiOrderByIdAsc("DT01")).thenReturn(List.of());
        assertThrows(SecurityException.class,
                () -> chatService.getChatHistory("DT01", "SINH_VIEN", "SV999"));
        assertDoesNotThrow(() -> chatService.getChatHistory("DT01", "QUAN_LY", "QL01"));
    }

    @Test
    void unapprovedTopicBlockedAndFilteredFromChatRooms() {
        DeTaiClientDTO pending = sampleTopic();
        pending.setTrangThai("CHO_DUYET");
        when(deTaiClient.getDeTaiByMa("DT01")).thenReturn(ApiResponse.ok(pending));
        assertThrows(IllegalStateException.class,
                () -> chatService.getChatHistory("DT01", "SINH_VIEN", "SV001"));

        when(deTaiClient.getDeTaiCuaToi("SINH_VIEN", "SV001")).thenReturn(ApiResponse.ok(List.of(pending)));
        assertTrue(chatService.getMyRooms("SINH_VIEN", "SV001").isEmpty());
    }
}
