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
    private final DotNghienCuuHelper dotHelper;

    @Autowired
    public DotNghienCuuService(DotNghienCuuRepository dotRepository,
                               DeTaiRepository deTaiRepository,
                               DotNghienCuuHelper dotHelper) {
        this.dotRepository = dotRepository;
        this.deTaiRepository = deTaiRepository;
        this.dotHelper = dotHelper;
    }

    public DotNghienCuuService(DotNghienCuuRepository dotRepository, DeTaiRepository deTaiRepository) {
        this(dotRepository, deTaiRepository, new DotNghienCuuHelper());
    }

    public DotNghienCuuDTO toDto(DotNghienCuu d) {
        return dotHelper.toDto(d);
    }

    public List<DotNghienCuuDTO> getAllDot() {
        return dotRepository.findAllByOrderByNgayTaoDesc().stream().map(dotHelper::toDto).toList();
    }

    public DotNghienCuuDTO getDotHienTai() {
        return dotRepository.findFirstByTrangThaiOrderByNgayTaoDesc("DANG_MO")
                .map(dotHelper::toDto).orElse(null);
    }

    public DotNghienCuuDTO getDotByMa(String maDot) {
        return dotHelper.toDto(findDot(maDot));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO createDot(TaoDotNghienCuuRequest req, String authRole) {
        DotNghienCuu d = dotHelper.prepareNewDot(req, dotRepository);
        return dotHelper.toDto(dotRepository.save(d));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO updateDot(String maDot, TaoDotNghienCuuRequest req, String authRole) {
        DotNghienCuu d = dotHelper.prepareUpdatedDot(findDot(maDot), req);
        return dotHelper.toDto(dotRepository.save(d));
    }

    @Transactional
    @CacheEvict(value = "danhSachDeTai", allEntries = true)
    public DotNghienCuuDTO setTrangThai(String maDot, String trangThai, String authRole) {
        DotNghienCuu d = findDot(maDot);
        d.setTrangThai(dotHelper.normalizeStatus(trangThai));
        return dotHelper.toDto(dotRepository.save(d));
    }

    @Transactional
    public void deleteDot(String maDot, String authRole) {
        DotNghienCuu d = findDot(maDot);
        dotHelper.checkCanDelete(maDot, deTaiRepository);
        dotRepository.delete(d);
    }

    private DotNghienCuu findDot(String maDot) {
        return dotRepository.findByMaDot(maDot)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy Đợt NCKH: " + maDot));
    }
}
