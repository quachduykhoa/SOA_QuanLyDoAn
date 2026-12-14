package com.soa.chat.repository;

import com.soa.chat.entity.ChatDaDoc;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ChatDaDocRepository extends JpaRepository<ChatDaDoc, Long> {
    Optional<ChatDaDoc> findByMaDeTaiAndMaNguoiDung(String maDeTai, String maNguoiDung);
}
