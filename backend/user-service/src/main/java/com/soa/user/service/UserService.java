package com.soa.user.service;

import com.soa.user.dto.UserDTOs.*;
import com.soa.user.entity.*;
import com.soa.user.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final SinhVienRepository sinhVienRepository;
    private final GiangVienRepository giangVienRepository;
    private final KhoaRepository khoaRepository;
    private final LopRepository lopRepository;

    public UserService(SinhVienRepository sinhVienRepository, GiangVienRepository giangVienRepository,
                       KhoaRepository khoaRepository, LopRepository lopRepository) {
        this.sinhVienRepository = sinhVienRepository;
        this.giangVienRepository = giangVienRepository;
        this.khoaRepository = khoaRepository;
        this.lopRepository = lopRepository;
    }

    public List<SinhVienDTO> getAllSinhVien() {
        return sinhVienRepository.findAll().stream().map(SinhVienDTO::from).toList();
    }

    public SinhVienDTO getSinhVienByMa(String maSv) {
        return sinhVienRepository.findByMaSv(maSv)
                .map(SinhVienDTO::from)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sinh viên có mã: " + maSv));
    }

    @Transactional
    public SinhVienDTO createSinhVien(SinhVienDTO dto) {
        if (dto == null) throw new IllegalArgumentException("Mã sinh viên không được để trống");
        String maSv = requireText(dto.maSv(), "Mã sinh viên không được để trống").toUpperCase(Locale.ROOT);
        requireText(dto.hoTen(), "Họ tên sinh viên không được để trống");
        validateGpa(dto.gpa());
        if (sinhVienRepository.existsByMaSv(maSv)) {
            throw new IllegalArgumentException("Mã sinh viên đã tồn tại: " + maSv);
        }
        SinhVien sv = new SinhVien();
        sv.setMaSv(maSv);
        applySinhVienFields(sv, dto);
        if (sv.getTrangThai() == null) sv.setTrangThai("DANG_HOC");
        return SinhVienDTO.from(sinhVienRepository.save(sv));
    }

    @Transactional
    public SinhVienDTO updateSinhVien(String maSv, SinhVienDTO dto) {
        if (dto == null) throw new IllegalArgumentException("Dữ liệu cập nhật sinh viên không hợp lệ");
        validateGpa(dto.gpa());
        SinhVien sv = sinhVienRepository.findByMaSv(maSv)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sinh viên có mã: " + maSv));
        applySinhVienFields(sv, dto);
        return SinhVienDTO.from(sinhVienRepository.save(sv));
    }

    @Transactional
    public void deleteSinhVien(String maSv) {
        if (!sinhVienRepository.existsByMaSv(maSv)) {
            throw new IllegalArgumentException("Không tìm thấy sinh viên có mã: " + maSv);
        }
        sinhVienRepository.deleteByMaSv(maSv);
    }

    public List<GiangVienDTO> getAllGiangVien() {
        return giangVienRepository.findAll().stream().map(GiangVienDTO::from).toList();
    }

    public GiangVienDTO getGiangVienByMa(String maGv) {
        return giangVienRepository.findByMaGv(maGv)
                .map(GiangVienDTO::from)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy giảng viên có mã: " + maGv));
    }

    @Transactional
    public GiangVienDTO createGiangVien(GiangVienDTO dto) {
        if (dto == null) throw new IllegalArgumentException("Mã giảng viên không được để trống");
        String maGv = requireText(dto.maGv(), "Mã giảng viên không được để trống").toUpperCase(Locale.ROOT);
        String hoTen = requireText(dto.hoTen(), "Họ tên giảng viên không được để trống");
        if (giangVienRepository.existsByMaGv(maGv)) {
            throw new IllegalArgumentException("Mã giảng viên đã tồn tại: " + maGv);
        }
        GiangVien gv = new GiangVien();
        gv.setMaGv(maGv);
        gv.setHoTen(hoTen);
        gv.setEmail(dto.email() != null ? dto.email().trim().toLowerCase(Locale.ROOT) : null);
        gv.setSoDienThoai(dto.soDienThoai());
        gv.setHocVi(dto.hocVi());
        gv.setKhoa(dto.khoa());
        gv.setBoMon(dto.boMon());
        gv.setHuongNghienCuu(dto.huongNghienCuu());
        return GiangVienDTO.from(giangVienRepository.save(gv));
    }

    public List<KhoaDTO> getAllKhoa() {
        return khoaRepository.findAll().stream().map(KhoaDTO::from).toList();
    }

    public List<LopDTO> getLopByKhoa(String maKhoa) {
        List<Lop> list = (maKhoa != null && !maKhoa.isBlank())
                ? lopRepository.findByMaKhoa(maKhoa.trim().toUpperCase(Locale.ROOT))
                : lopRepository.findAll();
        return list.stream().map(LopDTO::from).toList();
    }

    private void applySinhVienFields(SinhVien sv, SinhVienDTO dto) {
        if (dto.hoTen() != null && !dto.hoTen().isBlank()) sv.setHoTen(dto.hoTen().trim());
        if (dto.email() != null && !dto.email().isBlank()) sv.setEmail(dto.email().trim().toLowerCase(Locale.ROOT));
        if (dto.soDienThoai() != null) sv.setSoDienThoai(dto.soDienThoai());
        if (dto.chuyenNganh() != null) sv.setChuyenNganh(dto.chuyenNganh());
        if (dto.khoa() != null) sv.setKhoa(dto.khoa());
        if (dto.lop() != null) sv.setLop(dto.lop());
        if (dto.gpa() != null) sv.setGpa(dto.gpa());
        if (dto.trangThai() != null && !dto.trangThai().isBlank()) sv.setTrangThai(dto.trangThai().trim());
    }

    private void validateGpa(Double gpa) {
        if (gpa != null && (Double.isNaN(gpa) || gpa < 0.0 || gpa > 4.0)) {
            throw new IllegalArgumentException("Điểm GPA phải nằm trong khoảng từ 0.0 đến 4.0");
        }
    }

    private String requireText(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value.trim();
    }
}
