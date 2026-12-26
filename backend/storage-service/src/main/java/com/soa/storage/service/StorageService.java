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
            "DT03_Bao_Cao_Tien_Do.docx", "templates/mau-02-phieu-de-xuat.docx",
            "DT04_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
            "DT04_Bao_Cao_Nghiem_Thu.docx", "templates/mau-03-bao-cao-tong-ket.docx",
            "DT05_Thuyet_Minh.docx", "templates/mau-01-thuyet-minh.docx",
            "DT05_Bao_Cao_Nghiem_Thu.docx", "templates/mau-03-bao-cao-tong-ket.docx",
            "Quy_Che_NCKH_QNU_845.pdf", "templates/quy-che-nckh.pdf"
    );

    private final TaiLieuRepository taiLieuRepository;
    private final TaiLieuQuyenXemRepository quyenXemRepository;
    private final StorageHelper helper;

    @Value("${app.storage.upload-dir}")
    private String uploadDir;

    private Path rootPath;

    @Autowired
    public StorageService(TaiLieuRepository taiLieuRepository,
                          TaiLieuQuyenXemRepository quyenXemRepository,
                          StorageHelper helper) {
        this.taiLieuRepository = taiLieuRepository;
        this.quyenXemRepository = quyenXemRepository;
        this.helper = helper;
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
        rootPath = helper.initStorageRoot(uploadDir, SEED_TEMPLATES);
    }

    public boolean checkUploadPermission(String maDeTai, String role, String maUser) {
        return helper.canManageTopic(helper.fetchTopicInfo(maDeTai, false), role, maUser);
    }

    @Transactional
    public TaiLieuDTO uploadFile(String maDeTai, String loaiTaiLieu, String cheDoXem,
                                 List<String> viewers, String role, String maUser,
                                 String authUser, MultipartFile file) {
        return helper.executeUpload(
                rootPath, maDeTai, loaiTaiLieu, cheDoXem, viewers, role, maUser, authUser, file);
    }

    public HoSoDeTaiStatusDTO getHoSoStatus(String maDeTai) {
        String code = TopicAuthUtils.requireText(maDeTai, "Mã đề tài không được để trống");
        return helper.buildDocumentStatus(code, taiLieuRepository.findByMaDeTaiOrderByNgayUploadDesc(code));
    }

    public List<TaiLieuDTO> getAllTaiLieu(String q, String loai, String maDeTai,
                                          String role, String maUser) {
        List<TaiLieu> source = helper.fetchDocumentsSource(maDeTai);
        return helper.locTaiLieuDuocXem(source, q, loai, role, maUser);
    }

    @Transactional
    public TaiLieuDTO updateVisibility(Long id, CapNhatQuyenXemRequest req, String role, String maUser) {
        return helper.executeUpdateVisibility(findByIdOrThrow(id), req, role, maUser);
    }

    public FileDownload downloadFile(Long id, String role, String maUser) {
        TaiLieu tl = findByIdOrThrow(id);
        helper.requireCanDownload(tl, role, maUser);
        return helper.loadFileResource(rootPath, tl);
    }

    @Transactional
    public void deleteFile(Long id, String role, String maUser) {
        TaiLieu tl = findByIdOrThrow(id);
        DeTaiClientDTO dt = helper.fetchTopicInfo(tl.getMaDeTai(), false);
        helper.requireCanManageTopic(dt, role, maUser, "Bạn không có quyền xóa tài liệu này");
        helper.checkDeleteAllowed(tl, dt);
        quyenXemRepository.deleteByTaiLieuId(id);
        taiLieuRepository.delete(tl);
        helper.deleteFileQuietly(helper.resolveFilePath(rootPath, tl.getDuongDan()));
    }

    private TaiLieu findByIdOrThrow(Long id) {
        return taiLieuRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài liệu: " + id));
    }
}
