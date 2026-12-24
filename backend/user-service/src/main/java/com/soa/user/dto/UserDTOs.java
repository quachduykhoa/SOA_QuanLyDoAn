package com.soa.user.dto;

import com.soa.user.entity.GiangVien;
import com.soa.user.entity.Khoa;
import com.soa.user.entity.Lop;
import com.soa.user.entity.SinhVien;

public class UserDTOs {

    public record SinhVienDTO(
            String maSv, String hoTen, String email, String soDienThoai,
            String chuyenNganh, String khoa, String lop, Double gpa, String trangThai) {
        public static SinhVienDTO from(SinhVien sv) {
            return new SinhVienDTO(sv.getMaSv(), sv.getHoTen(), sv.getEmail(), sv.getSoDienThoai(),
                    sv.getChuyenNganh(), sv.getKhoa(), sv.getLop(), sv.getGpa(), sv.getTrangThai());
        }
    }

    public record GiangVienDTO(
            String maGv, String hoTen, String email, String soDienThoai,
            String hocVi, String khoa, String boMon, String huongNghienCuu) {
        public static GiangVienDTO from(GiangVien gv) {
            return new GiangVienDTO(gv.getMaGv(), gv.getHoTen(), gv.getEmail(), gv.getSoDienThoai(),
                    gv.getHocVi(), gv.getKhoa(), gv.getBoMon(), gv.getHuongNghienCuu());
        }
    }

    public record KhoaDTO(String maKhoa, String tenKhoa) {
        public static KhoaDTO from(Khoa k) {
            return new KhoaDTO(k.getMaKhoa(), k.getTenKhoa());
        }
    }

    public record LopDTO(String maLop, String tenLop, String maKhoa) {
        public static LopDTO from(Lop l) {
            return new LopDTO(l.getMaLop(), l.getTenLop(), l.getMaKhoa());
        }
    }
}
