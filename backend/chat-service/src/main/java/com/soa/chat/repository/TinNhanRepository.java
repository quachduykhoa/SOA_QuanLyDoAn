package com.soa.chat.repository;

import com.soa.chat.entity.TinNhan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TinNhanRepository extends JpaRepository<TinNhan, Long> {
    List<TinNhan> findByMaDeTaiOrderByIdAsc(String maDeTai);
    List<TinNhan> findByMaDeTaiAndIdGreaterThanOrderByIdAsc(String maDeTai, Long lastReadMsgId);
    long countByMaDeTaiAndIdGreaterThan(String maDeTai, Long lastReadMsgId);
    long countByMaDeTaiAndIdGreaterThanAndMaNguoiGuiNot(String maDeTai, Long lastReadMsgId, String maNguoiGui);
}
