-- I1. Phim chính kịch, hài dài từ 100 phút (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
-- [LUỒNG CHẠY SQL]: FROM movies -> WHERE (lọc từng dòng) -> SELECT (chọn 3 cột) -> ORDER BY (sắp xếp)
-- [LÝ THUYẾT]: Dùng IN ('DRAMA', 'COMEDY') thay cho OR để tránh bẫy độ ưu tiên toán tử (AND luôn ưu tiên hơn OR).
--              Nếu viết "genre = 'DRAMA' OR genre = 'COMEDY' AND duration_min >= 100" không có ngoặc sẽ lọt phim DRAMA < 100 phút.
--              Dấu >= 100 bao gồm cả biên đúng bằng 100 phút.
SELECT title, genre, duration_min
FROM movies
WHERE genre IN ('DRAMA', 'COMEDY')
  AND duration_min >= 100
ORDER BY duration_min DESC, title ASC;
