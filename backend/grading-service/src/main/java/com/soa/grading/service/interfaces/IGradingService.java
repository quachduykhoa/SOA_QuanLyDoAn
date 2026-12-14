package com.soa.grading.service.interfaces;

import com.soa.grading.dto.GradingDTOs.*;
import java.util.List;

public interface IGradingService {
    DiemDTO nhapDiem(NhapDiemRequest req);
    DiemDTO nhapDiem(NhapDiemRequest req, String authRole, String authMaDinhDanh, String authName);
    DiemDTO suaDiem(Long id, NhapDiemRequest req);
    DiemDTO suaDiem(Long id, NhapDiemRequest req, String authRole, String authMaDinhDanh);
    void xoaDiem(Long id, String authRole, String authMaDinhDanh);
    List<DiemDTO> getDiemByDeTai(String maDeTai);
    DiemTrungBinhDTO tinhDiemTrungBinh(String maDeTai);
    DiemTrungBinhDTO tinhDiemTrungBinh(String maDeTai, String loaiDiem);
}
