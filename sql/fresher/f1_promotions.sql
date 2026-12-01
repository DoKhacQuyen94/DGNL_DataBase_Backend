-- F1. Lệnh CREATE TABLE promotions (xem đề). Chỉ tạo bảng promotions, không sửa bảng có sẵn.
CREATE TABLE promotions(
    id BEGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(20) NOT NULL UNIQUE,
    discount_percent NOT NULL Min(1) Max(50),
    movie_id,
    valid_from DATE NOT NULL,
    valid_to NOT NULL DATE,
    created_at NOT NULL TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
);