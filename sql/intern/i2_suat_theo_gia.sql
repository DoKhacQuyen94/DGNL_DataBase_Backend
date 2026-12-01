-- I2. Suất chiếu giá từ 90.000 đến 110.000 còn ghế (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
SELECT m.title, r.name,s.start_time,s.price
FROM showtimes s
         JOIN movies m ON m.id = s.movie_id
         JOIN rooms r ON r.id = s.room_id
WHERE s.price >=90000
  AND s.price <=110000
Order by s.price DESC ,s.start_time ASC;