package com.soa.ai.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AiDTOs {

    public static class SemanticSearchRequest {
        private String query;
        private String loai = "ALL"; // ALL, DETAI, TAILIEU
        private Integer topK = 10;

        public String getQuery() { return query; }
        public void setQuery(String query) { this.query = query; }
        public String getLoai() { return loai; }
        public void setLoai(String loai) { this.loai = loai; }
        public Integer getTopK() { return topK; }
        public void setTopK(Integer topK) { this.topK = topK; }
    }

    public static class SemanticSearchItem {
        private String loaiDoiTuong; // DETAI, TAILIEU
        private String maDoiTuong;
        private String maDeTai;
        private String tieuDe;
        private String moTaNgan;
        private double similarityScore; // 0.0 -> 1.0 (Cosine Similarity)
        private Object chiTiet;

        public String getLoaiDoiTuong() { return loaiDoiTuong; }
        public void setLoaiDoiTuong(String loaiDoiTuong) { this.loaiDoiTuong = loaiDoiTuong; }
        public String getMaDoiTuong() { return maDoiTuong; }
        public void setMaDoiTuong(String maDoiTuong) { this.maDoiTuong = maDoiTuong; }
        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTieuDe() { return tieuDe; }
        public void setTieuDe(String tieuDe) { this.tieuDe = tieuDe; }
        public String getMoTaNgan() { return moTaNgan; }
        public void setMoTaNgan(String moTaNgan) { this.moTaNgan = moTaNgan; }
        public double getSimilarityScore() { return similarityScore; }
        public void setSimilarityScore(double similarityScore) { this.similarityScore = similarityScore; }
        public Object getChiTiet() { return chiTiet; }
        public void setChiTiet(Object chiTiet) { this.chiTiet = chiTiet; }
    }

    public static class TomTatChatResponse {
        private String maDeTai;
        private int soTinChuaDoc;
        private Long denMsgId;
        private String noiDungTomTat;
        private String nguonXuLy; // GEMINI_AI | LOCAL_EXTRACTIVE | CACHE
        private LocalDateTime thoiGianTao;

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public int getSoTinChuaDoc() { return soTinChuaDoc; }
        public void setSoTinChuaDoc(int soTinChuaDoc) { this.soTinChuaDoc = soTinChuaDoc; }
        public Long getDenMsgId() { return denMsgId; }
        public void setDenMsgId(Long denMsgId) { this.denMsgId = denMsgId; }
        public String getNoiDungTomTat() { return noiDungTomTat; }
        public void setNoiDungTomTat(String noiDungTomTat) { this.noiDungTomTat = noiDungTomTat; }
        public String getNguonXuLy() { return nguonXuLy; }
        public void setNguonXuLy(String nguonXuLy) { this.nguonXuLy = nguonXuLy; }
        public LocalDateTime getThoiGianTao() { return thoiGianTao; }
        public void setThoiGianTao(LocalDateTime thoiGianTao) { this.thoiGianTao = thoiGianTao; }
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
        private String moTa;
        private String linhVuc;
        private String maSvChuNhiem;
        private String maGvhd;
        private String tenGvhd;
        private Integer soLuongHienTai;
        private Integer soLuongToiDa;
        private String trangThai;
        private List<ThanhVienClientDTO> thanhVienList = new ArrayList<>();

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTenDeTai() { return tenDeTai; }
        public void setTenDeTai(String tenDeTai) { this.tenDeTai = tenDeTai; }
        public String getMoTa() { return moTa; }
        public void setMoTa(String moTa) { this.moTa = moTa; }
        public String getLinhVuc() { return linhVuc; }
        public void setLinhVuc(String linhVuc) { this.linhVuc = linhVuc; }
        public String getMaSvChuNhiem() { return maSvChuNhiem; }
        public void setMaSvChuNhiem(String maSvChuNhiem) { this.maSvChuNhiem = maSvChuNhiem; }
        public String getMaGvhd() { return maGvhd; }
        public void setMaGvhd(String maGvhd) { this.maGvhd = maGvhd; }
        public String getTenGvhd() { return tenGvhd; }
        public void setTenGvhd(String tenGvhd) { this.tenGvhd = tenGvhd; }
        public Integer getSoLuongHienTai() { return soLuongHienTai; }
        public void setSoLuongHienTai(Integer soLuongHienTai) { this.soLuongHienTai = soLuongHienTai; }
        public Integer getSoLuongToiDa() { return soLuongToiDa; }
        public void setSoLuongToiDa(Integer soLuongToiDa) { this.soLuongToiDa = soLuongToiDa; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public List<ThanhVienClientDTO> getThanhVienList() { return thanhVienList; }
        public void setThanhVienList(List<ThanhVienClientDTO> thanhVienList) { this.thanhVienList = thanhVienList; }
    }

    public static class TaiLieuClientDTO {
        private Long id;
        private String maDeTai;
        private String tenFile;
        private String loaiTaiLieu;
        private Long kichThuoc;
        private String nguoiUpload;
        private String cheDoXem;
        private LocalDateTime ngayUpload;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTenFile() { return tenFile; }
        public void setTenFile(String tenFile) { this.tenFile = tenFile; }
        public String getLoaiTaiLieu() { return loaiTaiLieu; }
        public void setLoaiTaiLieu(String loaiTaiLieu) { this.loaiTaiLieu = loaiTaiLieu; }
        public Long getKichThuoc() { return kichThuoc; }
        public void setKichThuoc(Long kichThuoc) { this.kichThuoc = kichThuoc; }
        public String getNguoiUpload() { return nguoiUpload; }
        public void setNguoiUpload(String nguoiUpload) { this.nguoiUpload = nguoiUpload; }
        public String getCheDoXem() { return cheDoXem; }
        public void setCheDoXem(String cheDoXem) { this.cheDoXem = cheDoXem; }
        public LocalDateTime getNgayUpload() { return ngayUpload; }
        public void setNgayUpload(LocalDateTime ngayUpload) { this.ngayUpload = ngayUpload; }
    }

    public static class TinNhanClientDTO {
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
}
