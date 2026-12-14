package com.soa.detai.service.interfaces;

import com.soa.detai.dto.DeTaiDTOs.DotNghienCuuDTO;
import com.soa.detai.dto.DeTaiDTOs.TaoDotNghienCuuRequest;

import java.util.List;

public interface IDotNghienCuuService {
    List<DotNghienCuuDTO> getAllDot();
    DotNghienCuuDTO getDotHienTai();
    DotNghienCuuDTO getDotByMa(String maDot);
    DotNghienCuuDTO createDot(TaoDotNghienCuuRequest req);
    DotNghienCuuDTO updateDot(String maDot, TaoDotNghienCuuRequest req);
    DotNghienCuuDTO moDot(String maDot);
    DotNghienCuuDTO dongDot(String maDot);
    void deleteDot(String maDot);
}
