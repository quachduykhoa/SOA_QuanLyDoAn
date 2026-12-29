package com.soa.analytics.dto;

import java.io.Serializable;
import java.util.Map;

public class AnalyticsDTOs {

    public static class ThongKeTrangThaiDTO implements Serializable {
        private int tongSoDeTai, choDuyet, daDuyet, dangThucHien, choNghiemThu, daNghiemThu, daHuy;
        private Map<String, Integer> phanBoTheoTrangThai;

        public ThongKeTrangThaiDTO() {}

        public ThongKeTrangThaiDTO(int tongSoDeTai, int choDuyet, int daDuyet, int dangThucHien,
                                   int choNghiemThu, int daNghiemThu, int daHuy, Map<String, Integer> phanBoTheoTrangThai) {
            this.tongSoDeTai = tongSoDeTai;
            this.choDuyet = choDuyet;
            this.daDuyet = daDuyet;
            this.dangThucHien = dangThucHien;
            this.choNghiemThu = choNghiemThu;
            this.daNghiemThu = daNghiemThu;
            this.daHuy = daHuy;
            this.phanBoTheoTrangThai = phanBoTheoTrangThai;
        }

        public int getTongSoDeTai() { return tongSoDeTai; }
        public void setTongSoDeTai(int v) { this.tongSoDeTai = v; }
        public int getChoDuyet() { return choDuyet; }
        public void setChoDuyet(int v) { this.choDuyet = v; }
        public int getDaDuyet() { return daDuyet; }
        public void setDaDuyet(int v) { this.daDuyet = v; }
        public int getDangThucHien() { return dangThucHien; }
        public void setDangThucHien(int v) { this.dangThucHien = v; }
        public int getChoNghiemThu() { return choNghiemThu; }
        public void setChoNghiemThu(int v) { this.choNghiemThu = v; }
        public int getDaNghiemThu() { return daNghiemThu; }
        public void setDaNghiemThu(int v) { this.daNghiemThu = v; }
        public int getDaHuy() { return daHuy; }
        public void setDaHuy(int v) { this.daHuy = v; }
        public Map<String, Integer> getPhanBoTheoTrangThai() { return phanBoTheoTrangThai; }
        public void setPhanBoTheoTrangThai(Map<String, Integer> v) { this.phanBoTheoTrangThai = v; }
    }

    public static class TienDoDeTaiDTO implements Serializable {
        private int dungTienDo, chamTienDo, daHoanThanh;

        public TienDoDeTaiDTO() {}

        public TienDoDeTaiDTO(int dungTienDo, int chamTienDo, int daHoanThanh) {
            this.dungTienDo = dungTienDo;
            this.chamTienDo = chamTienDo;
            this.daHoanThanh = daHoanThanh;
        }

        public int getDungTienDo() { return dungTienDo; }
        public void setDungTienDo(int v) { this.dungTienDo = v; }
        public int getChamTienDo() { return chamTienDo; }
        public void setChamTienDo(int v) { this.chamTienDo = v; }
        public int getDaHoanThanh() { return daHoanThanh; }
        public void setDaHoanThanh(int v) { this.daHoanThanh = v; }
    }

    public static class ThongKeKhoaDTO implements Serializable {
        public String maKhoa;
        public int tongSo, choDuyet, dangThucHien, choNghiemThu, daNghiemThu, huyTuChoi;
        public double tyLeDat;

        public ThongKeKhoaDTO() {}

        public ThongKeKhoaDTO(String maKhoa, int tongSo, int choDuyet, int dangThucHien,
                              int choNghiemThu, int daNghiemThu, int huyTuChoi, double tyLeDat) {
            this.maKhoa = maKhoa;
            this.tongSo = tongSo;
            this.choDuyet = choDuyet;
            this.dangThucHien = dangThucHien;
            this.choNghiemThu = choNghiemThu;
            this.daNghiemThu = daNghiemThu;
            this.huyTuChoi = huyTuChoi;
            this.tyLeDat = tyLeDat;
        }

        public String maKhoa() { return maKhoa; }
        public int tongSo() { return tongSo; }
        public int choDuyet() { return choDuyet; }
        public int dangThucHien() { return dangThucHien; }
        public int choNghiemThu() { return choNghiemThu; }
        public int daNghiemThu() { return daNghiemThu; }
        public int huyTuChoi() { return huyTuChoi; }
        public double tyLeDat() { return tyLeDat; }
    }

    public record TiLeKetQuaDTO(
            String kyBaoCao, int tongSo, int soLuongDat, int soLuongKhongDat, double tyLeDatPhanTram) {}

    public record DeTaiClientDTO(
            String maDeTai, String tenDeTai, String linhVuc, Double kinhPhiDuKien,
            String maSvChuNhiem, String maGvhd, String tenGvhd, String maKhoa, String trangThai) {}
}
