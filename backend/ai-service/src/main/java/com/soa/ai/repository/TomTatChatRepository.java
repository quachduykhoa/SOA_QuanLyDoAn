package com.soa.ai.repository;

import com.soa.ai.entity.TomTatChat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TomTatChatRepository extends JpaRepository<TomTatChat, Long> {
    Optional<TomTatChat> findTopByMaDeTaiAndMaNguoiDungAndDenMsgIdOrderByNgayTaoDesc(
            String maDeTai, String maNguoiDung, Long denMsgId);
}
