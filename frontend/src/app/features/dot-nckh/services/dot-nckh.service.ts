import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ApiResponse, DotNghienCuu, TaoDotNghienCuuRequest } from '../../../shared/models/api.model';

@Injectable({ providedIn: 'root' })
export class DotNckhService {
  private readonly apiUrl = `${environment.apiUrl}/dot-nckh`;

  constructor(private http: HttpClient) {}

  getAll(): Observable<ApiResponse<DotNghienCuu[]>> {
    return this.http.get<ApiResponse<DotNghienCuu[]>>(this.apiUrl);
  }

  getActive(): Observable<ApiResponse<DotNghienCuu | null>> {
    return this.http.get<ApiResponse<DotNghienCuu | null>>(`${this.apiUrl}/hien-tai`);
  }

  getByMa(maDot: string): Observable<ApiResponse<DotNghienCuu>> {
    return this.http.get<ApiResponse<DotNghienCuu>>(`${this.apiUrl}/${maDot}`);
  }

  create(data: TaoDotNghienCuuRequest): Observable<ApiResponse<DotNghienCuu>> {
    return this.http.post<ApiResponse<DotNghienCuu>>(this.apiUrl, data);
  }

  update(maDot: string, data: TaoDotNghienCuuRequest): Observable<ApiResponse<DotNghienCuu>> {
    return this.http.put<ApiResponse<DotNghienCuu>>(`${this.apiUrl}/${maDot}`, data);
  }

  moDot(maDot: string): Observable<ApiResponse<DotNghienCuu>> {
    return this.http.post<ApiResponse<DotNghienCuu>>(`${this.apiUrl}/${maDot}/mo`, {});
  }

  dongDot(maDot: string): Observable<ApiResponse<DotNghienCuu>> {
    return this.http.post<ApiResponse<DotNghienCuu>>(`${this.apiUrl}/${maDot}/dong`, {});
  }

  delete(maDot: string): Observable<ApiResponse<void>> {
    return this.http.delete<ApiResponse<void>>(`${this.apiUrl}/${maDot}`);
  }
}
