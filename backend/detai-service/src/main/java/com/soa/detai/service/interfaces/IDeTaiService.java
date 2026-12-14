package com.soa.detai.service.interfaces;

import com.soa.detai.dto.DeTaiDTOs.*;
import java.util.List;

public interface IDeTaiService {
    List<DeTaiDTO> getAllDeTai(String trangThai);
    PageResult<DeTaiDTO> timKiemDeTai(String q, String trangThai, String linhVuc, int page, int size);
    DeTaiDTO getDeTaiByMa(String maDeTai);
    List<ThanhVienDeTaiDTO> getThanhVienDeTai(String maDeTai);
    List<DeTaiDTO> getDeTaiCuaToi(String maDinhDanh, String role);
    DeTaiDTO createDeTai(TaoDeTaiRequest req);
    DeTaiDTO updateDeTai(String maDeTai, TaoDeTaiRequest req);
    DeTaiDTO updateDeTai(String maDeTai, TaoDeTaiRequest req, String authRole, String authMaDinhDanh);
    void deleteDeTai(String maDeTai);
    void deleteDeTai(String maDeTai, String authRole, String authMaDinhDanh);
    DeTaiDTO duyetDeTai(String maDeTai);
    DeTaiDTO duyetDeTai(String maDeTai, String authRole, String authMaDinhDanh);
    DeTaiDTO xetDuyetThuyetMinh(String maDeTai, boolean chapNhan, String lyDo, String authRole, String authMaDinhDanh);
    DeTaiDTO nopBaoCaoNghiemThu(String maDeTai, String authRole, String authMaDinhDanh);
    DeTaiDTO huyDeTai(String maDeTai);
    DeTaiDTO huyDeTai(String maDeTai, String authRole, String authMaDinhDanh);
    DeTaiDTO boHuyDeTai(String maDeTai, String authRole, String authMaDinhDanh);
    DeTaiDTO giaHanDeTai(String maDeTai);
    DeTaiDTO giaHanDeTai(String maDeTai, String authRole, String authMaDinhDanh);
    DeTaiDTO nghiemThuDeTai(String maDeTai, String authRole, String authMaDinhDanh);
    DeTaiDTO phanCongDaiDien(String maDeTai, String maSv, String authRole, String authMaDinhDanh);

    DangKyDTO dangKyDeTai(DangKyRequest req);
    List<ThanhVienDeTaiDTO> getDanhSachChoDuyet(String maDeTai, String q, String authRole, String authMaDinhDanh);
    DeTaiDTO duyetThanhVien(String maDeTai, Long dangKyId, boolean chapNhan, String authRole, String authMaDinhDanh);
    DeTaiDTO kickThanhVien(String maDeTai, Long dangKyId, String authRole, String authMaDinhDanh);
    DangKyDTO yeuCauRutDangKy(Long id, String authRole, String authMaSv);
    DangKyDTO boRutDangKy(Long id, String authRole, String authMaSv);
    void huyDangKy(Long id);
    void huyDangKy(Long id, String authRole, String authMaSv);
}
