package com.soa.detai.repository;

import com.soa.detai.entity.DeTai;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DeTaiRepository extends JpaRepository<DeTai, Long>, JpaSpecificationExecutor<DeTai> {
    Optional<DeTai> findByMaDeTai(String maDeTai);
    boolean existsByMaDeTai(String maDeTai);
    boolean existsByMaDot(String maDot);
    List<DeTai> findByMaDot(String maDot);
    List<DeTai> findByTrangThai(String trangThai);
    List<DeTai> findByMaKhoa(String maKhoa);
    List<DeTai> findByMaGvhd(String maGvhd);
    List<DeTai> findByMaDeTaiIn(Collection<String> maDeTaiList);
    List<DeTai> findByTrangThaiAndHuyHenLucLessThanEqual(String trangThai, LocalDateTime time);
}
