import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ApiResponse, DangKyRequest, DeTai, PageResult, TaoDeTaiRequest } from '../../../shared/models/api.model';

@Injectable({
  providedIn: 'root'
})
export class DeTaiService {
  private readonly baseUrl = `${environment.apiUrl}/detai`;

  constructor(private http: HttpClient) {}

  getAll(trangThai?: string): Observable<ApiResponse<DeTai[]>> {
    let params = new HttpParams();
    if (trangThai) {
      params = params.set('trangThai', trangThai);
    }
    return this.http.get<ApiResponse<DeTai[]>>(this.baseUrl, { params });
  }

  timKiem(q?: string, trangThai?: string, linhVuc?: string, page = 0, size = 20): Observable<ApiResponse<PageResult<DeTai>>> {
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    if (q && q.trim()) params = params.set('q', q.trim());
    if (trangThai && trangThai.trim()) params = params.set('trangThai', trangThai.trim());
    if (linhVuc && linhVuc.trim()) params = params.set('linhVuc', linhVuc.trim());
    return this.http.get<ApiResponse<PageResult<DeTai>>>(`${this.baseUrl}/tim-kiem`, { params });
  }

  getCuaToi(): Observable<ApiResponse<DeTai[]>> {
    return this.http.get<ApiResponse<DeTai[]>>(`${this.baseUrl}/cua-toi`);
  }

  getByMa(maDeTai: string): Observable<ApiResponse<DeTai>> {
    return this.http.get<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}`);
  }

  create(req: TaoDeTaiRequest): Observable<ApiResponse<DeTai>> {
    return this.http.post<ApiResponse<DeTai>>(this.baseUrl, req);
  }

  update(maDeTai: string, req: Partial<TaoDeTaiRequest>): Observable<ApiResponse<DeTai>> {
    return this.http.put<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}`, req);
  }

  delete(maDeTai: string): Observable<ApiResponse<void>> {
    return this.http.delete<ApiResponse<void>>(`${this.baseUrl}/${maDeTai}`);
  }

  duyet(maDeTai: string): Observable<ApiResponse<DeTai>> {
    return this.http.post<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}/duyet`, {});
  }

  xetDuyetThuyetMinh(maDeTai: string, chapNhan: boolean, lyDo?: string): Observable<ApiResponse<DeTai>> {
    return this.http.post<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}/xet-duyet-thuyet-minh`, { chapNhan, lyDo });
  }

  nopBaoCaoNghiemThu(maDeTai: string): Observable<ApiResponse<DeTai>> {
    return this.http.post<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}/nop-nghiem-thu`, {});
  }

  huy(maDeTai: string): Observable<ApiResponse<DeTai>> {
    return this.http.post<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}/huy`, {});
  }

  boHuy(maDeTai: string): Observable<ApiResponse<DeTai>> {
    return this.http.post<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}/bo-huy`, {});
  }

  yeuCauRut(dangKyId: number): Observable<ApiResponse<any>> {
    return this.http.post<ApiResponse<any>>(`${this.baseUrl}/dang-ky/${dangKyId}/rut`, {});
  }

  boRut(dangKyId: number): Observable<ApiResponse<any>> {
    return this.http.post<ApiResponse<any>>(`${this.baseUrl}/dang-ky/${dangKyId}/bo-rut`, {});
  }

  giaHan(maDeTai: string): Observable<ApiResponse<DeTai>> {
    return this.http.post<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}/gia-han`, {});
  }

  nghiemThu(maDeTai: string): Observable<ApiResponse<DeTai>> {
    return this.http.post<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}/nghiem-thu`, {});
  }

  phanCongDaiDien(maDeTai: string, maSv: string): Observable<ApiResponse<DeTai>> {
    return this.http.put<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}/phan-cong-dai-dien`, { maSv });
  }

  getDangKyChoDuyet(maDeTai: string, q?: string): Observable<ApiResponse<any[]>> {
    let params = new HttpParams();
    if (q && q.trim()) params = params.set('q', q.trim());
    return this.http.get<ApiResponse<any[]>>(`${this.baseUrl}/${maDeTai}/dang-ky-cho-duyet`, { params });
  }

  duyetThanhVien(maDeTai: string, dangKyId: number, chapNhan: boolean): Observable<ApiResponse<DeTai>> {
    return this.http.put<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}/dang-ky/${dangKyId}/duyet`, { chapNhan });
  }

  kickThanhVien(maDeTai: string, dangKyId: number): Observable<ApiResponse<DeTai>> {
    return this.http.delete<ApiResponse<DeTai>>(`${this.baseUrl}/${maDeTai}/thanh-vien/${dangKyId}`);
  }

  dangKy(req: DangKyRequest): Observable<ApiResponse<any>> {
    return this.http.post<ApiResponse<any>>(`${this.baseUrl}/dang-ky`, req);
  }

  huyDangKy(dangKyId: number): Observable<ApiResponse<void>> {
    return this.http.delete<ApiResponse<void>>(`${this.baseUrl}/dang-ky/${dangKyId}`);
  }
}
