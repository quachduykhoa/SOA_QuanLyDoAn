package com.soa.task.repository;

import com.soa.task.entity.BinhLuanCongViec;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BinhLuanRepository extends JpaRepository<BinhLuanCongViec, Long> {
    List<BinhLuanCongViec> findByCongViecIdOrderByNgayTaoAsc(Long congViecId);
    void deleteByCongViecId(Long congViecId);
}
