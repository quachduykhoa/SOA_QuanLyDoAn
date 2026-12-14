import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ApiResponse, HoSoDeTaiStatus, TaiLieu } from '../../../shared/models/api.model';

@Injectable({
  providedIn: 'root'
})
export class TaiLieuService {
  private readonly baseUrl = `${environment.apiUrl}/tai-lieu`;

  constructor(private http: HttpClient) {}

  getByDeTai(maDeTai: string): Observable<ApiResponse<TaiLieu[]>> {
    const params = new HttpParams().set('maDeTai', maDeTai);
    return this.http.get<ApiResponse<TaiLieu[]>>(this.baseUrl, { params });
  }

  getAll(q?: string, loaiTaiLieu?: string, maDeTai?: string): Observable<ApiResponse<TaiLieu[]>> {
    let params = new HttpParams();
    if (q && q.trim()) params = params.set('q', q.trim());
    if (loaiTaiLieu && loaiTaiLieu.trim()) params = params.set('loaiTaiLieu', loaiTaiLieu.trim());
    if (maDeTai && maDeTai.trim()) params = params.set('maDeTai', maDeTai.trim());
    return this.http.get<ApiResponse<TaiLieu[]>>(`${this.baseUrl}/tat-ca`, { params });
  }

  checkUploadPermission(maDeTai: string): Observable<ApiResponse<boolean>> {
    const params = new HttpParams().set('maDeTai', maDeTai);
    return this.http.get<ApiResponse<boolean>>(`${this.baseUrl}/quyen-upload`, { params });
  }

  getHoSoStatus(maDeTai: string): Observable<ApiResponse<HoSoDeTaiStatus>> {
    return this.http.get<ApiResponse<HoSoDeTaiStatus>>(`${this.baseUrl}/trang-thai-ho-so/${maDeTai}`);
  }

  upload(
    maDeTai: string,
    loaiTaiLieu: string,
    cheDoXem: string,
    danhSachNguoiXem: string,
    file: File
  ): Observable<ApiResponse<TaiLieu>> {
    const formData = new FormData();
    formData.append('maDeTai', maDeTai);
    formData.append('loaiTaiLieu', loaiTaiLieu);
    formData.append('cheDoXem', cheDoXem || 'CHI_MINH_TOI');
    if (danhSachNguoiXem && danhSachNguoiXem.trim()) {
      formData.append('danhSachNguoiXem', danhSachNguoiXem.trim());
    }
    formData.append('file', file);
    return this.http.post<ApiResponse<TaiLieu>>(`${this.baseUrl}/upload`, formData);
  }

  updateVisibility(id: number, cheDoXem: string, danhSachNguoiXem: string[]): Observable<ApiResponse<TaiLieu>> {
    return this.http.put<ApiResponse<TaiLieu>>(`${this.baseUrl}/${id}/che-do-xem`, {
      cheDoXem,
      danhSachNguoiXem
    });
  }

  downloadFile(id: number): Observable<Blob> {
    return this.http.get(`${this.baseUrl}/${id}/tai-ve`, { responseType: 'blob' });
  }

  delete(id: number): Observable<ApiResponse<void>> {
    return this.http.delete<ApiResponse<void>>(`${this.baseUrl}/${id}`);
  }
}
