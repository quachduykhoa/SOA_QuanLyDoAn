package com.soa.detai.service;

import com.soa.detai.dto.DeTaiDTOs.DotNghienCuuDTO;
import com.soa.detai.dto.DeTaiDTOs.TaoDotNghienCuuRequest;
import com.soa.detai.entity.DotNghienCuu;
import com.soa.detai.helper.DotNghienCuuHelper;
import com.soa.detai.repository.DeTaiRepository;
import com.soa.detai.repository.DotNghienCuuRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DotNghienCuuService {

    private final DotNghienCuuRepository dotRepository;
    private final DeTaiRepository deTaiRepository;
    private final DotNghienCuuHelper helper;

    @Autowired
    public DotNghienCuuService(DotNghienCuuRepository dotRepository,
                               DeTaiRepository deTaiRepository,
                               DotNghienCuuHelper helper) {
        this.dotRepository = dotRepository;
        this.deTaiRepository = deTaiRepository;
        this.helper = helper;
    }

    public DotNghienCuuService(DotNghienCuuRepository dotRepository, DeTaiRepository deTaiRepository) {
        this(dotRepository, deTaiRepository, new DotNghienCuuHelper());
    }

    public DotNghienCuuDTO toDto(DotNghienCuu d) {
        return helper.toDto(d);
    }

    public List<DotNghienCuuDTO> getAllDot() {
        return dotRepository.findAllByOrderByNgayTaoDesc().stream().map(helper::toDto).toList();
    }

    public DotNghienCuuDTO getDotHienTai() {
        return dotRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO")
                .map(helper::toDto).orElse(null);
    }

    public DotNghienCuuDTO getDotByMa(String maDot) {
        return helper.toDto(findDot(maDot));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO createDot(TaoDotNghienCuuRequest req, String authRole) {
        DotNghienCuu d = helper.prepareNewDot(req, dotRepository);
        return helper.toDto(dotRepository.save(d));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO updateDot(String maDot, TaoDotNghienCuuRequest req, String authRole) {
        DotNghienCuu d = helper.prepareUpdatedDot(findDot(maDot), req);
        return helper.toDto(dotRepository.save(d));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO setTrangThai(String maDot, String trangThai, String authRole) {
        DotNghienCuu d = findDot(maDot);
        d.setTrangThai(helper.normalizeStatus(trangThai));
        return helper.toDto(dotRepository.save(d));
    }

    @Transactional
    public void deleteDot(String maDot, String authRole) {
        DotNghienCuu d = findDot(maDot);
        helper.checkCanDelete(maDot, deTaiRepository);
        dotRepository.delete(d);
    }

    private DotNghienCuu findDot(String maDot) {
        return dotRepository.findByMaDot(maDot)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + maDot));
    }
}
