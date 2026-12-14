package com.soa.ai.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "vector_index", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"loai_doi_tuong", "ma_doi_tuong"})
})
public class VectorIndex {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "loai_doi_tuong", nullable = false, length = 30)
    private String loaiDoiTuong; // DETAI, TAILIEU

    @Column(name = "ma_doi_tuong", nullable = false, length = 100)
    private String maDoiTuong;

    @Column(name = "ma_detai", length = 30)
    private String maDeTai;

    @Column(name = "tieu_de", length = 500)
    private String tieuDe;

    @Column(name = "van_ban_nguon", nullable = false, columnDefinition = "TEXT")
    private String vanBanNguon;

    @Column(name = "embedding_json", nullable = false, columnDefinition = "LONGTEXT")
    private String embeddingJson;

    @Column(name = "ngay_cap_nhat")
    private LocalDateTime ngayCapNhat;

    @PrePersist
    @PreUpdate
    protected void onUpdate() {
        ngayCapNhat = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getLoaiDoiTuong() { return loaiDoiTuong; }
    public void setLoaiDoiTuong(String loaiDoiTuong) { this.loaiDoiTuong = loaiDoiTuong; }
    public String getMaDoiTuong() { return maDoiTuong; }
    public void setMaDoiTuong(String maDoiTuong) { this.maDoiTuong = maDoiTuong; }
    public String getMaDeTai() { return maDeTai; }
    public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
    public String getTieuDe() { return tieuDe; }
    public void setTieuDe(String tieuDe) { this.tieuDe = tieuDe; }
    public String getVanBanNguon() { return vanBanNguon; }
    public void setVanBanNguon(String vanBanNguon) { this.vanBanNguon = vanBanNguon; }
    public String getEmbeddingJson() { return embeddingJson; }
    public void setEmbeddingJson(String embeddingJson) { this.embeddingJson = embeddingJson; }
    public LocalDateTime getNgayCapNhat() { return ngayCapNhat; }
    public void setNgayCapNhat(LocalDateTime ngayCapNhat) { this.ngayCapNhat = ngayCapNhat; }
}
