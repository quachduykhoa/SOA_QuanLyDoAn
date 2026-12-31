package com.soa.storage.service;

import com.soa.storage.dto.StorageDTOs.BieuMauDTO;
import com.soa.storage.entity.BieuMau;
import com.soa.storage.helper.BieuMauHelper;
import com.soa.storage.helper.StorageHelper;
import com.soa.storage.repository.BieuMauRepository;
import com.soa.storage.repository.TaiLieuQuyenXemRepository;
import com.soa.storage.repository.TaiLieuRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BieuMauServiceTest {

    @Mock private BieuMauRepository bieuMauRepository;
    @Mock private TaiLieuRepository taiLieuRepository;
    @Mock private TaiLieuQuyenXemRepository quyenXemRepository;

    @TempDir
    Path tempDir;

    private BieuMauService bieuMauService;

    @BeforeEach
    void setUp() {
        StorageHelper storageHelper = new StorageHelper(taiLieuRepository, quyenXemRepository, null, null);
        BieuMauHelper bieuMauHelper = new BieuMauHelper(storageHelper);
        bieuMauService = new BieuMauService(bieuMauRepository, bieuMauHelper);
        ReflectionTestUtils.setField(bieuMauService, "uploadDir", tempDir.toString());
        when(bieuMauRepository.count()).thenReturn(1L);
        bieuMauService.init();
    }

    @Test
    void onlyQuanLyCanUploadAndDeleteOfficialTemplates() {
        MockMultipartFile pdf = new MockMultipartFile(
                "file", "mau-moi.pdf", "application/pdf", "%PDF-1.4\ncontent".getBytes());

        assertThrows(SecurityException.class, () ->
                bieuMauService.uploadBieuMau(null, "Mẫu mới", "Mô tả", "ADMIN", "AD01", pdf));
        assertThrows(SecurityException.class, () ->
                bieuMauService.uploadBieuMau(null, "Mẫu mới", "Mô tả", "SINH_VIEN", "SV01", pdf));

        when(bieuMauRepository.existsByMaMau("mau-t06-bien-ban")).thenReturn(false);
        when(bieuMauRepository.save(any(BieuMau.class))).thenAnswer(inv -> {
            BieuMau bm = inv.getArgument(0);
            bm.setId(99L);
            return bm;
        });

        BieuMauDTO created = bieuMauService.uploadBieuMau(
                null, "Mẫu T06 Biên bản", "Biên bản họp", "QUAN_LY", "QL01", pdf);
        assertEquals("mau-t06-bien-ban", created.maMau());
        assertEquals("QL01", created.nguoiDang());

        BieuMau entity = new BieuMau("mau-t06-bien-ban", "Mẫu T06", "", "mau-moi.pdf", "bieu-mau/x.pdf", 10L, "QL01");
        entity.setId(99L);
        when(bieuMauRepository.findById(99L)).thenReturn(Optional.of(entity));

        assertThrows(SecurityException.class, () -> bieuMauService.deleteBieuMau(99L, "ADMIN"));
        bieuMauService.deleteBieuMau(99L, "QUAN_LY");
        verify(bieuMauRepository).delete(entity);
    }
}
