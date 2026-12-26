package com.soa.user.helper;

import com.soa.common.util.TopicAuthUtils;
import com.soa.user.dto.UserDTOs.GiangVienDTO;
import com.soa.user.dto.UserDTOs.SinhVienDTO;
import com.soa.user.entity.GiangVien;
import com.soa.user.entity.Lop;
import com.soa.user.entity.SinhVien;
import com.soa.user.repository.GiangVienRepository;
import com.soa.user.repository.LopRepository;
import com.soa.user.repository.SinhVienRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

@Component
public class UserHelper {

    public SinhVien prepareNewStudent(SinhVienDTO dto, SinhVienRepository repo) {
        if (dto == null) throw new IllegalArgumentException("Mã sinh viên không được để trống");
        String maSv = requireText(dto.maSv(), "Mã sinh viên không được để trống").toUpperCase(Locale.ROOT);
        requireText(dto.hoTen(), "Họ tên sinh viên không được để trống");
        checkValidGpa(dto.gpa());
        if (repo.existsByMaSv(maSv)) {
            throw new IllegalArgumentException("Mã sinh viên đã tồn tại: " + maSv);
        }
        return buildSinhVien(maSv, dto);
    }

    public SinhVien prepareUpdatedStudent(String maSv, SinhVienDTO dto, SinhVienRepository repo) {
        if (dto == null) throw new IllegalArgumentException("Dữ liệu cập nhật sinh viên không hợp lệ");
        checkValidGpa(dto.gpa());
        SinhVien sv = repo.findByMaSv(maSv)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sinh viên có mã: " + maSv));
        applyStudentFields(sv, dto);
        return sv;
    }

    public void requireStudentExists(String maSv, SinhVienRepository repo) {
        if (!repo.existsByMaSv(maSv)) {
            throw new IllegalArgumentException("Không tìm thấy sinh viên có mã: " + maSv);
        }
    }

    public GiangVien prepareNewLecturer(GiangVienDTO dto, GiangVienRepository repo) {
        if (dto == null) throw new IllegalArgumentException("Mã giảng viên không được để trống");
        String maGv = requireText(dto.maGv(), "Mã giảng viên không được để trống").toUpperCase(Locale.ROOT);
        String hoTen = requireText(dto.hoTen(), "Họ tên giảng viên không được để trống");
        if (repo.existsByMaGv(maGv)) {
            throw new IllegalArgumentException("Mã giảng viên đã tồn tại: " + maGv);
        }
        return buildGiangVien(maGv, hoTen, dto);
    }

    public List<Lop> fetchClasses(String maKhoa, LopRepository repo) {
        return TopicAuthUtils.isBlank(maKhoa)
                ? repo.findAll()
                : repo.findByMaKhoa(maKhoa.trim().toUpperCase(Locale.ROOT));
    }

    public SinhVien buildSinhVien(String maSv, SinhVienDTO dto) {
        SinhVien sv = new SinhVien();
        sv.setMaSv(maSv);
        applyStudentFields(sv, dto);
        if (sv.getTrangThai() == null) sv.setTrangThai("DANG_HOC");
        return sv;
    }

    public GiangVien buildGiangVien(String maGv, String hoTen, GiangVienDTO dto) {
        GiangVien gv = new GiangVien();
        gv.setMaGv(maGv);
        gv.setHoTen(hoTen);
        gv.setEmail(dto.email() != null ? dto.email().trim().toLowerCase(Locale.ROOT) : null);
        gv.setSoDienThoai(dto.soDienThoai());
        gv.setHocVi(dto.hocVi());
        gv.setKhoa(dto.khoa());
        gv.setBoMon(dto.boMon());
        gv.setHuongNghienCuu(dto.huongNghienCuu());
        return gv;
    }

    public void applyStudentFields(SinhVien sv, SinhVienDTO dto) {
        if (dto.hoTen() != null && !dto.hoTen().isBlank()) sv.setHoTen(dto.hoTen().trim());
        if (dto.email() != null && !dto.email().isBlank()) sv.setEmail(dto.email().trim().toLowerCase(Locale.ROOT));
        if (dto.soDienThoai() != null) sv.setSoDienThoai(dto.soDienThoai());
        if (dto.chuyenNganh() != null) sv.setChuyenNganh(dto.chuyenNganh());
        if (dto.khoa() != null) sv.setKhoa(dto.khoa());
        if (dto.lop() != null) sv.setLop(dto.lop());
        if (dto.gpa() != null) sv.setGpa(dto.gpa());
        if (dto.trangThai() != null && !dto.trangThai().isBlank()) sv.setTrangThai(dto.trangThai().trim());
    }

    public void checkValidGpa(Double gpa) {
        if (gpa != null && (Double.isNaN(gpa) || gpa < 0.0 || gpa > 4.0)) {
            throw new IllegalArgumentException("Điểm GPA phải nằm trong khoảng từ 0.0 đến 4.0");
        }
    }

    public String requireText(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value.trim();
    }
}
