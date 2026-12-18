# Ma trận route Frontend (đối chiếu SRS / Use Case)

| Nhóm route | Guest | USER | ADMIN | Ghi chú |
|---|---:|---:|---:|---|
| `/`, `/search`, `/products/:productId` | Cho phép | Cho phép | Cho phép | SRS ma trận chức năng 3–5; G-01 cho guest |
| `/login`, `/register` | Cho phép | Có thể mở | Có thể mở | Form đăng ký chưa kết nối API |
| `/cart`, `/checkout` | Chặn | Cho phép | Chặn | UC09–UC10 |
| `/sell`, `/my-products` | Chặn | Cho phép | Chặn | UC06–UC08; USER có cả ngữ cảnh mua và bán |
| `/my-orders`, `/my-orders/purchases/:purchaseId`, `/my-orders/parts/:partId` | Chặn | Cho phép | Chặn | UC11 (xem đơn, tab mua/bán, chi tiết, lịch sử); chỉ dữ liệu của chính người dùng. Thao tác đổi trạng thái UC12–UC14 nằm ngoài phạm vi |
| `/chat` | Chặn | Cho phép | Chặn | UC15; chỉ hội thoại thuộc người dùng |
| `/notifications` | Chặn | Cho phép | Chặn | Thông báo in-app (G-10) |
| `/profile`, `/change-password` | Chặn | Cho phép | Chặn | UC23 / màn hình tài khoản |
| `/admin/dashboard`, `/admin/statistics` | Chặn | Chặn | Cho phép | UC22; thống kê tổng quan |
| `/admin/accounts` | Chặn | Chặn | Cho phép | UC18; khóa/mở khóa có lý do và nhật ký |
| `/admin/categories` | Chặn | Chặn | Cho phép | UC19; danh mục đang có sản phẩm chỉ vô hiệu hóa (BR-10) |
| `/admin/products`, `/admin/reports` | Chặn | Chặn | Cho phép | UC17–UC21; kiểm duyệt và xử lý báo cáo |
| `/admin/reports/:reportId/orders/:orderId` | Chặn | Chặn | Cho phép có điều kiện | UC11 / UC21; chỉ mở từ ngữ cảnh báo cáo, chỉ đọc; cần Backend ghi nhật ký |

## Diễn giải role
- `USER` là một tài khoản người dùng duy nhất có thể mua và bán tùy theo ngữ cảnh nghiệp vụ (SRS mục 2.3; Use Case giả định G-02).
- `ADMIN` là role quản trị độc lập.
- `ProtectedRoute` bảo vệ khu vực cần đăng nhập và hỗ trợ `allowedRoles`.
- `AdminRoute` chỉ cho phép role `ADMIN` vào `/admin/*`.

## Quyền API đơn hàng (backend)
| Endpoint | Chưa đăng nhập | Người dùng |
|---|---:|---|
| `POST /api/orders/purchases` | 401 | Người mua; sản phẩm của chính mình bị 409 `OWN_PRODUCT` |
| `GET /api/orders/purchases`, `GET /api/orders/purchases/{id}` | 401 | Chỉ đơn có `buyer_id` là người dùng; không có quyền hoặc không tồn tại đều 404 `ORDER_NOT_FOUND` |
| `GET /api/orders/seller-parts` | 401 | Chỉ phần đơn có `seller_id` là người dùng, chỉ hiển thị sản phẩm của phần đó |
| `GET /api/orders/parts/{id}`, `.../history` | 401 | Người mua của purchase chứa phần đơn hoặc người bán của phần đơn; người khác nhận 404 giống id không tồn tại |

## Giới hạn bảo mật
Đây là route guard phía trình duyệt kết hợp mock session trong `sessionStorage`. Người dùng có thể chỉnh sửa dữ liệu lưu trong trình duyệt. Backend hiện chưa cấp JWT/role và chưa có Spring Security authorization; do đó không được dùng cơ chế này để bảo vệ API hoặc dữ liệu thật. Khi triển khai Backend Auth, cần xác thực role ở Backend và thay `mockAuthService` bằng adapter gọi API.
