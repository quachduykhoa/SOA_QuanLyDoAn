package com.soa.detai.service;

import com.soa.detai.dto.DeTaiDTOs.DuplicateCheckResult;
import com.soa.detai.entity.DeTai;
import com.soa.detai.repository.DeTaiRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TopicDuplicateServiceTest {

    @Mock
    private DeTaiRepository deTaiRepository;

    @InjectMocks
    private TopicDuplicateService duplicateService;

    private DeTai topic(String ma, String ten, String moTa, String dot, String khoa, String status) {
        DeTai dt = new DeTai();
        dt.setMaDeTai(ma);
        dt.setTenDeTai(ten);
        dt.setMoTa(moTa);
        dt.setMaDot(dot);
        dt.setMaKhoa(khoa);
        dt.setTrangThai(status);
        return dt;
    }

    @Test
    void blocksExactOrNearCopyFromPreviousYear() {
        when(deTaiRepository.findAll()).thenReturn(List.of(
                topic("DT2024_01", "Ứng dụng học sâu nhận diện bệnh lá lúa tại Bình Định",
                        "Sử dụng mạng CNN ResNet phân loại 4 loại bệnh phổ biến trên lá lúa.", "DOT2024", "CNTT", "DA_NGHIEM_THU")
        ));

        DuplicateCheckResult res = duplicateService.checkDuplicate(
                "Nghiên cứu ứng dụng học sâu nhận diện bệnh lá lúa tại Bình Định",
                "Sử dụng mạng CNN ResNet phân loại 4 loại bệnh trên lá lúa.", null);

        assertEquals("TRUNG_LAP_CAO", res.getMucDo());
        assertTrue(res.isBiChan());
        assertTrue(res.getTyLeCaoNhat() >= 85.0);
    }

    @Test
    void warnsOnContinuationTopicAcrossYears() {
        when(deTaiRepository.findAll()).thenReturn(List.of(
                topic("DT2024_02", "Hệ thống nhận diện bệnh lá lúa bằng mạng CNN",
                        "Xây dựng mô hình phân loại bệnh lá lúa trên tập ảnh nông nghiệp.", "DOT2024", "CNTT", "DA_NGHIEM_THU")
        ));

        DuplicateCheckResult res = duplicateService.checkDuplicate(
                "Nhận diện bệnh lá lúa bằng mạng CNN kết hợp cảm biến IoT",
                "Mở rộng mô hình phân loại bệnh lá lúa bằng cảnh báo sớm cho nông dân Quy Nhơn.", null);

        assertEquals("CANH_BAO_KE_THUA", res.getMucDo());
        assertFalse(res.isBiChan());
        assertFalse(res.getDanhSachTrung().isEmpty());
    }

    @Test
    void allowsDifferentTopicWithSharedAcademicStopWordsAndIgnoresCancelled() {
        when(deTaiRepository.findAll()).thenReturn(List.of(
                topic("DT2024_03", "Nghiên cứu xây dựng hệ thống quản lý thư viện số tại Trường Đại học Quy Nhơn",
                        "Quản lý mượn trả sách trực tuyến.", "DOT2024", "CNTT", "DA_NGHIEM_THU"),
                topic("DT2025_99", "Phân tích chuỗi cung ứng du lịch biển Quy Nhơn",
                        "Khảo sát doanh nghiệp du lịch.", "DOT2025", "KTKT", "DA_HUY")
        ));

        DuplicateCheckResult res = duplicateService.checkDuplicate(
                "Nghiên cứu xây dựng hệ thống phân tích chuỗi cung ứng du lịch biển Quy Nhơn",
                "Khảo sát hành vi du khách và tối ưu tour du lịch.", null);

        assertEquals("AN_TOAN", res.getMucDo());
        assertFalse(res.isBiChan());
        assertTrue(res.getTyLeCaoNhat() < 55.0);
    }
}
