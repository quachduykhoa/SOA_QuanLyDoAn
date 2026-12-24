package com.soa.chat.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ChatDTOs {

    public static class TinNhanDTO {
        private Long id;
        private String maDeTai;
        private String maNguoiGui;
        private String tenNguoiGui;
        private String vaiTro;
        private String noiDung;
        private LocalDateTime thoiGian;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getMaNguoiGui() { return maNguoiGui; }
        public void setMaNguoiGui(String maNguoiGui) { this.maNguoiGui = maNguoiGui; }
        public String getTenNguoiGui() { return tenNguoiGui; }
        public void setTenNguoiGui(String tenNguoiGui) { this.tenNguoiGui = tenNguoiGui; }
        public String getVaiTro() { return vaiTro; }
        public void setVaiTro(String vaiTro) { this.vaiTro = vaiTro; }
        public String getNoiDung() { return noiDung; }
        public void setNoiDung(String noiDung) { this.noiDung = noiDung; }
        public LocalDateTime getThoiGian() { return thoiGian; }
        public void setThoiGian(LocalDateTime thoiGian) { this.thoiGian = thoiGian; }
    }

    public static class GuiTinNhanRequest {
        private String noiDung;

        public String getNoiDung() { return noiDung; }
        public void setNoiDung(String noiDung) { this.noiDung = noiDung; }
    }

    public static class LichSuChatResponse {
        private String maDeTai;
        private String tenDeTai;
        private Long lastReadMsgId;
        private long soTinChuaDoc;
        private List<TinNhanDTO> messages = new ArrayList<>();

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTenDeTai() { return tenDeTai; }
        public void setTenDeTai(String tenDeTai) { this.tenDeTai = tenDeTai; }
        public Long getLastReadMsgId() { return lastReadMsgId; }
        public void setLastReadMsgId(Long lastReadMsgId) { this.lastReadMsgId = lastReadMsgId; }
        public long getSoTinChuaDoc() { return soTinChuaDoc; }
        public void setSoTinChuaDoc(long soTinChuaDoc) { this.soTinChuaDoc = soTinChuaDoc; }
        public List<TinNhanDTO> getMessages() { return messages; }
        public void setMessages(List<TinNhanDTO> messages) { this.messages = messages; }
    }

    public static class PhongChatDTO {
        private String maDeTai;
        private String tenDeTai;
        private String tenGvhd;
        private long soTinChuaDoc;
        private String tinNhanCuoi;

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTenDeTai() { return tenDeTai; }
        public void setTenDeTai(String tenDeTai) { this.tenDeTai = tenDeTai; }
        public String getTenGvhd() { return tenGvhd; }
        public void setTenGvhd(String tenGvhd) { this.tenGvhd = tenGvhd; }
        public long getSoTinChuaDoc() { return soTinChuaDoc; }
        public void setSoTinChuaDoc(long soTinChuaDoc) { this.soTinChuaDoc = soTinChuaDoc; }
        public String getTinNhanCuoi() { return tinNhanCuoi; }
        public void setTinNhanCuoi(String tinNhanCuoi) { this.tinNhanCuoi = tinNhanCuoi; }
    }

    public static class DanhDauDaDocRequest {
        private Long lastReadMsgId;

        public Long getLastReadMsgId() { return lastReadMsgId; }
        public void setLastReadMsgId(Long lastReadMsgId) { this.lastReadMsgId = lastReadMsgId; }
    }

    public static class ThanhVienClientDTO {
        private String maSv;
        private String hoTen;
        private String vaiTroThanhVien;

        public String getMaSv() { return maSv; }
        public void setMaSv(String maSv) { this.maSv = maSv; }
        public String getHoTen() { return hoTen; }
        public void setHoTen(String hoTen) { this.hoTen = hoTen; }
        public String getVaiTroThanhVien() { return vaiTroThanhVien; }
        public void setVaiTroThanhVien(String vaiTroThanhVien) { this.vaiTroThanhVien = vaiTroThanhVien; }
    }

    public static class DeTaiClientDTO {
        private String maDeTai;
        private String tenDeTai;
        private String maSvChuNhiem;
        private String maGvhd;
        private String tenGvhd;
        private String maKhoa;
        private String trangThai;
        private List<ThanhVienClientDTO> thanhVienList = new ArrayList<>();

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTenDeTai() { return tenDeTai; }
        public void setTenDeTai(String tenDeTai) { this.tenDeTai = tenDeTai; }
        public String getMaSvChuNhiem() { return maSvChuNhiem; }
        public void setMaSvChuNhiem(String maSvChuNhiem) { this.maSvChuNhiem = maSvChuNhiem; }
        public String getMaGvhd() { return maGvhd; }
        public void setMaGvhd(String maGvhd) { this.maGvhd = maGvhd; }
        public String getTenGvhd() { return tenGvhd; }
        public void setTenGvhd(String tenGvhd) { this.tenGvhd = tenGvhd; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public List<ThanhVienClientDTO> getThanhVienList() { return thanhVienList; }
        public void setThanhVienList(List<ThanhVienClientDTO> thanhVienList) { this.thanhVienList = thanhVienList; }
    }
}
