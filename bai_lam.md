# Bài làm CinemaBox – Database + Backend

Họ tên: Đỗ Khắc Quyền
Mã sinh viên: PTIT-HN-208 (101016)
Lớp: K24-CNTT4

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x] I1  - [x] I2  - [x] I3  - [x] Endpoint GET /api/bookings/{id}
- [x] F1  - [x] F2  - [x] F3  - [x] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có): Đã rà soát và hoàn thiện toàn bộ SQL, API khách hàng, API đặt vé và huỷ vé ở Pha 2.

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

- Dùng khoá bi quan cấp dòng (`@Lock(LockModeType.PESSIMISTIC_WRITE)` sinh câu lệnh `SELECT ... FOR UPDATE`) trong `ShowtimeRepository.findByIdForUpdate` cho từng `showtime_id` bên trong `@Transactional` của `BookingService.create`.
- Lý do: chỉ khoá đúng dòng suất chiếu đang đặt nên hai suất chiếu khác nhau vẫn xử lý song song bình thường; các request cùng suất chiếu được tuần tự hoá gọn gàng nên không bán vượt ghế và cũng không từ chối nhầm bằng `409 NOT_ENOUGH_SEATS` khi một request trước đó bị thanh toán từ chối (vì request sau chờ đến khi giao dịch trước rollback xong mới đọc số ghế thật). Ngoài ra đã thêm ràng buộc `CHECK (available_seats >= 0)` trong `schema.sql` làm lớp bảo vệ cuối ở mức cơ sở dữ liệu.
- Với API huỷ vé `POST /api/bookings/{id}/cancel`, dùng `findByIdForUpdate` trên bảng `bookings` để chặn huỷ trùng đồng thời, kết hợp `UPDATE showtimes SET available_seats = available_seats + :delta` nguyên tử để cộng trả ghế an toàn.
- Kiểm chứng bằng 2 test đa luồng (`CountDownLatch` + `ExecutorService`) trong `BookingApiTest`.

### Cách bạn hoàn tác khi thanh toán lỗi

- `BookingService.create` được đánh dấu `@Transactional`. Sau khi trừ `available_seats` và gọi `showtimeRepository.saveAndFlush(showtime)`, hệ thống gọi `paymentGateway.charge(customerId, totalAmount)`.
- Khi cổng thanh toán từ chối, `PaymentFailedException` (một `RuntimeException`) được ném ra; Spring tự động rollback toàn bộ transaction (hoàn tác số ghế đã trừ và không lưu bản ghi `Booking` nào), đồng thời `GlobalExceptionHandler` bắt exception và trả về HTTP `402 PAYMENT_FAILED` đúng định dạng `ApiError`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

1. `BookingApiTest`:
   - `xemChiTietVe_dung7Truong_vaKhongTonTaiTra404`: kiểm tra `GET /api/bookings/{id}` trả 200 đủ 7 trường đúng định dạng `startTime` và 404 khi không tồn tại.
   - `datVeHopLe_standardVaGoldGiam15PhanTram`: kiểm tra `POST /api/bookings` trả 201, trừ ghế và tính giảm 15% (làm tròn xuống) cho hạng `GOLD`.
   - `datVeSaiDuLieu_khongTonTai_hoacKhongDuGhe`: kiểm tra 400 `VALIDATION_FAILED`, 404 `NOT_FOUND`, 409 `NOT_ENOUGH_SEATS` và không đổi dữ liệu.
   - `thanhToanBiTuChoi_tra402VaHoanTacDuLieu`: kiểm tra đặt vé > 1.000.000đ trả 402 `PAYMENT_FAILED`, ghế giữ nguyên và không có vé nào được lưu.
   - `huyVeConfirmed_traLaiGhe_vaHuyLanHaiTra409InvalidState`: kiểm tra `POST /api/bookings/{id}/cancel` trả 200, hoàn ghế, huỷ lại trả 409 `INVALID_STATE`, vé không tồn tại trả 404.
   - `rangBuocCSDL_chanSoGheAm`: kiểm tra DB tự chặn `available_seats < 0`.
   - `datVeDongThoiNhieuLuong_khongBanVuotGheVaKhongTuChoiNham`: 15 luồng đặt 8 ghế cùng lúc → đúng 8 mã 201, 7 mã 409, ghế còn 0.
   - `datVeDongThoiHaiSuatChieu_khongSuatNaoBanVuotGhe`: nhiều luồng đặt đồng thời vào 2 suất chiếu khác nhau → cả 2 suất chạy độc lập, không bán vượt ghế.
   - `datVeDongThoiLanThanhToanLoi_duLieuVaMaTraVeVanDung`: trộn luồng hợp lệ và luồng vượt hạn mức thanh toán cùng lúc → dữ liệu và mã HTTP đều chính xác.
2. `CustomerApiTest`:
   - Kiểm tra đầy đủ `POST /api/customers`, `GET /api/customers/{id}`, phân trang `GET /api/customers`, validate 400 `VALIDATION_FAILED`, trùng email 409 `CONFLICT`, JSON hỏng & tham số `page`/`size` sai trả 400 `BAD_REQUEST`.
3. `SqlQueriesTest`:
   - Chạy và kiểm chứng trực tiếp cả 6 tệp SQL (`i1`, `i2`, `i3`, `f1`, `f2`, `f3`) trên H2 chế độ MySQL, gồm cả các trường hợp biên và ràng buộc của bảng `promotions`.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Rà soát toàn bộ dự án theo yêu cầu Đề 02 và chỉ ra các lỗi SQL/Backend | Chỉ ra lỗi ưu tiên `OR`/`AND` ở I1, thiếu lọc ghế ở I2, thiếu `WHERE CANCELLED` ở I3, lỗi cú pháp DDL ở F1, sai khóa ngoại JOIN ở F2/F3, thiếu `@Transactional` gây `LazyInitializationException` ở `BookingService` | Giữ và sửa lại toàn bộ, sau đó viết `SqlQueriesTest` chạy trực tiếp 6 file SQL trên H2 để kiểm chứng kết quả và tên cột |
| 2 | Thiết kế API khách hàng, xử lý lỗi tập trung và đặt vé an toàn đồng thời | Gợi ý dùng `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) trong `@Transactional` cho `POST /api/bookings`, cộng ghế nguyên tử khi huỷ vé và thêm `CHECK (available_seats >= 0)` vào `schema.sql` | Giữ giải pháp `PESSIMISTIC_WRITE` thay vì tách transaction trừ ghế trước để tránh từ chối nhầm `409` khi có request lỗi thanh toán chạy song song; kiểm chứng bằng `BookingApiTest` với 2 bài test đa luồng |
| 3 | Sinh bộ JUnit 5 test cho toàn bộ các tình huống khó (rollback, concurrency, SQL) | Gợi ý các test case với `MockMvc`, `ExecutorService`, `CountDownLatch`, `JdbcTemplate` | Giữ và chạy `./gradlew test` + `./gradlew bootJar` xác nhận toàn bộ test đều xanh |
