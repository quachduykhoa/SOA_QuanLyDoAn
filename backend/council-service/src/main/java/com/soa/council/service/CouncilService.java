package com.soa.council.service;

import com.soa.council.client.DeTaiClient;
import com.soa.council.client.StorageClient;
import com.soa.council.dto.CouncilDTOs.*;
import com.soa.council.entity.HoiDong;
import com.soa.council.entity.PhanCongDeTai;
import com.soa.council.entity.ThanhVienHoiDong;
import com.soa.council.helper.CouncilHelper;
import com.soa.council.repository.HoiDongRepository;
import com.soa.council.repository.PhanCongDeTaiRepository;
import com.soa.council.repository.ThanhVienHoiDongRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CouncilService {

    private final HoiDongRepository hoiDongRepo;
    private final ThanhVienHoiDongRepository thanhVienRepo;
    private final PhanCongDeTaiRepository phanCongRepo;
    private final CouncilHelper councilHelper;

    @Autowired
    public CouncilService(HoiDongRepository hoiDongRepo,
                          ThanhVienHoiDongRepository thanhVienRepo,
                          PhanCongDeTaiRepository phanCongRepo,
                          CouncilHelper councilHelper) {
        this.hoiDongRepo = hoiDongRepo;
        this.thanhVienRepo = thanhVienRepo;
        this.phanCongRepo = phanCongRepo;
        this.councilHelper = councilHelper;
    }

    public CouncilService(HoiDongRepository hoiDongRepo,
                          ThanhVienHoiDongRepository thanhVienRepo,
                          PhanCongDeTaiRepository phanCongRepo,
                          DeTaiClient deTaiClient,
                          StorageClient storageClient) {
        this(hoiDongRepo, thanhVienRepo, phanCongRepo,
                new CouncilHelper(hoiDongRepo, thanhVienRepo, phanCongRepo,
                        deTaiClient, storageClient));
    }

    @Transactional
    public HoiDongDTO taoHoiDong(TaoHoiDongRequest req, String authRole) {
        HoiDong saved = hoiDongRepo.save(councilHelper.buildNewCouncil(req));
        return councilHelper.toDto(saved, List.of(), List.of());
    }

    public List<HoiDongDTO> getAllHoiDong() {
        return councilHelper.buildAllCouncilDtos(hoiDongRepo.findAll());
    }

    public HoiDongDTO getHoiDongByMa(String maHoiDong) {
        HoiDong hd = councilHelper.findCouncilOrThrow(maHoiDong);
        List<ThanhVienHoiDong> members = thanhVienRepo.findByMaHoiDong(maHoiDong);
        List<PhanCongDeTai> topics = phanCongRepo.findByMaHoiDong(maHoiDong);
        return councilHelper.toDto(hd, members, topics);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ThanhVienHoiDongDTO phanCongGiangVien(String maHd, PhanCongGVRequest req, String role) {
        HoiDong hd = councilHelper.findCouncilOrThrow(maHd);
        var cycle = lockCycle(hd);
        ThanhVienHoiDong saved = thanhVienRepo.save(councilHelper.buildCouncilMember(hd, req, cycle));
        return councilHelper.toMemberDto(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PhanCongDeTaiDTO ganDeTai(String maHd, GanDeTaiRequest req, String role) {
        HoiDong hd = councilHelper.findCouncilOrThrow(maHd);
        var cycle = lockCycle(hd);
        PhanCongDeTai saved = phanCongRepo.save(councilHelper.buildTopicAssignment(hd, req, cycle));
        return councilHelper.toAssignmentDto(saved);
    }

    // Hai hội đồng cùng đợt có thể cùng phân công cho một giảng viên.
    private List<String> lockCycle(HoiDong hd) {
        return hoiDongRepo.findByMaDotOrderByIdAsc(hd.getMaDot()).stream()
                .map(HoiDong::getMaHoiDong).toList();
    }

    @Transactional
    public void xoaHoiDong(String maHoiDong, String authRole) {
        HoiDong hd = councilHelper.findCouncilOrThrow(maHoiDong);
        thanhVienRepo.deleteByMaHoiDong(maHoiDong);
        phanCongRepo.deleteByMaHoiDong(maHoiDong);
        hoiDongRepo.delete(hd);
    }

    @Transactional
    public void xoaThanhVien(String maHoiDong, Long thanhVienId, String authRole) {
        ThanhVienHoiDong tv = councilHelper.timThanhVienHoiDong(maHoiDong, thanhVienId);
        thanhVienRepo.delete(tv);
    }

    @Transactional
    public void goDeTai(String maHoiDong, Long phanCongId, String authRole) {
        PhanCongDeTai pc = councilHelper.timPhanCongDeTai(maHoiDong, phanCongId);
        phanCongRepo.delete(pc);
    }
}
