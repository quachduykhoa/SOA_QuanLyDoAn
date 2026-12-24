package com.soa.task.repository;

import com.soa.task.entity.CongViec;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CongViecRepository extends JpaRepository<CongViec, Long> {
    List<CongViec> findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc(String maDeTai);
    int countByMaDeTaiAndCotTrangThai(String maDeTai, String cotTrangThai);
}
