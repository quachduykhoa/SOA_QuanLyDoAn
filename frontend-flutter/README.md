# QNU NCKH — Flutter Web Frontend (MVVM)

Ứng dụng giao diện Web cho Hệ thống Quản lý Đề tài NCKH Trường Đại học Quy Nhơn.

## Chạy bằng Docker

Từ thư mục gốc của dự án, chạy `docker compose up -d --build` lần đầu rồi mở [http://localhost:4202](http://localhost:4202). Docker tự build Flutter Web và backend. Khi Docker Desktop khởi động lại, các container của dự án sẽ tự khởi động theo.

Khi chỉ thay đổi frontend, chạy `docker compose up -d --build --no-deps frontend-flutter` nếu backend đang hoạt động. Có thể đặt `LOCAL_FE_PORT` trong file `.env` ở thư mục gốc để đổi cổng.

## Phát triển trực tiếp bằng Flutter SDK

Khi cần hot reload, chạy ở cổng khác với Docker. Flutter kết nối trực tiếp với Gateway tại `http://localhost:5001/api/v1`.

```bash
flutter pub get
flutter analyze
flutter test
flutter run -d chrome --web-port 4203
```
