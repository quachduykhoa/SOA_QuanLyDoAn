package com.soa.detai.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "dot_nghien_cuu")
public class DotNghienCuu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ma_dot", unique = true, nullable = false, length = 30)
    private String maDot;

    @Column(name = "ten_dot", nullable = false)
    private String tenDot;

    @Column(columnDefinition = "TEXT")
    private String moTa;

    @Column(name = "ngay_mo_dang_ky", nullable = false)
    private LocalDate ngayMoDangKy;

    @Column(name = "han_dang_ky", nullable = false)
    private LocalDate hanDangKy;

    @Column(name = "han_nop_thuyet_minh", nullable = false)
    private LocalDate hanNopThuyetMinh;

    @Column(name = "tu_ngay_cham_de_cuong", nullable = false)
    private LocalDate tuNgayChamDeCuong;

    @Column(name = "han_cham_de_cuong", nullable = false)
    private LocalDate hanChamDeCuong;

    @Column(name = "han_nop_bao_cao", nullable = false)
    private LocalDate hanNopBaoCao;

    @Column(name = "tu_ngay_cham_nghiem_thu", nullable = false)
    private LocalDate tuNgayChamNghiemThu;

    @Column(name = "han_cham_nghiem_thu", nullable = false)
    private LocalDate hanChamNghiemThu;

    @Column(name = "ma_khoa", length = 20)
    private String maKhoa;

    @Column(name = "loai_dot", length = 20)
    private String loaiDot = "SINH_VIEN";

    @Column(name = "trang_thai", length = 30)
    private String trangThai = "DANG_MO";

    @Column(name = "ngay_tao")
    private LocalDateTime ngayTao;

    public DotNghienCuu() {}

    @PrePersist
    protected void onCreate() {
        if (ngayTao == null) {
            ngayTao = LocalDateTime.now();
        }
        if (trangThai == null || trangThai.isBlank()) {
            trangThai = "DANG_MO";
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMaDot() { return maDot; }
    public void setMaDot(String maDot) { this.maDot = maDot; }
    public String getTenDot() { return tenDot; }
    public void setTenDot(String tenDot) { this.tenDot = tenDot; }
    public String getMoTa() { return moTa; }
    public void setMoTa(String moTa) { this.moTa = moTa; }
    public LocalDate getNgayMoDangKy() { return ngayMoDangKy; }
    public void setNgayMoDangKy(LocalDate ngayMoDangKy) { this.ngayMoDangKy = ngayMoDangKy; }
    public LocalDate getHanDangKy() { return hanDangKy; }
    public void setHanDangKy(LocalDate hanDangKy) { this.hanDangKy = hanDangKy; }
    public LocalDate getHanNopThuyetMinh() { return hanNopThuyetMinh; }
    public void setHanNopThuyetMinh(LocalDate hanNopThuyetMinh) { this.hanNopThuyetMinh = hanNopThuyetMinh; }
    public LocalDate getTuNgayChamDeCuong() { return tuNgayChamDeCuong; }
    public void setTuNgayChamDeCuong(LocalDate tuNgayChamDeCuong) { this.tuNgayChamDeCuong = tuNgayChamDeCuong; }
    public LocalDate getHanChamDeCuong() { return hanChamDeCuong; }
    public void setHanChamDeCuong(LocalDate hanChamDeCuong) { this.hanChamDeCuong = hanChamDeCuong; }
    public LocalDate getHanNopBaoCao() { return hanNopBaoCao; }
    public void setHanNopBaoCao(LocalDate hanNopBaoCao) { this.hanNopBaoCao = hanNopBaoCao; }
    public LocalDate getTuNgayChamNghiemThu() { return tuNgayChamNghiemThu; }
    public void setTuNgayChamNghiemThu(LocalDate tuNgayChamNghiemThu) { this.tuNgayChamNghiemThu = tuNgayChamNghiemThu; }
    public LocalDate getHanChamNghiemThu() { return hanChamNghiemThu; }
    public void setHanChamNghiemThu(LocalDate hanChamNghiemThu) { this.hanChamNghiemThu = hanChamNghiemThu; }
    public String getMaKhoa() { return maKhoa; }
    public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
    public String getLoaiDot() { return loaiDot != null ? loaiDot : "SINH_VIEN"; }
    public void setLoaiDot(String loaiDot) { this.loaiDot = loaiDot; }
    public String getTrangThai() { return trangThai; }
    public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
    public LocalDateTime getNgayTao() { return ngayTao; }
    public void setNgayTao(LocalDateTime ngayTao) { this.ngayTao = ngayTao; }
}
