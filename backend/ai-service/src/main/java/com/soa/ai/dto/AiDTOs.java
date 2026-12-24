package com.soa.ai.dto;

import java.time.LocalDateTime;

public class AiDTOs {

    public record SemanticSearchRequest(String query, String loai, Integer topK) {
        public SemanticSearchRequest {
            if (loai == null) loai = "ALL";
            if (topK == null) topK = 10;
        }
    }

    public record SemanticSearchItem(
            String loaiDoiTuong, String maDoiTuong, String maDeTai,
            String tieuDe, String moTaNgan, double similarityScore, Object chiTiet) {}

    public record TomTatChatResponse(
            String maDeTai, int soTinChuaDoc, Long denMsgId,
            String noiDungTomTat, String nguonXuLy, LocalDateTime thoiGianTao) {}

    public record DeTaiClientDTO(
            String maDeTai, String tenDeTai, String moTa, String linhVuc,
            String maSvChuNhiem, String maGvhd, String tenGvhd,
            Integer soLuongHienTai, Integer soLuongToiDa, String trangThai) {}

    public record TaiLieuClientDTO(
            Long id, String maDeTai, String tenFile, String loaiTaiLieu,
            Long kichThuoc, String nguoiUpload, String cheDoXem, LocalDateTime ngayUpload) {}

    public record TinNhanClientDTO(
            Long id, String maDeTai, String maNguoiGui, String tenNguoiGui,
            String vaiTro, String noiDung, LocalDateTime thoiGian) {}
}
