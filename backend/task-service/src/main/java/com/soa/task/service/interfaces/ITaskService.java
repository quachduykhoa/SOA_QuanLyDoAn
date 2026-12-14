package com.soa.task.service.interfaces;

import com.soa.task.dto.TaskDTOs.*;
import java.util.List;

public interface ITaskService {
    List<CongViecDTO> getTasksByDeTai(String maDeTai, String authRole, String authMaDinhDanh);
    TienDoDeTaiDTO getTienDoByDeTai(String maDeTai, String authRole, String authMaDinhDanh);
    CongViecDTO createTask(TaoCongViecRequest req, String authRole, String authMaDinhDanh);
    CongViecDTO updateTask(Long id, TaoCongViecRequest req, String authRole, String authMaDinhDanh);
    CongViecDTO moveTask(Long id, DiChuyenCongViecRequest req, String authRole, String authMaDinhDanh);
    void deleteTask(Long id, String authRole, String authMaDinhDanh);
    List<BinhLuanDTO> getComments(Long taskId, String authRole, String authMaDinhDanh);
    BinhLuanDTO addComment(Long taskId, ThemBinhLuanRequest req, String authRole, String authMaDinhDanh, String authName);
}
