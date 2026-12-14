package com.soa.council.repository;

import com.soa.council.entity.PhanCongDeTai;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface PhanCongDeTaiRepository extends JpaRepository<PhanCongDeTai, Long> {
    List<PhanCongDeTai> findByMaHoiDong(String maHoiDong);
    List<PhanCongDeTai> findByMaHoiDongIn(List<String> maHoiDongs);
    List<PhanCongDeTai> findByMaDeTai(String maDeTai);
    boolean existsByMaHoiDongAndMaDeTai(String maHoiDong, String maDeTai);
    void deleteByMaHoiDong(String maHoiDong);
}
