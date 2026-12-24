package com.soa.user.service;

import com.soa.user.dto.UserDTOs.*;
import com.soa.user.entity.*;
import com.soa.user.repository.*;
import com.soa.user.service.interfaces.IUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class UserService implements IUserService {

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

    private SinhVienDTO toDto(SinhVien sv) {
        return new SinhVienDTO(sv.getMaSv(), sv.getHoTen(), sv.getEmail(), sv.getSoDienThoai(),
                sv.getChuyenNganh(), sv.getKhoa(), sv.getLop(), sv.getGpa(), sv.getTrangThai());
    }

    private GiangVienDTO toDto(GiangVien gv) {
        return new GiangVienDTO(gv.getMaGv(), gv.getHoTen(), gv.getEmail(), gv.getSoDienThoai(),
                gv.getHocVi(), gv.getKhoa(), gv.getBoMon(), gv.getHuongNghienCuu());
    }

    private void validateGpa(Double gpa) {
        if (gpa != null && (Double.isNaN(gpa) || gpa < 0.0 || gpa > 4.0)) {
            throw new IllegalArgumentException("Điểm GPA phải nằm trong khoảng từ 0.0 đến 4.0");
        }
    }

    @Override
    public List<SinhVienDTO> getAllSinhVien() {
        return sinhVienRepository.findAll().stream().map(this::toDto).toList();
    }

    @Override
    public SinhVienDTO getSinhVienByMa(String maSv) {
        return sinhVienRepository.findByMaSv(maSv)
                .map(this::toDto)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sinh viên có mã: " + maSv));
    }

    @Override
    @Transactional
    public SinhVienDTO createSinhVien(SinhVienDTO dto) {
        if (dto == null || dto.getMaSv() == null || dto.getMaSv().isBlank()) {
            throw new IllegalArgumentException("Mã sinh viên không được để trống");
        }
        if (dto.getHoTen() == null || dto.getHoTen().isBlank()) {
            throw new IllegalArgumentException("Họ tên sinh viên không được để trống");
        }
        validateGpa(dto.getGpa());
        String maSv = dto.getMaSv().trim().toUpperCase(Locale.ROOT);
        if (sinhVienRepository.existsByMaSv(maSv)) {
            throw new IllegalArgumentException("Mã sinh viên đã tồn tại: " + maSv);
        }
        SinhVien sv = new SinhVien();
        sv.setMaSv(maSv);
        sv.setHoTen(dto.getHoTen().trim());
        sv.setEmail(dto.getEmail() != null ? dto.getEmail().trim().toLowerCase(Locale.ROOT) : null);
        sv.setSoDienThoai(dto.getSoDienThoai());
        sv.setChuyenNganh(dto.getChuyenNganh());
        sv.setKhoa(dto.getKhoa());
        sv.setLop(dto.getLop());
        sv.setGpa(dto.getGpa());
        sv.setTrangThai(dto.getTrangThai() != null && !dto.getTrangThai().isBlank() ? dto.getTrangThai().trim() : "DANG_HOC");
        return toDto(sinhVienRepository.save(sv));
    }

    @Override
    @Transactional
    public SinhVienDTO updateSinhVien(String maSv, SinhVienDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu cập nhật sinh viên không hợp lệ");
        }
        validateGpa(dto.getGpa());
        SinhVien sv = sinhVienRepository.findByMaSv(maSv)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sinh viên có mã: " + maSv));
        if (dto.getHoTen() != null && !dto.getHoTen().isBlank()) sv.setHoTen(dto.getHoTen().trim());
        if (dto.getEmail() != null && !dto.getEmail().isBlank()) sv.setEmail(dto.getEmail().trim().toLowerCase(Locale.ROOT));
        if (dto.getSoDienThoai() != null) sv.setSoDienThoai(dto.getSoDienThoai());
        if (dto.getChuyenNganh() != null) sv.setChuyenNganh(dto.getChuyenNganh());
        if (dto.getKhoa() != null) sv.setKhoa(dto.getKhoa());
        if (dto.getLop() != null) sv.setLop(dto.getLop());
        if (dto.getGpa() != null) sv.setGpa(dto.getGpa());
        if (dto.getTrangThai() != null && !dto.getTrangThai().isBlank()) sv.setTrangThai(dto.getTrangThai().trim());
        return toDto(sinhVienRepository.save(sv));
    }

    @Override
    @Transactional
    public void deleteSinhVien(String maSv) {
        if (!sinhVienRepository.existsByMaSv(maSv)) {
            throw new IllegalArgumentException("Không tìm thấy sinh viên có mã: " + maSv);
        }
        sinhVienRepository.deleteByMaSv(maSv);
    }

    @Override
    public List<GiangVienDTO> getAllGiangVien() {
        return giangVienRepository.findAll().stream().map(this::toDto).toList();
    }

    @Override
    public GiangVienDTO getGiangVienByMa(String maGv) {
        return giangVienRepository.findByMaGv(maGv)
                .map(this::toDto)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy giảng viên có mã: " + maGv));
    }

    @Override
    @Transactional
    public GiangVienDTO createGiangVien(GiangVienDTO dto) {
        if (dto == null || dto.getMaGv() == null || dto.getMaGv().isBlank()) {
            throw new IllegalArgumentException("Mã giảng viên không được để trống");
        }
        if (dto.getHoTen() == null || dto.getHoTen().isBlank()) {
            throw new IllegalArgumentException("Họ tên giảng viên không được để trống");
        }
        String maGv = dto.getMaGv().trim().toUpperCase(Locale.ROOT);
        if (giangVienRepository.existsByMaGv(maGv)) {
            throw new IllegalArgumentException("Mã giảng viên đã tồn tại: " + maGv);
        }
        GiangVien gv = new GiangVien();
        gv.setMaGv(maGv);
        gv.setHoTen(dto.getHoTen().trim());
        gv.setEmail(dto.getEmail() != null ? dto.getEmail().trim().toLowerCase(Locale.ROOT) : null);
        gv.setSoDienThoai(dto.getSoDienThoai());
        gv.setHocVi(dto.getHocVi());
        gv.setKhoa(dto.getKhoa());
        gv.setBoMon(dto.getBoMon());
        gv.setHuongNghienCuu(dto.getHuongNghienCuu());
        return toDto(giangVienRepository.save(gv));
    }

    @Override
    public List<KhoaDTO> getAllKhoa() {
        return khoaRepository.findAll().stream()
                .map(k -> new KhoaDTO(k.getMaKhoa(), k.getTenKhoa()))
                .toList();
    }

    @Override
    public List<LopDTO> getLopByKhoa(String maKhoa) {
        List<Lop> list = (maKhoa != null && !maKhoa.isBlank())
                ? lopRepository.findByMaKhoa(maKhoa.trim().toUpperCase(Locale.ROOT))
                : lopRepository.findAll();
        return list.stream()
                .map(l -> new LopDTO(l.getMaLop(), l.getTenLop(), l.getMaKhoa()))
                .toList();
    }
}
