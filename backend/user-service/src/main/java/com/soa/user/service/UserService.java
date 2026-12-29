package com.soa.user.service;

import com.soa.user.dto.UserDTOs.*;
import com.soa.user.entity.GiangVien;
import com.soa.user.entity.SinhVien;
import com.soa.user.helper.UserHelper;
import com.soa.user.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final SinhVienRepository sinhVienRepo;
    private final GiangVienRepository giangVienRepo;
    private final KhoaRepository khoaRepo;
    private final LopRepository lopRepo;
    private final UserHelper userHelper;

    @Autowired
    public UserService(SinhVienRepository sinhVienRepo, GiangVienRepository giangVienRepo,
                       KhoaRepository khoaRepo, LopRepository lopRepo, UserHelper userHelper) {
        this.sinhVienRepo = sinhVienRepo;
        this.giangVienRepo = giangVienRepo;
        this.khoaRepo = khoaRepo;
        this.lopRepo = lopRepo;
        this.userHelper = userHelper;
    }

    public UserService(SinhVienRepository sinhVienRepo, GiangVienRepository giangVienRepo,
                       KhoaRepository khoaRepo, LopRepository lopRepo) {
        this(sinhVienRepo, giangVienRepo, khoaRepo, lopRepo, new UserHelper());
    }

    public List<SinhVienDTO> getAllSinhVien() {
        return sinhVienRepo.findAll().stream().map(SinhVienDTO::from).toList();
    }

    public SinhVienDTO getSinhVienByMa(String maSv) {
        return sinhVienRepo.findByMaSv(maSv).map(SinhVienDTO::from)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy sinh viên: " + maSv));
    }

    @Transactional
    public SinhVienDTO createSinhVien(SinhVienDTO dto) {
        SinhVien sv = userHelper.prepareNewStudent(dto, sinhVienRepo);
        return SinhVienDTO.from(sinhVienRepo.save(sv));
    }

    @Transactional
    public SinhVienDTO updateSinhVien(String maSv, SinhVienDTO dto) {
        SinhVien sv = userHelper.prepareUpdatedStudent(maSv, dto, sinhVienRepo);
        return SinhVienDTO.from(sinhVienRepo.save(sv));
    }

    @Transactional
    public void deleteSinhVien(String maSv) {
        userHelper.requireStudentExists(maSv, sinhVienRepo);
        sinhVienRepo.deleteByMaSv(maSv);
    }

    public List<GiangVienDTO> getAllGiangVien() {
        return giangVienRepo.findAll().stream().map(GiangVienDTO::from).toList();
    }

    public GiangVienDTO getGiangVienByMa(String maGv) {
        return giangVienRepo.findByMaGv(maGv).map(GiangVienDTO::from)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy giảng viên: " + maGv));
    }

    @Transactional
    public GiangVienDTO createGiangVien(GiangVienDTO dto) {
        GiangVien gv = userHelper.prepareNewLecturer(dto, giangVienRepo);
        return GiangVienDTO.from(giangVienRepo.save(gv));
    }

    public List<KhoaDTO> getAllKhoa() {
        return khoaRepo.findAll().stream().map(KhoaDTO::from).toList();
    }

    public List<LopDTO> getLopByKhoa(String maKhoa) {
        return userHelper.fetchClasses(maKhoa, lopRepo).stream().map(LopDTO::from).toList();
    }
}
