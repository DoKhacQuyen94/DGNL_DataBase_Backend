-- I1. Phim chính kịch, hài dài từ 100 phút (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
Select title, genre, duration_min
FROM movies
WHERE genre = 'DRAMA'
   Or genre = 'COMEDY'
    AND duration_min>= 100
Order by duration_min DESC ,title ASC;