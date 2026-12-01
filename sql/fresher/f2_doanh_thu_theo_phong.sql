-- F2. Doanh thu theo phòng chiếu (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT r.name,
       COALESCE(SUM(b.quantity), 0) AS so_ve,
       COALESCE(SUM(b.total_amount), 0) AS doanh_thu
FROM rooms r
         LEFT JOIN showtimes s ON s.movie_id = r.id
         LEFT JOIN bookings b ON b.showtime_id = s.id AND b.status = 'CONFIRMED'
GROUP BY r.id, r.name
ORDER BY doanh_thu DESC, r.name ASC;