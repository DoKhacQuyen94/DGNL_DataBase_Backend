-- F3. Phim bán chạy (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT m.title,
       COUNT(b.id) as so_lan_dat,
       SUM(b.quantity) as tong_ve
From movies m
         JOIN bookings b on m.id = b.customer_id
WHERE b.status = 'CONFIRMED'
  AND b.quantity >= 2
GROUP BY m.title
ORDER BY tong_ve DESC , title ASC ;
