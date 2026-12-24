package com.soa.detai.client;

import com.soa.detai.dto.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "notification-service", url = "${app.services.notification-url:http://localhost:8087}")
public interface NotificationClient {

    @PostMapping("/api/v1/thong-bao/gui")
    ApiResponse<Object> guiThongBao(@RequestBody ThongBaoPayload req);

    class ThongBaoPayload {
        private String maNguoiNhan;
        private String tieuDe;
        private String noiDung;
        private String loaiThongBao;

        public ThongBaoPayload() {}

        public ThongBaoPayload(String maNguoiNhan, String tieuDe, String noiDung, String loaiThongBao) {
            this.maNguoiNhan = maNguoiNhan;
            this.tieuDe = tieuDe;
            this.noiDung = noiDung;
            this.loaiThongBao = loaiThongBao;
        }

        public String getMaNguoiNhan() { return maNguoiNhan; }
        public void setMaNguoiNhan(String maNguoiNhan) { this.maNguoiNhan = maNguoiNhan; }
        public String getTieuDe() { return tieuDe; }
        public void setTieuDe(String tieuDe) { this.tieuDe = tieuDe; }
        public String getNoiDung() { return noiDung; }
        public void setNoiDung(String noiDung) { this.noiDung = noiDung; }
        public String getLoaiThongBao() { return loaiThongBao; }
        public void setLoaiThongBao(String loaiThongBao) { this.loaiThongBao = loaiThongBao; }
    }
}
