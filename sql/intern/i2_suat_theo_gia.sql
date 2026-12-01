-- I2. Suất chiếu giá từ 90.000 đến 110.000 còn ghế (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
-- [LUỒNG CHẠY SQL]: FROM showtimes -> JOIN movies (lấy tên phim) -> JOIN rooms (lấy tên phòng) -> WHERE -> SELECT -> ORDER BY
-- [LÝ THUYẾT]:
--   1. INNER JOIN (viết tắt JOIN) chỉ giữ các dòng khớp khóa ngoại ở cả hai bảng (showtimes.movie_id = movies.id, showtimes.room_id = rooms.id).
--   2. BETWEEN 90000 AND 110000 tương đương price >= 90000 AND price <= 110000 (tính cả 2 biên).
--   3. available_seats >= 1 loại các suất đã hết ghế (available_seats = 0).
--   4. Alias "r.name AS room_name" đổi tên cột kết quả đúng theo yêu cầu đề bài.
SELECT m.title, r.name AS room_name, s.start_time, s.price
FROM showtimes s
JOIN movies m ON m.id = s.movie_id
JOIN rooms r ON r.id = s.room_id
WHERE s.price BETWEEN 90000 AND 110000
  AND s.available_seats >= 1
ORDER BY s.price DESC, s.start_time ASC;
