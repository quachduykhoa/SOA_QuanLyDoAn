package com.soa.ai.repository;

import com.soa.ai.entity.VectorIndex;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VectorIndexRepository extends JpaRepository<VectorIndex, Long> {
    Optional<VectorIndex> findByLoaiDoiTuongAndMaDoiTuong(String loaiDoiTuong, String maDoiTuong);
    List<VectorIndex> findByLoaiDoiTuong(String loaiDoiTuong);
    List<VectorIndex> findByLoaiDoiTuongAndMaDoiTuongStartingWith(String loaiDoiTuong, String prefix);
}
