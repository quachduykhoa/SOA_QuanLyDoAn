package com.soa.council.service.interfaces;

import com.soa.council.dto.CouncilDTOs.*;
import java.util.List;

public interface ICouncilService {
    HoiDongDTO taoHoiDong(TaoHoiDongRequest req, String authRole);
    List<HoiDongDTO> getAllHoiDong();
    HoiDongDTO getHoiDongByMa(String maHoiDong);
    ThanhVienHoiDongDTO phanCongGiangVien(String maHoiDong, PhanCongGVRequest req, String authRole);
    PhanCongDeTaiDTO ganDeTai(String maHoiDong, GanDeTaiRequest req, String authRole);
    void xoaHoiDong(String maHoiDong, String authRole);
    void xoaThanhVien(String maHoiDong, Long thanhVienId, String authRole);
    void goDeTai(String maHoiDong, Long phanCongId, String authRole);
}
