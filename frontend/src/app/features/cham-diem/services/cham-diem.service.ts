import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ApiResponse, Diem, DiemTrungBinh } from '../../../shared/models/api.model';

@Injectable({
  providedIn: 'root'
})
export class ChamDiemService {
  private readonly baseUrl = `${environment.apiUrl}/diem`;

  constructor(private http: HttpClient) {}

  getByDeTai(maDeTai: string): Observable<ApiResponse<Diem[]>> {
    const params = new HttpParams().set('maDeTai', maDeTai);
    return this.http.get<ApiResponse<Diem[]>>(this.baseUrl, { params });
  }

  getTrungBinh(maDeTai: string, loaiDiem?: string): Observable<ApiResponse<DiemTrungBinh>> {
    let params = new HttpParams();
    if (loaiDiem && loaiDiem.trim()) {
      params = params.set('loaiDiem', loaiDiem.trim());
    }
    return this.http.get<ApiResponse<DiemTrungBinh>>(`${this.baseUrl}/trung-binh/${maDeTai}`, { params });
  }

  nhapDiem(req: { maDeTai: string; maGv: string; tenGv: string; loaiDiem: string; diemSo: number; nhanXet: string }): Observable<ApiResponse<Diem>> {
    return this.http.post<ApiResponse<Diem>>(this.baseUrl, req);
  }

  suaDiem(id: number, req: { loaiDiem?: string; diemSo: number; nhanXet: string }): Observable<ApiResponse<Diem>> {
    return this.http.put<ApiResponse<Diem>>(`${this.baseUrl}/${id}`, req);
  }

  xoaDiem(id: number): Observable<ApiResponse<void>> {
    return this.http.delete<ApiResponse<void>>(`${this.baseUrl}/${id}`);
  }
}
