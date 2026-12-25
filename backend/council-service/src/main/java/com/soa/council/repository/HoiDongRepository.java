package com.soa.council.repository;

import com.soa.council.entity.HoiDong;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface HoiDongRepository extends JpaRepository<HoiDong, Long> {
    Optional<HoiDong> findByMaHoiDong(String maHoiDong);
    List<HoiDong> findByMaHoiDongIn(Collection<String> maHoiDongList);
    boolean existsByMaHoiDong(String maHoiDong);
}
