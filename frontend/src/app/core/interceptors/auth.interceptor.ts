import { HttpInterceptorFn, HttpErrorResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';

function toFriendlyErrorMessage(error: HttpErrorResponse): string {
  const rawMsg = typeof error.error === 'string'
    ? error.error
    : (error.error?.message ? String(error.error.message) : '');
  const trimmed = rawMsg.trim();
  const lower = trimmed.toLowerCase();

  if (error.status === 0) {
    return 'Không thể kết nối tới máy chủ. Vui lòng kiểm tra kết nối mạng hoặc thử lại sau.';
  }
  if (lower.includes('no static resource') || lower.includes('no handler found')) {
    return 'Không tìm thấy đường dẫn chức năng hoặc mã đối tượng không hợp lệ. Vui lòng tải lại trang.';
  }
  if (lower.includes('request method') && lower.includes('not supported')) {
    return 'Thao tác gửi yêu cầu không hợp lệ (sai phương thức hoặc thiếu mã đối tượng). Vui lòng tải lại trang.';
  }
  if (lower.includes('json parse error') || lower.includes('cannot deserialize')) {
    return 'Dữ liệu gửi lên không đúng định dạng. Vui lòng kiểm tra lại các trường đã nhập.';
  }
  if (lower.includes('maximum upload size')) {
    return 'Dung lượng tệp tải lên vượt quá giới hạn cho phép. Vui lòng chọn tệp nhỏ hơn.';
  }
  if (lower.includes('could not execute statement') || lower.includes('sql') || lower.includes('nullpointerexception')) {
    return 'Hệ thống đang gặp sự cố xử lý dữ liệu. Vui lòng thử lại sau.';
  }
  if (trimmed && !trimmed.startsWith('<!DOCTYPE') && !trimmed.startsWith('<html')) {
    return trimmed;
  }

  switch (error.status) {
    case 400:
      return 'Thông tin yêu cầu không hợp lệ. Vui lòng kiểm tra lại.';
    case 401:
      return 'Phiên đăng nhập đã hết hạn hoặc không hợp lệ. Vui lòng đăng nhập lại.';
    case 403:
      return 'Bạn không có quyền thực hiện thao tác này.';
    case 404:
      return 'Không tìm thấy dữ liệu hoặc chức năng yêu cầu.';
    case 405:
      return 'Thao tác không được hỗ trợ tại đường dẫn này.';
    case 409:
      return 'Dữ liệu vừa bị thay đổi bởi thao tác khác. Vui lòng tải lại trang.';
    case 413:
      return 'Dung lượng tệp tải lên vượt quá giới hạn cho phép.';
    case 502:
    case 503:
    case 504:
      return 'Dịch vụ xử lý tạm thời chưa phản hồi. Vui lòng thử lại sau ít giây.';
    default:
      return 'Hệ thống đang gặp sự cố khi xử lý thao tác này. Vui lòng thử lại sau.';
  }
}

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const router = inject(Router);
  const rawToken = localStorage.getItem('token');
  const token = rawToken && rawToken !== 'undefined' && rawToken !== 'null' ? rawToken : null;

  let authReq = req;
  if (token) {
    authReq = req.clone({
      setHeaders: {
        Authorization: `Bearer ${token}`
      }
    });
  }

  return next(authReq).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) {
        const hadToken = !!localStorage.getItem('token');
        localStorage.removeItem('token');
        localStorage.removeItem('qnu_user');
        if (hadToken && !router.url.startsWith('/auth/login') && !router.url.startsWith('/login')) {
          router.navigate(['/auth/login']);
        }
      }

      const friendlyMessage = toFriendlyErrorMessage(error);
      const wrappedBody = (error.error && typeof error.error === 'object')
        ? { ...error.error, message: friendlyMessage }
        : { success: false, message: friendlyMessage, data: null };

      const normalizedError = new HttpErrorResponse({
        error: wrappedBody,
        headers: error.headers,
        status: error.status,
        statusText: error.statusText,
        url: error.url || undefined
      });

      return throwError(() => normalizedError);
    })
  );
};
