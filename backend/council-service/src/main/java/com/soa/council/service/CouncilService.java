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
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CouncilService {

    private final HoiDongRepository hoiDongRepo;
    private final ThanhVienHoiDongRepository thanhVienRepo;
    private final PhanCongDeTaiRepository phanCongRepo;
    private final CouncilHelper helper;

    @Autowired
    public CouncilService(HoiDongRepository hoiDongRepo,
                          ThanhVienHoiDongRepository thanhVienRepo,
                          PhanCongDeTaiRepository phanCongRepo,
                          CouncilHelper helper) {
        this.hoiDongRepo = hoiDongRepo;
        this.thanhVienRepo = thanhVienRepo;
        this.phanCongRepo = phanCongRepo;
        this.helper = helper;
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
        HoiDong saved = hoiDongRepo.save(helper.buildNewCouncil(req));
        return helper.toDto(saved, List.of(), List.of());
    }

    public List<HoiDongDTO> getAllHoiDong() {
        return helper.buildAllCouncilDtos(hoiDongRepo.findAll());
    }

    public HoiDongDTO getHoiDongByMa(String maHoiDong) {
        HoiDong hd = helper.findCouncilOrThrow(maHoiDong);
        List<ThanhVienHoiDong> members = thanhVienRepo.findByMaHoiDong(maHoiDong);
        List<PhanCongDeTai> topics = phanCongRepo.findByMaHoiDong(maHoiDong);
        return helper.toDto(hd, members, topics);
    }

    @Transactional
    public ThanhVienHoiDongDTO phanCongGiangVien(String maHd, PhanCongGVRequest req, String role) {
        helper.findCouncilOrThrow(maHd);
        ThanhVienHoiDong saved = thanhVienRepo.save(helper.buildCouncilMember(maHd, req));
        return helper.toMemberDto(saved);
    }

    @Transactional
    public PhanCongDeTaiDTO ganDeTai(String maHd, GanDeTaiRequest req, String role) {
        HoiDong hd = helper.findCouncilOrThrow(maHd);
        PhanCongDeTai saved = phanCongRepo.save(helper.buildTopicAssignment(hd, req));
        return helper.toAssignmentDto(saved);
    }

    @Transactional
    public void xoaHoiDong(String maHoiDong, String authRole) {
        HoiDong hd = helper.findCouncilOrThrow(maHoiDong);
        thanhVienRepo.deleteByMaHoiDong(maHoiDong);
        phanCongRepo.deleteByMaHoiDong(maHoiDong);
        hoiDongRepo.delete(hd);
    }

    @Transactional
    public void xoaThanhVien(String maHoiDong, Long thanhVienId, String authRole) {
        ThanhVienHoiDong tv = helper.timThanhVienHoiDong(maHoiDong, thanhVienId);
        thanhVienRepo.delete(tv);
    }

    @Transactional
    public void goDeTai(String maHoiDong, Long phanCongId, String authRole) {
        PhanCongDeTai pc = helper.timPhanCongDeTai(maHoiDong, phanCongId);
        phanCongRepo.delete(pc);
    }
}
