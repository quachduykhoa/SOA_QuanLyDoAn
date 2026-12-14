package com.soa.task.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "binh_luan_cong_viec")
public class BinhLuanCongViec {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cong_viec_id", nullable = false)
    private Long congViecId;

    @Column(name = "nguoi_binh_luan", nullable = false, length = 50)
    private String nguoiBinhLuan;

    @Column(name = "ten_nguoi_binh_luan", length = 100)
    private String tenNguoiBinhLuan;

    @Column(name = "vai_tro", length = 30)
    private String vaiTro;

    @Column(name = "noi_dung", nullable = false, columnDefinition = "TEXT")
    private String noiDung;

    @Column(name = "ngay_tao")
    private LocalDateTime ngayTao;

    @PrePersist
    protected void onCreate() {
        if (ngayTao == null) ngayTao = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCongViecId() { return congViecId; }
    public void setCongViecId(Long congViecId) { this.congViecId = congViecId; }
    public String getNguoiBinhLuan() { return nguoiBinhLuan; }
    public void setNguoiBinhLuan(String nguoiBinhLuan) { this.nguoiBinhLuan = nguoiBinhLuan; }
    public String getTenNguoiBinhLuan() { return tenNguoiBinhLuan; }
    public void setTenNguoiBinhLuan(String tenNguoiBinhLuan) { this.tenNguoiBinhLuan = tenNguoiBinhLuan; }
    public String getVaiTro() { return vaiTro; }
    public void setVaiTro(String vaiTro) { this.vaiTro = vaiTro; }
    public String getNoiDung() { return noiDung; }
    public void setNoiDung(String noiDung) { this.noiDung = noiDung; }
    public LocalDateTime getNgayTao() { return ngayTao; }
    public void setNgayTao(LocalDateTime ngayTao) { this.ngayTao = ngayTao; }
}
