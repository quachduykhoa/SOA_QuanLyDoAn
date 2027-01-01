package com.soa.task.service;

import com.soa.task.client.DeTaiClient;
import com.soa.task.dto.TaskDTOs.*;
import com.soa.task.entity.BinhLuanCongViec;
import com.soa.task.entity.CongViec;
import com.soa.task.helper.TaskHelper;
import com.soa.task.repository.BinhLuanRepository;
import com.soa.task.repository.CongViecRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TaskService {

    private final CongViecRepository congViecRepo;
    private final BinhLuanRepository binhLuanRepo;
    private final TaskHelper taskHelper;

    @Autowired
    public TaskService(CongViecRepository congViecRepo,
                       BinhLuanRepository binhLuanRepo,
                       TaskHelper taskHelper) {
        this.congViecRepo = congViecRepo;
        this.binhLuanRepo = binhLuanRepo;
        this.taskHelper = taskHelper;
    }

    public TaskService(CongViecRepository congViecRepo,
                       BinhLuanRepository binhLuanRepo,
                       DeTaiClient deTaiClient) {
        this(congViecRepo, binhLuanRepo, new TaskHelper(congViecRepo, deTaiClient));
    }

    public List<CongViecDTO> getTasksByDeTai(String maDeTai, String role, String maUser) {
        taskHelper.layDeTaiHopLe(maDeTai, role, maUser);
        return congViecRepo.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc(maDeTai)
                .stream().map(taskHelper::toDto).toList();
    }

    public TienDoDeTaiDTO getTienDoByDeTai(String maDeTai, String role, String maUser) {
        DeTaiClientDTO dt = taskHelper.layDeTaiHopLe(maDeTai, role, maUser);
        List<CongViec> tasks = congViecRepo.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc(maDeTai);
        return taskHelper.computeTopicProgress(maDeTai, dt, tasks);
    }

    @Transactional
    public CongViecDTO createTask(TaoCongViecRequest req, String role, String maUser) {
        DeTaiClientDTO dt = taskHelper.layDeTaiHopLe(req.maDeTai(), role, maUser);
        CongViec task = taskHelper.buildNewTask(req, dt, maUser);
        if ("GIANG_VIEN".equals(role)
                && (!"CAN_LAM".equals(task.getCotTrangThai()) || task.getTienDoPhanTram() != 0)) {
            throw new SecurityException("Giảng viên chỉ được thêm việc ở trạng thái Cần làm với tiến độ 0%.");
        }
        return taskHelper.toDto(congViecRepo.save(task));
    }

    private void requireTaskEditor(String role) {
        if ("GIANG_VIEN".equals(role)) {
            throw new SecurityException("Giảng viên chỉ được xem và thêm công việc.");
        }
    }

    @Transactional
    public CongViecDTO updateTask(Long id, TaoCongViecRequest req, String role, String maUser) {
        requireTaskEditor(role);
        CongViec cv = taskHelper.findTaskOrThrow(id);
        DeTaiClientDTO dt = taskHelper.layDeTaiHopLe(cv.getMaDeTai(), role, maUser);
        taskHelper.applyTaskUpdates(cv, req, dt);
        return taskHelper.toDto(congViecRepo.save(cv));
    }

    @Transactional
    public CongViecDTO moveTask(Long id, DiChuyenCongViecRequest req, String role, String maUser) {
        requireTaskEditor(role);
        CongViec cv = taskHelper.findTaskOrThrow(id);
        taskHelper.layDeTaiHopLe(cv.getMaDeTai(), role, maUser);
        taskHelper.applyTaskMove(cv, req);
        return taskHelper.toDto(congViecRepo.save(cv));
    }

    @Transactional
    public void deleteTask(Long id, String role, String maUser) {
        requireTaskEditor(role);
        CongViec cv = taskHelper.findTaskOrThrow(id);
        taskHelper.layDeTaiHopLe(cv.getMaDeTai(), role, maUser);
        binhLuanRepo.deleteByCongViecId(id);
        congViecRepo.delete(cv);
    }

    public List<BinhLuanDTO> getComments(Long taskId, String role, String maUser) {
        CongViec cv = taskHelper.findTaskOrThrow(taskId);
        taskHelper.layDeTaiHopLe(cv.getMaDeTai(), role, maUser);
        return binhLuanRepo.findByCongViecIdOrderByNgayTaoAsc(taskId)
                .stream().map(taskHelper::toCommentDto).toList();
    }

    @Transactional
    public BinhLuanDTO addComment(Long taskId, ThemBinhLuanRequest req,
                                  String role, String maUser, String tenUser) {
        requireTaskEditor(role);
        BinhLuanCongViec bl = taskHelper.buildComment(taskId, req, role, maUser, tenUser);
        CongViec cv = taskHelper.findTaskOrThrow(taskId);
        taskHelper.layDeTaiHopLe(cv.getMaDeTai(), role, maUser);
        return taskHelper.toCommentDto(binhLuanRepo.save(bl));
    }
}
