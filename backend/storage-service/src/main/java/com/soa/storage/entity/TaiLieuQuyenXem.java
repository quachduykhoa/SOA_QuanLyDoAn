package com.soa.storage.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "tai_lieu_quyen_xem", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"tai_lieu_id", "ma_nguoi_dung"})
})
public class TaiLieuQuyenXem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tai_lieu_id", nullable = false)
    private Long taiLieuId;

    @Column(name = "ma_nguoi_dung", nullable = false, length = 50)
    private String maNguoiDung;

    public TaiLieuQuyenXem() {}

    public TaiLieuQuyenXem(Long taiLieuId, String maNguoiDung) {
        this.taiLieuId = taiLieuId;
        this.maNguoiDung = maNguoiDung;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTaiLieuId() { return taiLieuId; }
    public void setTaiLieuId(Long taiLieuId) { this.taiLieuId = taiLieuId; }
    public String getMaNguoiDung() { return maNguoiDung; }
    public void setMaNguoiDung(String maNguoiDung) { this.maNguoiDung = maNguoiDung; }
}
