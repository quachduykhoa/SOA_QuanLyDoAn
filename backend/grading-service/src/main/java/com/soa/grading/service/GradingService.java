package com.soa.grading.service;

import com.soa.grading.client.CouncilClient;
import com.soa.grading.client.DeTaiClient;
import com.soa.grading.client.StorageClient;
import com.soa.grading.dto.GradingDTOs.*;
import com.soa.grading.entity.Diem;
import com.soa.grading.helper.GradingHelper;
import com.soa.grading.repository.DiemRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class GradingService {

    private final DiemRepository diemRepository;
    private final GradingHelper helper;

    @Autowired
    public GradingService(DiemRepository diemRepository, GradingHelper helper) {
        this.diemRepository = diemRepository;
        this.helper = helper;
    }

    public GradingService(DiemRepository diemRepository,
                          CouncilClient councilClient,
                          DeTaiClient deTaiClient,
                          StorageClient storageClient) {
        this(diemRepository, new GradingHelper(councilClient, deTaiClient, storageClient));
    }

    public DiemDTO nhapDiem(NhapDiemRequest req, String role, String maUser, String tenUser) {
        Diem diem = helper.prepareNewScore(req, role, maUser, tenUser, diemRepository);
        return helper.toDto(diemRepository.save(diem));
    }

    public DiemDTO suaDiem(Long id, NhapDiemRequest req, String role, String maUser) {
        Diem diem = helper.prepareUpdatedScore(id, req, role, maUser, diemRepository);
        return helper.toDto(diemRepository.save(diem));
    }

    public void xoaDiem(Long id, String role, String maUser) {
        Diem diem = helper.prepareDeletedScore(id, role, maUser, diemRepository);
        diemRepository.delete(diem);
    }

    public List<DiemDTO> getDiemByDeTai(String maDeTai) {
        return diemRepository.findByMaDeTai(maDeTai).stream().map(helper::toDto).toList();
    }

    public DiemTrungBinhDTO tinhDiemTrungBinh(String maDeTai, String loaiDiem) {
        return helper.computeAverage(maDeTai, diemRepository.findByMaDeTai(maDeTai), loaiDiem);
    }
}
