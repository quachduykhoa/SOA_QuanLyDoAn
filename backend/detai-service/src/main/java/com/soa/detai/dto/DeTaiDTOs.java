package com.soa.detai.dto;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class DeTaiDTOs {

    public static class ThanhVienDeTaiDTO implements Serializable {
        private Long id;
        private String maSv;
        private String hoTen;
        private String lop;
        private String khoa;
        private String email;
        private String vaiTroThanhVien;
        private String trangThai;
        private LocalDateTime ngayDangKy;
        private LocalDateTime rutHenLuc;

        public ThanhVienDeTaiDTO() {}

        public ThanhVienDeTaiDTO(Long id, String maSv, String hoTen, String vaiTroThanhVien, String trangThai) {
            this.id = id;
            this.maSv = maSv;
            this.hoTen = hoTen;
            this.vaiTroThanhVien = vaiTroThanhVien;
            this.trangThai = trangThai;
        }

        public ThanhVienDeTaiDTO(Long id, String maSv, String hoTen, String vaiTroThanhVien, String trangThai, LocalDateTime ngayDangKy) {
            this(id, maSv, hoTen, vaiTroThanhVien, trangThai);
            this.ngayDangKy = ngayDangKy;
        }

        public ThanhVienDeTaiDTO(Long id, String maSv, String hoTen, String vaiTroThanhVien, String trangThai, LocalDateTime ngayDangKy, LocalDateTime rutHenLuc) {
            this(id, maSv, hoTen, vaiTroThanhVien, trangThai, ngayDangKy);
            this.rutHenLuc = rutHenLuc;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getMaSv() { return maSv; }
        public void setMaSv(String maSv) { this.maSv = maSv; }
        public String getHoTen() { return hoTen; }
        public void setHoTen(String hoTen) { this.hoTen = hoTen; }
        public String getLop() { return lop; }
        public void setLop(String lop) { this.lop = lop; }
        public String getKhoa() { return khoa; }
        public void setKhoa(String khoa) { this.khoa = khoa; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getVaiTroThanhVien() { return vaiTroThanhVien; }
        public void setVaiTroThanhVien(String vaiTroThanhVien) { this.vaiTroThanhVien = vaiTroThanhVien; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public LocalDateTime getNgayDangKy() { return ngayDangKy; }
        public void setNgayDangKy(LocalDateTime ngayDangKy) { this.ngayDangKy = ngayDangKy; }
        public LocalDateTime getRutHenLuc() { return rutHenLuc; }
        public void setRutHenLuc(LocalDateTime rutHenLuc) { this.rutHenLuc = rutHenLuc; }
    }

    public static class DeTaiDTO implements Serializable {
        private String maDeTai;
        private String tenDeTai;
        private String moTa;
        private String linhVuc;
        private Double kinhPhiDuKien;
        private String maSvChuNhiem;
        private String maGvhd;
        private String tenGvhd;
        private String khoaGvhd;
        private String maDot;
        private String tenDot;
        private String maKhoa;
        private String loaiDeTai;
        private Integer soLuongHienTai;
        private Integer soLuongToiDa;
        private String trangThai;
        private String lyDoTuChoi;
        private String trangThaiTruocHuy;
        private LocalDateTime huyHenLuc;
        private LocalDateTime ngayTao;
        private List<ThanhVienDeTaiDTO> thanhVienList = new ArrayList<>();
        private List<ThanhVienDeTaiDTO> dangKyChoDuyetList = new ArrayList<>();

        public DeTaiDTO() {}

        public DeTaiDTO(String maDeTai, String tenDeTai, String moTa, String linhVuc, Double kinhPhiDuKien, String maSvChuNhiem, String maGvhd, String tenGvhd, Integer soLuongHienTai, Integer soLuongToiDa, String trangThai, LocalDateTime ngayTao) {
            this.maDeTai = maDeTai;
            this.tenDeTai = tenDeTai;
            this.moTa = moTa;
            this.linhVuc = linhVuc;
            this.kinhPhiDuKien = kinhPhiDuKien;
            this.maSvChuNhiem = maSvChuNhiem;
            this.maGvhd = maGvhd;
            this.tenGvhd = tenGvhd;
            this.soLuongHienTai = soLuongHienTai;
            this.soLuongToiDa = soLuongToiDa;
            this.trangThai = trangThai;
            this.ngayTao = ngayTao;
        }

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTenDeTai() { return tenDeTai; }
        public void setTenDeTai(String tenDeTai) { this.tenDeTai = tenDeTai; }
        public String getMoTa() { return moTa; }
        public void setMoTa(String moTa) { this.moTa = moTa; }
        public String getLinhVuc() { return linhVuc; }
        public void setLinhVuc(String linhVuc) { this.linhVuc = linhVuc; }
        public Double getKinhPhiDuKien() { return kinhPhiDuKien; }
        public void setKinhPhiDuKien(Double kinhPhiDuKien) { this.kinhPhiDuKien = kinhPhiDuKien; }
        public String getMaSvChuNhiem() { return maSvChuNhiem; }
        public void setMaSvChuNhiem(String maSvChuNhiem) { this.maSvChuNhiem = maSvChuNhiem; }
        public String getMaGvhd() { return maGvhd; }
        public void setMaGvhd(String maGvhd) { this.maGvhd = maGvhd; }
        public String getTenGvhd() { return tenGvhd; }
        public void setTenGvhd(String tenGvhd) { this.tenGvhd = tenGvhd; }
        public String getKhoaGvhd() { return khoaGvhd; }
        public void setKhoaGvhd(String khoaGvhd) { this.khoaGvhd = khoaGvhd; }
        public String getMaDot() { return maDot; }
        public void setMaDot(String maDot) { this.maDot = maDot; }
        public String getTenDot() { return tenDot; }
        public void setTenDot(String tenDot) { this.tenDot = tenDot; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
        public String getLoaiDeTai() { return loaiDeTai; }
        public void setLoaiDeTai(String loaiDeTai) { this.loaiDeTai = loaiDeTai; }
        public Integer getSoLuongHienTai() { return soLuongHienTai; }
        public void setSoLuongHienTai(Integer soLuongHienTai) { this.soLuongHienTai = soLuongHienTai; }
        public Integer getSoLuongToiDa() { return soLuongToiDa; }
        public void setSoLuongToiDa(Integer soLuongToiDa) { this.soLuongToiDa = soLuongToiDa; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public String getLyDoTuChoi() { return lyDoTuChoi; }
        public void setLyDoTuChoi(String lyDoTuChoi) { this.lyDoTuChoi = lyDoTuChoi; }
        public String getTrangThaiTruocHuy() { return trangThaiTruocHuy; }
        public void setTrangThaiTruocHuy(String trangThaiTruocHuy) { this.trangThaiTruocHuy = trangThaiTruocHuy; }
        public LocalDateTime getHuyHenLuc() { return huyHenLuc; }
        public void setHuyHenLuc(LocalDateTime huyHenLuc) { this.huyHenLuc = huyHenLuc; }
        public LocalDateTime getNgayTao() { return ngayTao; }
        public void setNgayTao(LocalDateTime ngayTao) { this.ngayTao = ngayTao; }
        public List<ThanhVienDeTaiDTO> getThanhVienList() { return thanhVienList; }
        public void setThanhVienList(List<ThanhVienDeTaiDTO> thanhVienList) { this.thanhVienList = thanhVienList; }
        public List<ThanhVienDeTaiDTO> getDangKyChoDuyetList() { return dangKyChoDuyetList; }
        public void setDangKyChoDuyetList(List<ThanhVienDeTaiDTO> dangKyChoDuyetList) { this.dangKyChoDuyetList = dangKyChoDuyetList; }
    }

    public static class TaoDeTaiRequest {
        private String maDeTai;
        private String tenDeTai;
        private String moTa;
        private String linhVuc;
        private Double kinhPhiDuKien;
        private String maSvChuNhiem;
        private String maGvhd;
        private String tenGvhd;
        private String khoaGvhd;
        private String maDot;
        private String maKhoa;
        private String loaiDeTai;
        private Integer soLuongToiDa;

        public TaoDeTaiRequest() {}

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTenDeTai() { return tenDeTai; }
        public void setTenDeTai(String tenDeTai) { this.tenDeTai = tenDeTai; }
        public String getMoTa() { return moTa; }
        public void setMoTa(String moTa) { this.moTa = moTa; }
        public String getLinhVuc() { return linhVuc; }
        public void setLinhVuc(String linhVuc) { this.linhVuc = linhVuc; }
        public Double getKinhPhiDuKien() { return kinhPhiDuKien; }
        public void setKinhPhiDuKien(Double kinhPhiDuKien) { this.kinhPhiDuKien = kinhPhiDuKien; }
        public String getMaSvChuNhiem() { return maSvChuNhiem; }
        public void setMaSvChuNhiem(String maSvChuNhiem) { this.maSvChuNhiem = maSvChuNhiem; }
        public String getMaGvhd() { return maGvhd; }
        public void setMaGvhd(String maGvhd) { this.maGvhd = maGvhd; }
        public String getTenGvhd() { return tenGvhd; }
        public void setTenGvhd(String tenGvhd) { this.tenGvhd = tenGvhd; }
        public String getKhoaGvhd() { return khoaGvhd; }
        public void setKhoaGvhd(String khoaGvhd) { this.khoaGvhd = khoaGvhd; }
        public String getMaDot() { return maDot; }
        public void setMaDot(String maDot) { this.maDot = maDot; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
        public String getLoaiDeTai() { return loaiDeTai; }
        public void setLoaiDeTai(String loaiDeTai) { this.loaiDeTai = loaiDeTai; }
        public Integer getSoLuongToiDa() { return soLuongToiDa; }
        public void setSoLuongToiDa(Integer soLuongToiDa) { this.soLuongToiDa = soLuongToiDa; }
    }

    public static class DangKyDTO {
        private Long id;
        private String maDeTai;
        private String maSv;
        private String vaiTroThanhVien;
        private String trangThai;
        private LocalDateTime ngayDangKy;
        private LocalDateTime rutHenLuc;

        public DangKyDTO() {}

        public DangKyDTO(Long id, String maDeTai, String maSv, String vaiTroThanhVien, String trangThai, LocalDateTime ngayDangKy) {
            this.id = id;
            this.maDeTai = maDeTai;
            this.maSv = maSv;
            this.vaiTroThanhVien = vaiTroThanhVien;
            this.trangThai = trangThai;
            this.ngayDangKy = ngayDangKy;
        }

        public DangKyDTO(Long id, String maDeTai, String maSv, String vaiTroThanhVien, String trangThai, LocalDateTime ngayDangKy, LocalDateTime rutHenLuc) {
            this(id, maDeTai, maSv, vaiTroThanhVien, trangThai, ngayDangKy);
            this.rutHenLuc = rutHenLuc;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getMaSv() { return maSv; }
        public void setMaSv(String maSv) { this.maSv = maSv; }
        public String getVaiTroThanhVien() { return vaiTroThanhVien; }
        public void setVaiTroThanhVien(String vaiTroThanhVien) { this.vaiTroThanhVien = vaiTroThanhVien; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public LocalDateTime getNgayDangKy() { return ngayDangKy; }
        public void setNgayDangKy(LocalDateTime ngayDangKy) { this.ngayDangKy = ngayDangKy; }
        public LocalDateTime getRutHenLuc() { return rutHenLuc; }
        public void setRutHenLuc(LocalDateTime rutHenLuc) { this.rutHenLuc = rutHenLuc; }
    }

    public static class DangKyRequest {
        private String maDeTai;
        private String maSv;

        public DangKyRequest() {}
        public DangKyRequest(String maDeTai, String maSv) {
            this.maDeTai = maDeTai;
            this.maSv = maSv;
        }

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getMaSv() { return maSv; }
        public void setMaSv(String maSv) { this.maSv = maSv; }
    }

    public static class PhanCongDaiDienRequest {
        private String maSv;

        public PhanCongDaiDienRequest() {}
        public PhanCongDaiDienRequest(String maSv) { this.maSv = maSv; }

        public String getMaSv() { return maSv; }
        public void setMaSv(String maSv) { this.maSv = maSv; }
    }

    public static class PageResult<T> implements Serializable {
        private List<T> content;
        private int page;
        private int size;
        private long totalElements;
        private int totalPages;

        public PageResult() {}

        public PageResult(List<T> content, int page, int size, long totalElements, int totalPages) {
            this.content = content;
            this.page = page;
            this.size = size;
            this.totalElements = totalElements;
            this.totalPages = totalPages;
        }

        public List<T> getContent() { return content; }
        public void setContent(List<T> content) { this.content = content; }
        public int getPage() { return page; }
        public void setPage(int page) { this.page = page; }
        public int getSize() { return size; }
        public void setSize(int size) { this.size = size; }
        public long getTotalElements() { return totalElements; }
        public void setTotalElements(long totalElements) { this.totalElements = totalElements; }
        public int getTotalPages() { return totalPages; }
        public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
    }

    public static class SinhVienClientDTO {
        private String maSv;
        private String hoTen;
        private String lop;
        private String khoa;
        private String email;
        private String trangThai;

        public SinhVienClientDTO() {}

        public String getMaSv() { return maSv; }
        public void setMaSv(String maSv) { this.maSv = maSv; }
        public String getHoTen() { return hoTen; }
        public void setHoTen(String hoTen) { this.hoTen = hoTen; }
        public String getLop() { return lop; }
        public void setLop(String lop) { this.lop = lop; }
        public String getKhoa() { return khoa; }
        public void setKhoa(String khoa) { this.khoa = khoa; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
    }

    public static class GiangVienClientDTO {
        private String maGv;
        private String hoTen;
        private String hocVi;
        private String khoa;
        private String boMon;

        public GiangVienClientDTO() {}

        public String getMaGv() { return maGv; }
        public void setMaGv(String maGv) { this.maGv = maGv; }
        public String getHoTen() { return hoTen; }
        public void setHoTen(String hoTen) { this.hoTen = hoTen; }
        public String getHocVi() { return hocVi; }
        public void setHocVi(String hocVi) { this.hocVi = hocVi; }
        public String getKhoa() { return khoa; }
        public void setKhoa(String khoa) { this.khoa = khoa; }
        public String getBoMon() { return boMon; }
        public void setBoMon(String boMon) { this.boMon = boMon; }
    }

    public static class DuyetThanhVienRequest {
        private boolean chapNhan;

        public DuyetThanhVienRequest() {}
        public DuyetThanhVienRequest(boolean chapNhan) { this.chapNhan = chapNhan; }

        public boolean isChapNhan() { return chapNhan; }
        public void setChapNhan(boolean chapNhan) { this.chapNhan = chapNhan; }
    }

    public static class DiemClientDTO {
        private Long id;
        private String maDeTai;
        private String maGv;
        private String loaiDiem;
        private Double diemSo;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getMaGv() { return maGv; }
        public void setMaGv(String maGv) { this.maGv = maGv; }
        public String getLoaiDiem() { return loaiDiem; }
        public void setLoaiDiem(String loaiDiem) { this.loaiDiem = loaiDiem; }
        public Double getDiemSo() { return diemSo; }
        public void setDiemSo(Double diemSo) { this.diemSo = diemSo; }
    }

    public static class XetDuyetThuyetMinhRequest {
        private boolean chapNhan;
        private String lyDo;

        public boolean isChapNhan() { return chapNhan; }
        public void setChapNhan(boolean chapNhan) { this.chapNhan = chapNhan; }
        public String getLyDo() { return lyDo; }
        public void setLyDo(String lyDo) { this.lyDo = lyDo; }
    }

    public static class HoSoStatusClientDTO {
        private String maDeTai;
        private boolean hasThuyetMinh;
        private boolean hasBaoCaoTienDo;
        private boolean hasBaoCaoNghiemThu;
        private long thuyetMinhCount;
        private long baoCaoTienDoCount;
        private long baoCaoNghiemThuCount;

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public boolean isHasThuyetMinh() { return hasThuyetMinh; }
        public void setHasThuyetMinh(boolean hasThuyetMinh) { this.hasThuyetMinh = hasThuyetMinh; }
        public boolean isHasBaoCaoTienDo() { return hasBaoCaoTienDo; }
        public void setHasBaoCaoTienDo(boolean hasBaoCaoTienDo) { this.hasBaoCaoTienDo = hasBaoCaoTienDo; }
        public boolean isHasBaoCaoNghiemThu() { return hasBaoCaoNghiemThu; }
        public void setHasBaoCaoNghiemThu(boolean hasBaoCaoNghiemThu) { this.hasBaoCaoNghiemThu = hasBaoCaoNghiemThu; }
        public long getThuyetMinhCount() { return thuyetMinhCount; }
        public void setThuyetMinhCount(long thuyetMinhCount) { this.thuyetMinhCount = thuyetMinhCount; }
        public long getBaoCaoTienDoCount() { return baoCaoTienDoCount; }
        public void setBaoCaoTienDoCount(long baoCaoTienDoCount) { this.baoCaoTienDoCount = baoCaoTienDoCount; }
        public long getBaoCaoNghiemThuCount() { return baoCaoNghiemThuCount; }
        public void setBaoCaoNghiemThuCount(long baoCaoNghiemThuCount) { this.baoCaoNghiemThuCount = baoCaoNghiemThuCount; }
    }

    public static class ThanhVienHoiDongClientDTO {
        private String maGv;
        private String vaiTro;

        public String getMaGv() { return maGv; }
        public void setMaGv(String maGv) { this.maGv = maGv; }
        public String getVaiTro() { return vaiTro; }
        public void setVaiTro(String vaiTro) { this.vaiTro = vaiTro; }
    }

    public static class PhanCongDeTaiClientDTO {
        private String maDeTai;

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
    }

    public static class HoiDongClientDTO {
        private String maHoiDong;
        private String loaiHoiDong;
        private List<ThanhVienHoiDongClientDTO> thanhVienList = new ArrayList<>();
        private List<PhanCongDeTaiClientDTO> deTaiList = new ArrayList<>();

        public String getMaHoiDong() { return maHoiDong; }
        public void setMaHoiDong(String maHoiDong) { this.maHoiDong = maHoiDong; }
        public String getLoaiHoiDong() { return loaiHoiDong; }
        public void setLoaiHoiDong(String loaiHoiDong) { this.loaiHoiDong = loaiHoiDong; }
        public List<ThanhVienHoiDongClientDTO> getThanhVienList() { return thanhVienList; }
        public void setThanhVienList(List<ThanhVienHoiDongClientDTO> thanhVienList) { this.thanhVienList = thanhVienList; }
        public List<PhanCongDeTaiClientDTO> getDeTaiList() { return deTaiList; }
        public void setDeTaiList(List<PhanCongDeTaiClientDTO> deTaiList) { this.deTaiList = deTaiList; }
    }

    public static class DotNghienCuuDTO implements Serializable {
        private Long id;
        private String maDot;
        private String tenDot;
        private String moTa;
        private LocalDate ngayMoDangKy;
        private LocalDate hanDangKy;
        private LocalDate hanNopThuyetMinh;
        private LocalDate tuNgayChamDeCuong;
        private LocalDate hanChamDeCuong;
        private LocalDate hanNopBaoCao;
        private LocalDate tuNgayChamNghiemThu;
        private LocalDate hanChamNghiemThu;
        private String trangThai;
        private String maKhoa;
        private String loaiDot;
        private LocalDateTime ngayTao;
        private String giaiDoanHienTai;
        private String tenGiaiDoanHienTai;
        private boolean choPhepDangKy;
        private boolean choPhepNopThuyetMinh;
        private boolean choPhepChamDeCuong;
        private boolean choPhepNopBaoCao;
        private boolean choPhepChamNghiemThu;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getMaDot() { return maDot; }
        public void setMaDot(String maDot) { this.maDot = maDot; }
        public String getTenDot() { return tenDot; }
        public void setTenDot(String tenDot) { this.tenDot = tenDot; }
        public String getMoTa() { return moTa; }
        public void setMoTa(String moTa) { this.moTa = moTa; }
        public LocalDate getNgayMoDangKy() { return ngayMoDangKy; }
        public void setNgayMoDangKy(LocalDate ngayMoDangKy) { this.ngayMoDangKy = ngayMoDangKy; }
        public LocalDate getHanDangKy() { return hanDangKy; }
        public void setHanDangKy(LocalDate hanDangKy) { this.hanDangKy = hanDangKy; }
        public LocalDate getHanNopThuyetMinh() { return hanNopThuyetMinh; }
        public void setHanNopThuyetMinh(LocalDate hanNopThuyetMinh) { this.hanNopThuyetMinh = hanNopThuyetMinh; }
        public LocalDate getTuNgayChamDeCuong() { return tuNgayChamDeCuong; }
        public void setTuNgayChamDeCuong(LocalDate tuNgayChamDeCuong) { this.tuNgayChamDeCuong = tuNgayChamDeCuong; }
        public LocalDate getHanChamDeCuong() { return hanChamDeCuong; }
        public void setHanChamDeCuong(LocalDate hanChamDeCuong) { this.hanChamDeCuong = hanChamDeCuong; }
        public LocalDate getHanNopBaoCao() { return hanNopBaoCao; }
        public void setHanNopBaoCao(LocalDate hanNopBaoCao) { this.hanNopBaoCao = hanNopBaoCao; }
        public LocalDate getTuNgayChamNghiemThu() { return tuNgayChamNghiemThu; }
        public void setTuNgayChamNghiemThu(LocalDate tuNgayChamNghiemThu) { this.tuNgayChamNghiemThu = tuNgayChamNghiemThu; }
        public LocalDate getHanChamNghiemThu() { return hanChamNghiemThu; }
        public void setHanChamNghiemThu(LocalDate hanChamNghiemThu) { this.hanChamNghiemThu = hanChamNghiemThu; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
        public String getLoaiDot() { return loaiDot; }
        public void setLoaiDot(String loaiDot) { this.loaiDot = loaiDot; }
        public LocalDateTime getNgayTao() { return ngayTao; }
        public void setNgayTao(LocalDateTime ngayTao) { this.ngayTao = ngayTao; }
        public String getGiaiDoanHienTai() { return giaiDoanHienTai; }
        public void setGiaiDoanHienTai(String giaiDoanHienTai) { this.giaiDoanHienTai = giaiDoanHienTai; }
        public String getTenGiaiDoanHienTai() { return tenGiaiDoanHienTai; }
        public void setTenGiaiDoanHienTai(String tenGiaiDoanHienTai) { this.tenGiaiDoanHienTai = tenGiaiDoanHienTai; }
        public boolean isChoPhepDangKy() { return choPhepDangKy; }
        public void setChoPhepDangKy(boolean choPhepDangKy) { this.choPhepDangKy = choPhepDangKy; }
        public boolean isChoPhepNopThuyetMinh() { return choPhepNopThuyetMinh; }
        public void setChoPhepNopThuyetMinh(boolean choPhepNopThuyetMinh) { this.choPhepNopThuyetMinh = choPhepNopThuyetMinh; }
        public boolean isChoPhepChamDeCuong() { return choPhepChamDeCuong; }
        public void setChoPhepChamDeCuong(boolean choPhepChamDeCuong) { this.choPhepChamDeCuong = choPhepChamDeCuong; }
        public boolean isChoPhepNopBaoCao() { return choPhepNopBaoCao; }
        public void setChoPhepNopBaoCao(boolean choPhepNopBaoCao) { this.choPhepNopBaoCao = choPhepNopBaoCao; }
        public boolean isChoPhepChamNghiemThu() { return choPhepChamNghiemThu; }
        public void setChoPhepChamNghiemThu(boolean choPhepChamNghiemThu) { this.choPhepChamNghiemThu = choPhepChamNghiemThu; }
    }

    public static class TaoDotNghienCuuRequest {
        private String maDot;
        private String tenDot;
        private String moTa;
        private LocalDate ngayMoDangKy;
        private LocalDate hanDangKy;
        private LocalDate hanNopThuyetMinh;
        private LocalDate tuNgayChamDeCuong;
        private LocalDate hanChamDeCuong;
        private LocalDate hanNopBaoCao;
        private LocalDate tuNgayChamNghiemThu;
        private LocalDate hanChamNghiemThu;
        private String trangThai;
        private String maKhoa;
        private String loaiDot;

        public String getMaDot() { return maDot; }
        public void setMaDot(String maDot) { this.maDot = maDot; }
        public String getTenDot() { return tenDot; }
        public void setTenDot(String tenDot) { this.tenDot = tenDot; }
        public String getMoTa() { return moTa; }
        public void setMoTa(String moTa) { this.moTa = moTa; }
        public LocalDate getNgayMoDangKy() { return ngayMoDangKy; }
        public void setNgayMoDangKy(LocalDate ngayMoDangKy) { this.ngayMoDangKy = ngayMoDangKy; }
        public LocalDate getHanDangKy() { return hanDangKy; }
        public void setHanDangKy(LocalDate hanDangKy) { this.hanDangKy = hanDangKy; }
        public LocalDate getHanNopThuyetMinh() { return hanNopThuyetMinh; }
        public void setHanNopThuyetMinh(LocalDate hanNopThuyetMinh) { this.hanNopThuyetMinh = hanNopThuyetMinh; }
        public LocalDate getTuNgayChamDeCuong() { return tuNgayChamDeCuong; }
        public void setTuNgayChamDeCuong(LocalDate tuNgayChamDeCuong) { this.tuNgayChamDeCuong = tuNgayChamDeCuong; }
        public LocalDate getHanChamDeCuong() { return hanChamDeCuong; }
        public void setHanChamDeCuong(LocalDate hanChamDeCuong) { this.hanChamDeCuong = hanChamDeCuong; }
        public LocalDate getHanNopBaoCao() { return hanNopBaoCao; }
        public void setHanNopBaoCao(LocalDate hanNopBaoCao) { this.hanNopBaoCao = hanNopBaoCao; }
        public LocalDate getTuNgayChamNghiemThu() { return tuNgayChamNghiemThu; }
        public void setTuNgayChamNghiemThu(LocalDate tuNgayChamNghiemThu) { this.tuNgayChamNghiemThu = tuNgayChamNghiemThu; }
        public LocalDate getHanChamNghiemThu() { return hanChamNghiemThu; }
        public void setHanChamNghiemThu(LocalDate hanChamNghiemThu) { this.hanChamNghiemThu = hanChamNghiemThu; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
        public String getLoaiDot() { return loaiDot; }
        public void setLoaiDot(String loaiDot) { this.loaiDot = loaiDot; }
    }

    public static class DuplicateCheckRequest {
        private String tenDeTai;
        private String moTa;
        private String excludeMaDeTai;

        public String getTenDeTai() { return tenDeTai; }
        public void setTenDeTai(String tenDeTai) { this.tenDeTai = tenDeTai; }
        public String getMoTa() { return moTa; }
        public void setMoTa(String moTa) { this.moTa = moTa; }
        public String getExcludeMaDeTai() { return excludeMaDeTai; }
        public void setExcludeMaDeTai(String excludeMaDeTai) { this.excludeMaDeTai = excludeMaDeTai; }
    }

    public static class DuplicateMatchDTO {
        private String maDeTai;
        private String tenDeTai;
        private String maDot;
        private String maKhoa;
        private String trangThai;
        private double tyLeTrung;

        public DuplicateMatchDTO() {}
        public DuplicateMatchDTO(String maDeTai, String tenDeTai, String maDot, String maKhoa, String trangThai, double tyLeTrung) {
            this.maDeTai = maDeTai;
            this.tenDeTai = tenDeTai;
            this.maDot = maDot;
            this.maKhoa = maKhoa;
            this.trangThai = trangThai;
            this.tyLeTrung = tyLeTrung;
        }

        public String getMaDeTai() { return maDeTai; }
        public void setMaDeTai(String maDeTai) { this.maDeTai = maDeTai; }
        public String getTenDeTai() { return tenDeTai; }
        public void setTenDeTai(String tenDeTai) { this.tenDeTai = tenDeTai; }
        public String getMaDot() { return maDot; }
        public void setMaDot(String maDot) { this.maDot = maDot; }
        public String getMaKhoa() { return maKhoa; }
        public void setMaKhoa(String maKhoa) { this.maKhoa = maKhoa; }
        public String getTrangThai() { return trangThai; }
        public void setTrangThai(String trangThai) { this.trangThai = trangThai; }
        public double getTyLeTrung() { return tyLeTrung; }
        public void setTyLeTrung(double tyLeTrung) { this.tyLeTrung = tyLeTrung; }
    }

    public static class DuplicateCheckResult {
        private String mucDo;
        private boolean biChan;
        private double tyLeCaoNhat;
        private String thongDiep;
        private List<DuplicateMatchDTO> danhSachTrung;

        public DuplicateCheckResult() {}
        public DuplicateCheckResult(String mucDo, boolean biChan, double tyLeCaoNhat, String thongDiep, List<DuplicateMatchDTO> danhSachTrung) {
            this.mucDo = mucDo;
            this.biChan = biChan;
            this.tyLeCaoNhat = tyLeCaoNhat;
            this.thongDiep = thongDiep;
            this.danhSachTrung = danhSachTrung;
        }

        public String getMucDo() { return mucDo; }
        public void setMucDo(String mucDo) { this.mucDo = mucDo; }
        public boolean isBiChan() { return biChan; }
        public void setBiChan(boolean biChan) { this.biChan = biChan; }
        public double getTyLeCaoNhat() { return tyLeCaoNhat; }
        public void setTyLeCaoNhat(double tyLeCaoNhat) { this.tyLeCaoNhat = tyLeCaoNhat; }
        public String getThongDiep() { return thongDiep; }
        public void setThongDiep(String thongDiep) { this.thongDiep = thongDiep; }
        public List<DuplicateMatchDTO> getDanhSachTrung() { return danhSachTrung; }
        public void setDanhSachTrung(List<DuplicateMatchDTO> danhSachTrung) { this.danhSachTrung = danhSachTrung; }
    }
}
