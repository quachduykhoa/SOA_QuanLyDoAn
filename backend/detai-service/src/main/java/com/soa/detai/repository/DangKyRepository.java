package com.soa.detai.repository;

import com.soa.detai.entity.DangKy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DangKyRepository extends JpaRepository<DangKy, Long> {
    List<DangKy> findByMaDeTai(String maDeTai);
    List<DangKy> findByMaDeTaiIn(Collection<String> maDeTaiList);
    List<DangKy> findByMaSv(String maSv);
    Optional<DangKy> findByMaSvAndMaDeTai(String maSv, String maDeTai);
    void deleteByMaDeTai(String maDeTai);
    List<DangKy> findByRutHenLucIsNotNullAndRutHenLucLessThanEqual(LocalDateTime time);
}
