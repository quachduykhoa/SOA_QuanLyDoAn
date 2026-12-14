package com.soa.detai.repository;

import com.soa.detai.entity.DotNghienCuu;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DotNghienCuuRepository extends JpaRepository<DotNghienCuu, Long> {
    Optional<DotNghienCuu> findByMaDot(String maDot);
    boolean existsByMaDot(String maDot);
    Optional<DotNghienCuu> findFirstByTrangThaiOrderByNgayTaoDesc(String trangThai);
    List<DotNghienCuu> findByTrangThai(String trangThai);
    List<DotNghienCuu> findAllByOrderByNgayTaoDesc();
}
