# Marketplace-SE347 – phiên bản căn chỉnh giao diện Figma

## Phạm vi cập nhật
Bản này được tạo từ source Marketplace-SE347 mà nhóm đã gửi, giữ lại nghiệp vụ/API hiện có và cập nhật lớp giao diện theo các ảnh Figma:
- UC05: chi tiết sản phẩm (gallery, breadcrumb, thông tin sản phẩm/người bán, CTA).
- UC06: đăng bán sản phẩm (bố cục hai khu vực thông tin và ảnh).
- UC07: dùng chung hệ thống form với UC06.
- UC08: bảng sản phẩm của tôi, trạng thái và thao tác.
- UC20: trang Admin kiểm duyệt sản phẩm, tìm kiếm/lọc, bảng và hộp thoại nhập lý do.
- Header, footer, sidebar Admin, màu sắc, khoảng cách, card và responsive.

## Cách sử dụng
1. Sao lưu project hiện tại.
2. Giải nén gói này.
3. Mở thư mục `frontend`, chạy `npm install` nếu máy chưa cài dependencies.
4. Chạy `npm run dev`.
5. Backend chạy theo cấu hình hiện tại của nhóm.

## UC20 – API bổ sung
- `GET /api/admin/products?status=&keyword=`
- `POST /api/admin/products/{id}/hide` với body `{"reason":"..."}`
- `POST /api/admin/products/{id}/remove` với body `{"reason":"..."}`

API sử dụng bảng `products`, `users`, `categories`, `product_images` và các cột `hidden_by`, `violation_reason` đã có trong schema gốc.

## Lưu ý
- Giao diện được căn chỉnh dựa trên ảnh Figma PNG mà nhóm cung cấp; đây là bản triển khai gần sát thiết kế, không phải file Figma có thể chỉnh sửa.
- Không thay đổi schema database.
- Chưa thể xác nhận build/runtime trên máy của nhóm từ môi trường này. Nếu project có thay đổi sau thời điểm upload, cần đối chiếu trước khi ghi đè.
