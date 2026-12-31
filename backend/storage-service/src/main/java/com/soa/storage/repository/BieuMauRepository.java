package com.soa.storage.repository;

import com.soa.storage.entity.BieuMau;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BieuMauRepository extends JpaRepository<BieuMau, Long> {
    Optional<BieuMau> findByMaMau(String maMau);
    boolean existsByMaMau(String maMau);
    List<BieuMau> findAllByOrderByIdAsc();
}
