import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ApiResponse, BinhLuanCongViec, CongViec, TienDoNhomDeTai } from '../../../shared/models/api.model';

@Injectable({
  providedIn: 'root'
})
export class CongViecService {
  private readonly baseUrl = `${environment.apiUrl}/cong-viec`;

  constructor(private http: HttpClient) {}

  getByDeTai(maDeTai: string): Observable<ApiResponse<CongViec[]>> {
    const params = new HttpParams().set('maDeTai', maDeTai);
    return this.http.get<ApiResponse<CongViec[]>>(this.baseUrl, { params });
  }

  getTienDo(maDeTai: string): Observable<ApiResponse<TienDoNhomDeTai>> {
    const params = new HttpParams().set('maDeTai', maDeTai);
    return this.http.get<ApiResponse<TienDoNhomDeTai>>(`${this.baseUrl}/tien-do`, { params });
  }

  create(req: Partial<CongViec>): Observable<ApiResponse<CongViec>> {
    return this.http.post<ApiResponse<CongViec>>(this.baseUrl, req);
  }

  update(id: number, req: Partial<CongViec>): Observable<ApiResponse<CongViec>> {
    return this.http.put<ApiResponse<CongViec>>(`${this.baseUrl}/${id}`, req);
  }

  move(id: number, cotTrangThai: string, thuTu: number): Observable<ApiResponse<CongViec>> {
    return this.http.put<ApiResponse<CongViec>>(`${this.baseUrl}/${id}/di-chuyen`, { cotTrangThai, thuTu });
  }

  delete(id: number): Observable<ApiResponse<void>> {
    return this.http.delete<ApiResponse<void>>(`${this.baseUrl}/${id}`);
  }

  getComments(id: number): Observable<ApiResponse<BinhLuanCongViec[]>> {
    return this.http.get<ApiResponse<BinhLuanCongViec[]>>(`${this.baseUrl}/${id}/binh-luan`);
  }

  addComment(id: number, noiDung: string): Observable<ApiResponse<BinhLuanCongViec>> {
    return this.http.post<ApiResponse<BinhLuanCongViec>>(`${this.baseUrl}/${id}/binh-luan`, { noiDung });
  }
}
