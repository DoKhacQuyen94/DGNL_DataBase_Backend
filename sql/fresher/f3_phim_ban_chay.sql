-- F3. Phim bán chạy (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
-- [LUỒNG CHẠY SQL]: movies -> JOIN showtimes -> JOIN bookings -> WHERE (lọc vé CONFIRMED trước khi gom) -> GROUP BY phim -> HAVING (lọc nhóm >= 2 lượt) -> ORDER BY
-- [LÝ THUYẾT WHERE vs HAVING]:
--   - WHERE lọc từng dòng dữ liệu TRƯỚC khi GROUP BY (dùng để lọc b.status = 'CONFIRMED').
--   - HAVING lọc trên kết quả tổng hợp SAU khi GROUP BY (dùng để lọc COUNT(b.id) >= 2 lượt đặt).
--   - COUNT(b.id) đếm số lượt đặt vé (mỗi dòng booking là 1 lượt), SUM(b.quantity) tính tổng số vé bán ra.
--   - GROUP BY m.id, m.title an toàn khi có hai phim trùng tên nhưng khác id.
SELECT m.title,
       COUNT(b.id) AS so_luot_dat,
       SUM(b.quantity) AS tong_ve
FROM movies m
JOIN showtimes s ON s.movie_id = m.id
JOIN bookings b ON b.showtime_id = s.id
WHERE b.status = 'CONFIRMED'
GROUP BY m.id, m.title
HAVING COUNT(b.id) >= 2
ORDER BY tong_ve DESC, m.title ASC;
