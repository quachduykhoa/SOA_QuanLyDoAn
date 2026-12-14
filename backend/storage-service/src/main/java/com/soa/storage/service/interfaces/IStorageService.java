package com.soa.storage.service.interfaces;

import com.soa.storage.dto.StorageDTOs.CapNhatQuyenXemRequest;
import com.soa.storage.dto.StorageDTOs.HoSoDeTaiStatusDTO;
import com.soa.storage.dto.StorageDTOs.TaiLieuDTO;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface IStorageService {
    TaiLieuDTO uploadFile(String maDeTai, String loaiTaiLieu, String cheDoXem, List<String> danhSachNguoiXem,
                          String authRole, String authMaDinhDanh, String authUser, MultipartFile file);
    List<TaiLieuDTO> getTaiLieuByDeTai(String maDeTai, String authRole, String authMaDinhDanh);
    List<TaiLieuDTO> getAllTaiLieu(String q, String loaiTaiLieu, String maDeTai, String authRole, String authMaDinhDanh);
    TaiLieuDTO updateVisibility(Long id, CapNhatQuyenXemRequest req, String authRole, String authMaDinhDanh);
    Resource downloadFile(Long id, String authRole, String authMaDinhDanh);
    TaiLieuDTO getTaiLieuById(Long id, String authRole, String authMaDinhDanh);
    void deleteFile(Long id, String authRole, String authMaDinhDanh);
    boolean checkUploadPermission(String maDeTai, String authRole, String authMaDinhDanh);
    HoSoDeTaiStatusDTO getHoSoStatus(String maDeTai);
}
