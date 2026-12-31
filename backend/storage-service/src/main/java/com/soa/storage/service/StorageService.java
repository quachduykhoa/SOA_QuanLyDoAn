package com.soa.storage.service;

import com.soa.common.util.TopicAuthUtils;
import com.soa.storage.client.CouncilClient;
import com.soa.storage.client.DeTaiClient;
import com.soa.storage.dto.StorageDTOs.*;
import com.soa.storage.entity.TaiLieu;
import com.soa.storage.helper.StorageHelper;
import com.soa.storage.repository.TaiLieuQuyenXemRepository;
import com.soa.storage.repository.TaiLieuRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.util.*;

@Service
public class StorageService {

    private static final Map<String, String> SEED_TEMPLATES = Map.of(
            "DT01_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
            "DT02_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
            "DT03_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
            "DT03_Bao_Cao_Tien_Do.docx", "templates/mau-03-bao-cao-tong-ket.docx",
            "DT04_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
            "DT04_Bao_Cao_Nghiem_Thu.docx", "templates/mau-03-bao-cao-tong-ket.docx",
            "DT05_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
            "DT05_Bao_Cao_Nghiem_Thu.docx", "templates/mau-03-bao-cao-tong-ket.docx",
            "Quy_Che_NCKH_QNU_845.pdf", "templates/quy-che-nckh.pdf"
    );

    private final TaiLieuRepository taiLieuRepository;
    private final TaiLieuQuyenXemRepository quyenXemRepository;
    private final StorageHelper storageHelper;

    @Value("${app.storage.upload-dir}")
    private String uploadDir;

    private Path rootPath;

    @Autowired
    public StorageService(TaiLieuRepository taiLieuRepository,
                          TaiLieuQuyenXemRepository quyenXemRepository,
                          StorageHelper storageHelper) {
        this.taiLieuRepository = taiLieuRepository;
        this.quyenXemRepository = quyenXemRepository;
        this.storageHelper = storageHelper;
    }

    public StorageService(TaiLieuRepository taiLieuRepository,
                          TaiLieuQuyenXemRepository quyenXemRepository,
                          DeTaiClient deTaiClient,
                          CouncilClient councilClient) {
        this(taiLieuRepository, quyenXemRepository,
                new StorageHelper(taiLieuRepository, quyenXemRepository, deTaiClient, councilClient));
    }

    @PostConstruct
    public void init() {
        rootPath = storageHelper.initStorageRoot(uploadDir, SEED_TEMPLATES);
    }

    public boolean checkUploadPermission(String maDeTai, String role, String maUser) {
        return storageHelper.canManageTopic(storageHelper.fetchTopicInfo(maDeTai, false), role, maUser);
    }

    @Transactional
    public TaiLieuDTO uploadFile(String maDeTai, String loaiTaiLieu, String cheDoXem,
                                 List<String> viewers, String role, String maUser,
                                 String authUser, MultipartFile file) {
        return storageHelper.executeUpload(
                rootPath, maDeTai, loaiTaiLieu, cheDoXem, viewers, role, maUser, authUser, file);
    }

    public HoSoDeTaiStatusDTO getHoSoStatus(String maDeTai) {
        String code = TopicAuthUtils.requireText(maDeTai, "Mã đề tài không được để trống");
        return storageHelper.buildDocumentStatus(code, taiLieuRepository.findByMaDeTaiOrderByNgayUploadDesc(code));
    }

    public List<TaiLieuDTO> getAllTaiLieu(String q, String loai, String maDeTai,
                                          String role, String maUser) {
        List<TaiLieu> source = storageHelper.fetchDocumentsSource(maDeTai);
        return storageHelper.locTaiLieuDuocXem(source, q, loai, role, maUser);
    }

    @Transactional
    public TaiLieuDTO updateVisibility(Long id, CapNhatQuyenXemRequest req, String role, String maUser) {
        return storageHelper.executeUpdateVisibility(findByIdOrThrow(id), req, role, maUser);
    }

    public FileDownload downloadFile(Long id, String role, String maUser) {
        TaiLieu tl = findByIdOrThrow(id);
        storageHelper.requireCanDownload(tl, role, maUser);
        return storageHelper.loadFileResource(rootPath, tl);
    }

    @Transactional
    public void deleteFile(Long id, String role, String maUser) {
        TaiLieu tl = findByIdOrThrow(id);
        DeTaiClientDTO dt = storageHelper.fetchTopicInfo(tl.getMaDeTai(), false);
        storageHelper.requireCanManageTopic(dt, role, maUser, "Bạn không có quyền xóa tài liệu này");
        storageHelper.checkDeleteAllowed(tl, dt);
        quyenXemRepository.deleteByTaiLieuId(id);
        taiLieuRepository.delete(tl);
        storageHelper.deleteFileQuietly(storageHelper.resolveFilePath(rootPath, tl.getDuongDan()));
    }

    private TaiLieu findByIdOrThrow(Long id) {
        return taiLieuRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài liệu: " + id));
    }
}
