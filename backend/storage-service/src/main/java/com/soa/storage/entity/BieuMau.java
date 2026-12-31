package com.soa.storage.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bieu_mau")
public class BieuMau {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ma_mau", nullable = false, unique = true, length = 80)
    private String maMau;

    @Column(name = "tieu_de", nullable = false, length = 255)
    private String tieuDe;

    @Column(name = "mo_ta", length = 500)
    private String moTa;

    @Column(name = "ten_file", nullable = false, length = 255)
    private String tenFile;

    @Column(name = "duong_dan", nullable = false, length = 500)
    private String duongDan;

    @Column(name = "kich_thuoc")
    private Long kichThuoc;

    @Column(name = "nguoi_dang", length = 50)
    private String nguoiDang;

    @Column(name = "ngay_cap_nhat")
    private LocalDateTime ngayCapNhat;

    @PrePersist
    @PreUpdate
    protected void onSave() {
        ngayCapNhat = LocalDateTime.now();
    }

    public BieuMau() {}

    public BieuMau(String maMau, String tieuDe, String moTa, String tenFile,
                   String duongDan, Long kichThuoc, String nguoiDang) {
        this.maMau = maMau;
        this.tieuDe = tieuDe;
        this.moTa = moTa;
        this.tenFile = tenFile;
        this.duongDan = duongDan;
        this.kichThuoc = kichThuoc;
        this.nguoiDang = nguoiDang;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMaMau() { return maMau; }
    public void setMaMau(String maMau) { this.maMau = maMau; }
    public String getTieuDe() { return tieuDe; }
    public void setTieuDe(String tieuDe) { this.tieuDe = tieuDe; }
    public String getMoTa() { return moTa; }
    public void setMoTa(String moTa) { this.moTa = moTa; }
    public String getTenFile() { return tenFile; }
    public void setTenFile(String tenFile) { this.tenFile = tenFile; }
    public String getDuongDan() { return duongDan; }
    public void setDuongDan(String duongDan) { this.duongDan = duongDan; }
    public Long getKichThuoc() { return kichThuoc; }
    public void setKichThuoc(Long kichThuoc) { this.kichThuoc = kichThuoc; }
    public String getNguoiDang() { return nguoiDang; }
    public void setNguoiDang(String nguoiDang) { this.nguoiDang = nguoiDang; }
    public LocalDateTime getNgayCapNhat() { return ngayCapNhat; }
    public void setNgayCapNhat(LocalDateTime ngayCapNhat) { this.ngayCapNhat = ngayCapNhat; }
}
