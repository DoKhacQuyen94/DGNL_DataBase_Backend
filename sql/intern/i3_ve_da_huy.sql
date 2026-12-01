-- I3. Danh sách vé đã huỷ (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
-- [LUỒNG CHẠY SQL]: bookings -> JOIN customers (thông tin khách) -> JOIN showtimes (bảng cầu nối) -> JOIN movies (tên phim) -> WHERE CANCELLED -> ORDER BY
-- [LÝ THUYẾT]:
--   1. Bảng bookings không nối trực tiếp với movies mà phải đi qua showtimes (bookings.showtime_id -> showtimes.id -> showtimes.movie_id -> movies.id).
--   2. WHERE b.status = 'CANCELLED' chỉ lấy vé đã huỷ, bỏ vé CONFIRMED.
--   3. Alias "b.id AS booking_id" đặt đúng tên cột kết quả, ORDER BY b.created_at DESC đưa vé đặt gần nhất lên đầu.
SELECT b.id AS booking_id, c.full_name, c.email, m.title, b.created_at
FROM bookings b
JOIN customers c ON c.id = b.customer_id
JOIN showtimes s ON s.id = b.showtime_id
JOIN movies m ON m.id = s.movie_id
WHERE b.status = 'CANCELLED'
ORDER BY b.created_at DESC;
