package com.soa.storage.service;

import com.soa.storage.dto.StorageDTOs.BieuMauDTO;
import com.soa.storage.dto.StorageDTOs.FileDownload;
import com.soa.storage.entity.BieuMau;
import com.soa.storage.helper.BieuMauHelper;
import com.soa.storage.repository.BieuMauRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@Service
public class BieuMauService {

    private final BieuMauRepository bieuMauRepository;
    private final BieuMauHelper bieuMauHelper;

    @Value("${app.storage.upload-dir}")
    private String uploadDir;

    private Path rootPath;

    public BieuMauService(BieuMauRepository bieuMauRepository, BieuMauHelper bieuMauHelper) {
        this.bieuMauRepository = bieuMauRepository;
        this.bieuMauHelper = bieuMauHelper;
    }

    @PostConstruct
    public void init() {
        rootPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        bieuMauHelper.seedDefaultTemplates(rootPath, bieuMauRepository);
    }

    public List<BieuMauDTO> getAllBieuMau() {
        return bieuMauRepository.findAllByOrderByIdAsc().stream()
                .map(bieuMauHelper::toDto)
                .toList();
    }

    @Transactional
    public BieuMauDTO uploadBieuMau(String maMau, String tieuDe, String moTa,
                                    String authRole, String authMaDinhDanh, MultipartFile file) {
        return bieuMauHelper.luuBieuMauMoi(rootPath, maMau, tieuDe, moTa, authRole, authMaDinhDanh, file, bieuMauRepository);
    }

    public FileDownload downloadBieuMau(String maMau) {
        String key = maMau != null ? maMau.trim().toLowerCase() : "";
        BieuMau bm = bieuMauRepository.findByMaMau(key)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy biểu mẫu chuẩn: " + maMau));
        return bieuMauHelper.taiFileBieuMau(rootPath, bm);
    }

    public MediaType resolveMediaType(String filename) {
        return bieuMauHelper.resolveMediaType(filename);
    }

    @Transactional
    public void deleteBieuMau(Long id, String authRole) {
        BieuMau bm = bieuMauRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy biểu mẫu: " + id));
        bieuMauHelper.xoaBieuMau(rootPath, bm, authRole, bieuMauRepository);
    }
}
