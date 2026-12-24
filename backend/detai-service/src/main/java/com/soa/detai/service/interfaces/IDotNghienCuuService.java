package com.soa.detai.service.interfaces;

import com.soa.detai.dto.DeTaiDTOs.DotNghienCuuDTO;
import com.soa.detai.dto.DeTaiDTOs.TaoDotNghienCuuRequest;

import java.util.List;

public interface IDotNghienCuuService {
    List<DotNghienCuuDTO> getAllDot();
    DotNghienCuuDTO getDotHienTai();
    DotNghienCuuDTO getDotByMa(String maDot);
    DotNghienCuuDTO createDot(TaoDotNghienCuuRequest req, String authRole);
    DotNghienCuuDTO updateDot(String maDot, TaoDotNghienCuuRequest req, String authRole);
    DotNghienCuuDTO moDot(String maDot, String authRole);
    DotNghienCuuDTO dongDot(String maDot, String authRole);
    void deleteDot(String maDot, String authRole);
}
