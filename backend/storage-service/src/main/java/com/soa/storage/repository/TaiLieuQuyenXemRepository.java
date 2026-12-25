package com.soa.storage.repository;

import com.soa.storage.entity.TaiLieuQuyenXem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;

@Repository
public interface TaiLieuQuyenXemRepository extends JpaRepository<TaiLieuQuyenXem, Long> {
    List<TaiLieuQuyenXem> findByTaiLieuId(Long taiLieuId);
    List<TaiLieuQuyenXem> findByTaiLieuIdIn(Collection<Long> taiLieuIds);
    boolean existsByTaiLieuIdAndMaNguoiDung(Long taiLieuId, String maNguoiDung);
    void deleteByTaiLieuId(Long taiLieuId);
}
