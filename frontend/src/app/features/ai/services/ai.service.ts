import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ApiResponse, SemanticSearchItem, TomTatChat } from '../../../shared/models/api.model';

@Injectable({
  providedIn: 'root'
})
export class AiService {
  private readonly baseUrl = `${environment.apiUrl}/ai`;

  constructor(private http: HttpClient) {}

  semanticSearch(query: string, loai: 'ALL' | 'DETAI' | 'TAILIEU' = 'ALL', topK = 10): Observable<ApiResponse<SemanticSearchItem[]>> {
    return this.http.post<ApiResponse<SemanticSearchItem[]>>(`${this.baseUrl}/semantic-search`, {
      query,
      loai,
      topK
    });
  }

  summarizeUnreadChat(maDeTai: string): Observable<ApiResponse<TomTatChat>> {
    return this.http.post<ApiResponse<TomTatChat>>(`${this.baseUrl}/tom-tat/${maDeTai}`, {});
  }
}
