package com.soa.task.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "cong_viec")
public class CongViec {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ma_detai", nullable = false, length = 30)
    private String maDeTai;

    @Column(name = "tieu_de", nullable = false)
    private String tieuDe;

    @Column(name = "mo_ta", columnDefinition = "TEXT")
    private String moTa;

    @Column(name = "cot_trang_thai", nullable = false, length = 30)
    private String cotTrangThai = "CAN_LAM"; // CAN_LAM, DANG_LAM, CHO_DUYET, HOAN_THANH

    @Column(name = "thu_tu", nullable = false)
    private Integer thuTu = 0;

    @Column(name = "ma_sv_phu_trach", length = 30)
    private String maSvPhuTrach;

    @Column(name = "ten_sv_phu_trach", length = 100)
    private String tenSvPhuTrach;

    @Column(name = "do_uu_tien", length = 20)
    private String doUuTien = "TRUNG_BINH"; // THAP, TRUNG_BINH, CAO

    @Column(name = "han_hoan_thanh")
    private LocalDate hanHoanThanh;

    @Column(name = "tien_do_phan_tram")
    private Integer tienDoPhanTram = 0;

    @Column(name = "nguoi_tao", length = 50)
    private String nguoiTao;

    @Column(name = "ngay_tao")
    private LocalDateTime ngayTao;

    @Column(name = "ngay_cap_nhat")
    private LocalDateTime ngayCapNhat;

    @PrePersist
    protected void onCreate() {
        if (ngayTao == null) ngayTao = LocalDateTime.now();
        if (ngayCapNhat == null) ngayCapNhat = LocalDateTime.now();
        if (cotTrangThai == null || cotTrangThai.isBlank()) cotTrangThai = "CAN_LAM";
        if (thuTu == null) thuTu = 0;
        if (doUuTien == null || doUuTien.isBlank()) doUuTien = "TRUNG_BINH";
        if (tienDoPhanTram == null) tienDoPhanTram = 0;
    }

    @PreUpdate
    protected void onUpdate() {
        ngayCapNhat = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMaDeTai() { return maDeTai; }
    public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
    public String getTieuDe() { return tieuDe; }
    public void setTieuDe(String tieuDe) { this.tieuDe = tieuDe; }
    public String getMoTa() { return moTa; }
    public void setMoTa(String moTa) { this.moTa = moTa; }
    public String getCotTrangThai() { return cotTrangThai; }
    public void setCotTrangThai(String cotTrangThai) { this.cotTrangThai = cotTrangThai; }
    public Integer getThuTu() { return thuTu; }
    public void setThuTu(Integer thuTu) { this.thuTu = thuTu; }
    public String getMaSvPhuTrach() { return maSvPhuTrach; }
    public void setMaSvPhuTrach(String maSvPhuTrach) { this.maSvPhuTrach = maSvPhuTrach; }
    public String getTenSvPhuTrach() { return tenSvPhuTrach; }
    public void setTenSvPhuTrach(String tenSvPhuTrach) { this.tenSvPhuTrach = tenSvPhuTrach; }
    public String getDoUuTien() { return doUuTien; }
    public void setDoUuTien(String doUuTien) { this.doUuTien = doUuTien; }
    public LocalDate getHanHoanThanh() { return hanHoanThanh; }
    public void setHanHoanThanh(LocalDate hanHoanThanh) { this.hanHoanThanh = hanHoanThanh; }
    public Integer getTienDoPhanTram() { return tienDoPhanTram; }
    public void setTienDoPhanTram(Integer tienDoPhanTram) { this.tienDoPhanTram = tienDoPhanTram; }
    public String getNguoiTao() { return nguoiTao; }
    public void setNguoiTao(String nguoiTao) { this.nguoiTao = nguoiTao; }
    public LocalDateTime getNgayTao() { return ngayTao; }
    public void setNgayTao(LocalDateTime ngayTao) { this.ngayTao = ngayTao; }
    public LocalDateTime getNgayCapNhat() { return ngayCapNhat; }
    public void setNgayCapNhat(LocalDateTime ngayCapNhat) { this.ngayCapNhat = ngayCapNhat; }
}
