package com.soa.user.service;

import com.soa.user.dto.UserDTOs.GiangVienDTO;
import com.soa.user.dto.UserDTOs.SinhVienDTO;
import com.soa.user.entity.GiangVien;
import com.soa.user.entity.SinhVien;
import com.soa.user.repository.GiangVienRepository;
import com.soa.user.repository.KhoaRepository;
import com.soa.user.repository.LopRepository;
import com.soa.user.repository.SinhVienRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private SinhVienRepository sinhVienRepo;
    @Mock private GiangVienRepository giangVienRepo;
    @Mock private KhoaRepository khoaRepo;
    @Mock private LopRepository lopRepo;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(sinhVienRepo, giangVienRepo, khoaRepo, lopRepo);
    }

    @Test
    void createSinhVien_normalizesCodeAndSetsDefaultStatus() {
        SinhVienDTO req = new SinhVienDTO(
                " sv999 ", "Nguyễn Văn A", "SV999@QNU.EDU.VN", "0901234567",
                "CNTT", "CNTT", "K45A", 3.5, null);
        when(sinhVienRepo.existsByMaSv("SV999")).thenReturn(false);
        when(sinhVienRepo.save(any(SinhVien.class))).thenAnswer(inv -> inv.getArgument(0));

        SinhVienDTO result = userService.createSinhVien(req);

        assertEquals("SV999", result.maSv());
        assertEquals("sv999@qnu.edu.vn", result.email());
        assertEquals("DANG_HOC", result.trangThai());
    }

    @Test
    void createSinhVien_rejectsDuplicateCode() {
        SinhVienDTO req = new SinhVienDTO(
                "SV001", "Trùng Mã", "dup@qnu.edu.vn", null, null, "CNTT", "K45A", 3.0, null);
        when(sinhVienRepo.existsByMaSv("SV001")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> userService.createSinhVien(req));
        verify(sinhVienRepo, never()).save(any());
    }

    @Test
    void createSinhVien_rejectsInvalidGpa() {
        SinhVienDTO req = new SinhVienDTO(
                "SV888", "GPA Sai", "bad@qnu.edu.vn", null, null, "CNTT", "K45A", 4.5, null);

        assertThrows(IllegalArgumentException.class, () -> userService.createSinhVien(req));
        verify(sinhVienRepo, never()).save(any());
    }

    @Test
    void createGiangVien_savesNormalizedLecturer() {
        GiangVienDTO req = new GiangVienDTO(
                " gv99 ", "TS. Trần B", "GV99@QNU.EDU.VN", "0912345678",
                "Tiến sĩ", "CNTT", "KHMT", "AI");
        when(giangVienRepo.existsByMaGv("GV99")).thenReturn(false);
        when(giangVienRepo.save(any(GiangVien.class))).thenAnswer(inv -> inv.getArgument(0));

        GiangVienDTO result = userService.createGiangVien(req);

        assertEquals("GV99", result.maGv());
        assertEquals("gv99@qnu.edu.vn", result.email());
        assertEquals("TS. Trần B", result.hoTen());
    }
}
