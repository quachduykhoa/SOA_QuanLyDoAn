package com.soa.chat.dto;

import java.time.LocalDateTime;
import java.util.List;

public class ChatDTOs {

    public record TinNhanDTO(
            Long id, String maDeTai, String maNguoiGui, String tenNguoiGui,
            String vaiTro, String noiDung, LocalDateTime thoiGian) {}

    public record GuiTinNhanRequest(String noiDung) {}

    public record LichSuChatResponse(
            String maDeTai, String tenDeTai, Long lastReadMsgId,
            long soTinChuaDoc, List<TinNhanDTO> messages) {}

    public record PhongChatDTO(
            String maDeTai, String tenDeTai, String tenGvhd,
            long soTinChuaDoc, String tinNhanCuoi) {}

    public record DanhDauDaDocRequest(Long lastReadMsgId) {}

    public record ThanhVienClientDTO(String maSv, String hoTen, String vaiTroThanhVien) {}

    public record DeTaiClientDTO(
            String maDeTai, String tenDeTai, String maSvChuNhiem, String maGvhd,
            String tenGvhd, String maKhoa, String trangThai, List<ThanhVienClientDTO> thanhVienList) {}
}
