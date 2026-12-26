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
    private final TaskHelper helper;

    @Autowired
    public TaskService(CongViecRepository congViecRepo,
                       BinhLuanRepository binhLuanRepo,
                       TaskHelper helper) {
        this.congViecRepo = congViecRepo;
        this.binhLuanRepo = binhLuanRepo;
        this.helper = helper;
    }

    public TaskService(CongViecRepository congViecRepo,
                       BinhLuanRepository binhLuanRepo,
                       DeTaiClient deTaiClient) {
        this(congViecRepo, binhLuanRepo, new TaskHelper(congViecRepo, deTaiClient));
    }

    public List<CongViecDTO> getTasksByDeTai(String maDeTai, String role, String maUser) {
        helper.layDeTaiHopLe(maDeTai, role, maUser);
        return congViecRepo.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc(maDeTai)
                .stream().map(helper::toDto).toList();
    }

    public TienDoDeTaiDTO getTienDoByDeTai(String maDeTai, String role, String maUser) {
        DeTaiClientDTO dt = helper.layDeTaiHopLe(maDeTai, role, maUser);
        List<CongViec> tasks = congViecRepo.findByMaDeTaiOrderByCotTrangThaiAscThuTuAscIdAsc(maDeTai);
        return helper.computeTopicProgress(maDeTai, dt, tasks);
    }

    @Transactional
    public CongViecDTO createTask(TaoCongViecRequest req, String role, String maUser) {
        DeTaiClientDTO dt = helper.layDeTaiHopLe(req.maDeTai(), role, maUser);
        CongViec task = helper.buildNewTask(req, dt, maUser);
        return helper.toDto(congViecRepo.save(task));
    }

    @Transactional
    public CongViecDTO updateTask(Long id, TaoCongViecRequest req, String role, String maUser) {
        CongViec cv = helper.findTaskOrThrow(id);
        DeTaiClientDTO dt = helper.layDeTaiHopLe(cv.getMaDeTai(), role, maUser);
        helper.applyTaskUpdates(cv, req, dt);
        return helper.toDto(congViecRepo.save(cv));
    }

    @Transactional
    public CongViecDTO moveTask(Long id, DiChuyenCongViecRequest req, String role, String maUser) {
        CongViec cv = helper.findTaskOrThrow(id);
        helper.layDeTaiHopLe(cv.getMaDeTai(), role, maUser);
        helper.applyTaskMove(cv, req);
        return helper.toDto(congViecRepo.save(cv));
    }

    @Transactional
    public void deleteTask(Long id, String role, String maUser) {
        CongViec cv = helper.findTaskOrThrow(id);
        helper.layDeTaiHopLe(cv.getMaDeTai(), role, maUser);
        binhLuanRepo.deleteByCongViecId(id);
        congViecRepo.delete(cv);
    }

    public List<BinhLuanDTO> getComments(Long taskId, String role, String maUser) {
        CongViec cv = helper.findTaskOrThrow(taskId);
        helper.layDeTaiHopLe(cv.getMaDeTai(), role, maUser);
        return binhLuanRepo.findByCongViecIdOrderByNgayTaoAsc(taskId)
                .stream().map(helper::toCommentDto).toList();
    }

    @Transactional
    public BinhLuanDTO addComment(Long taskId, ThemBinhLuanRequest req,
                                  String role, String maUser, String tenUser) {
        BinhLuanCongViec bl = helper.buildComment(taskId, req, role, maUser, tenUser);
        CongViec cv = helper.findTaskOrThrow(taskId);
        helper.layDeTaiHopLe(cv.getMaDeTai(), role, maUser);
        return helper.toCommentDto(binhLuanRepo.save(bl));
    }
}
