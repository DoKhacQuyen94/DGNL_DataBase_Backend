-- F2. Doanh thu theo phòng chiếu (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
-- [LUỒNG CHẠY SQL]: FROM rooms -> LEFT JOIN showtimes -> LEFT JOIN bookings (lọc CONFIRMED ngay trong ON) -> GROUP BY phòng -> tính tổng & đếm -> ORDER BY
-- [LÝ THUYẾT QUAN TRỌNG KHI VẤN ĐÁP]:
--   1. Vì sao dùng LEFT JOIN: để giữ lại CẢ những phòng chưa có suất chiếu hoặc chưa bán vé nào.
--   2. Vì sao đặt "AND b.status = 'CONFIRMED'" trong ON chứ KHÔNG đặt ở WHERE:
--      Nếu đặt ở WHERE, những phòng có b.status IS NULL (chưa có vé) sẽ bị loại bỏ, biến LEFT JOIN thành INNER JOIN.
--   3. Vì sao dùng COUNT(DISTINCT s.id): một suất chiếu có thể có nhiều booking -> JOIN làm lặp dòng s.id -> cần DISTINCT để mỗi suất chỉ đếm 1 lần.
--   4. Vì sao dùng COALESCE(SUM(b.total_amount), 0): phòng chưa có vé CONFIRMED thì SUM ra NULL -> COALESCE đổi NULL thành 0.
SELECT r.name AS room_name,
       COUNT(DISTINCT s.id) AS so_suat,
       COALESCE(SUM(b.total_amount), 0) AS doanh_thu
FROM rooms r
LEFT JOIN showtimes s ON s.room_id = r.id
LEFT JOIN bookings b ON b.showtime_id = s.id AND b.status = 'CONFIRMED'
GROUP BY r.id, r.name
ORDER BY doanh_thu DESC, r.name ASC;
