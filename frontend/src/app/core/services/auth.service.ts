import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ApiResponse, AuthResponse, LoginRequest, RegisterRequest } from '../../shared/models/api.model';

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private readonly baseUrl = `${environment.apiUrl}/auth`;
  private readonly TOKEN_KEY = 'token';
  private readonly USER_KEY = 'qnu_user';

  constructor(private http: HttpClient) {}

  login(req: LoginRequest): Observable<ApiResponse<AuthResponse>> {
    return this.http.post<ApiResponse<AuthResponse>>(`${this.baseUrl}/login`, req).pipe(
      tap(res => {
        const jwt = res.data?.accessToken || res.data?.token;
        if (res.success && res.data && jwt) {
          localStorage.setItem(this.TOKEN_KEY, jwt);
          localStorage.setItem(this.USER_KEY, JSON.stringify({ ...res.data, accessToken: jwt }));
        }
      })
    );
  }

  register(req: RegisterRequest): Observable<ApiResponse<AuthResponse>> {
    return this.http.post<ApiResponse<AuthResponse>>(`${this.baseUrl}/register`, req).pipe(
      tap(res => {
        const jwt = res.data?.accessToken || res.data?.token;
        if (res.success && res.data && jwt) {
          localStorage.setItem(this.TOKEN_KEY, jwt);
          localStorage.setItem(this.USER_KEY, JSON.stringify({ ...res.data, accessToken: jwt }));
        }
      })
    );
  }

  doiMatKhau(tenDangNhap: string, matKhauCu: string, matKhauMoi: string): Observable<ApiResponse<void>> {
    return this.http.post<ApiResponse<void>>(`${this.baseUrl}/doi-mat-khau`, {
      tenDangNhap,
      matKhauCu,
      matKhauMoi
    });
  }

  quenMatKhau(tenDangNhapHoacEmail: string): Observable<ApiResponse<any>> {
    return this.http.post<ApiResponse<any>>(`${this.baseUrl}/quen-mat-khau`, {
      email: tenDangNhapHoacEmail,
      tenDangNhap: tenDangNhapHoacEmail
    });
  }

  datLaiMatKhau(emailOrUser: string, otp: string, matKhauMoi: string): Observable<ApiResponse<void>> {
    return this.http.post<ApiResponse<void>>(`${this.baseUrl}/dat-lai-mat-khau`, {
      email: emailOrUser,
      otp,
      matKhauMoi
    });
  }

  logout(): void {
    localStorage.removeItem(this.TOKEN_KEY);
    localStorage.removeItem(this.USER_KEY);
  }

  getToken(): string | null {
    const t = localStorage.getItem(this.TOKEN_KEY);
    if (!t || t === 'undefined' || t === 'null') {
      if (t) {
        localStorage.removeItem(this.TOKEN_KEY);
        localStorage.removeItem(this.USER_KEY);
      }
      return null;
    }
    return t;
  }

  isLoggedIn(): boolean {
    return !!this.getToken();
  }

  getCurrentUser(): AuthResponse | null {
    const raw = localStorage.getItem(this.USER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as AuthResponse;
    } catch {
      return null;
    }
  }

  getRole(): string {
    return this.getCurrentUser()?.vaiTro || '';
  }

  hasAnyRole(...roles: string[]): boolean {
    if (!this.isLoggedIn()) return false;
    return roles.includes(this.getRole());
  }

  isAdminOrManager(): boolean {
    return this.hasAnyRole('ADMIN', 'QUAN_LY');
  }

  isStaff(): boolean {
    return this.hasAnyRole('ADMIN', 'QUAN_LY', 'GIANG_VIEN');
  }
}
