package com.soa.chat.repository;

import com.soa.chat.entity.TinNhan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TinNhanRepository extends JpaRepository<TinNhan, Long> {
    List<TinNhan> findByMaDeTaiOrderByIdAsc(String maDeTai);
    Optional<TinNhan> findTopByMaDeTaiOrderByIdDesc(String maDeTai);
    List<TinNhan> findByMaDeTaiAndIdGreaterThanOrderByIdAsc(String maDeTai, Long lastId);
    long countByMaDeTaiAndIdGreaterThanAndMaNguoiGuiNot(String maDeTai, Long lastId, String maNguoiGui);
}
