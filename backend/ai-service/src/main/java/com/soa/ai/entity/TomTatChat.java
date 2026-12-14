package com.soa.ai.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "tom_tat_chat")
public class TomTatChat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ma_detai", nullable = false, length = 30)
    private String maDeTai;

    @Column(name = "ma_nguoi_dung", nullable = false, length = 50)
    private String maNguoiDung;

    @Column(name = "den_msg_id", nullable = false)
    private Long denMsgId;

    @Column(name = "so_tin_nhan", nullable = false)
    private Integer soTinNhan;

    @Column(name = "noi_dung_tom_tat", nullable = false, columnDefinition = "TEXT")
    private String noiDungTomTat;

    @Column(name = "ngay_tao")
    private LocalDateTime ngayTao;

    @PrePersist
    protected void onCreate() {
        if (ngayTao == null) ngayTao = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMaDeTai() { return maDeTai; }
    public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
    public String getMaNguoiDung() { return maNguoiDung; }
    public void setMaNguoiDung(String maNguoiDung) { this.maNguoiDung = maNguoiDung; }
    public Long getDenMsgId() { return denMsgId; }
    public void setDenMsgId(Long denMsgId) { this.denMsgId = denMsgId; }
    public Integer getSoTinNhan() { return soTinNhan; }
    public void setSoTinNhan(Integer soTinNhan) { this.soTinNhan = soTinNhan; }
    public String getNoiDungTomTat() { return noiDungTomTat; }
    public void setNoiDungTomTat(String noiDungTomTat) { this.noiDungTomTat = noiDungTomTat; }
    public LocalDateTime getNgayTao() { return ngayTao; }
    public void setNgayTao(LocalDateTime ngayTao) { this.ngayTao = ngayTao; }
}
