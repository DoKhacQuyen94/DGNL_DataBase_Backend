-- F1. Lệnh CREATE TABLE promotions (xem đề). Chỉ tạo bảng promotions, không sửa bảng có sẵn.
-- [LÝ THUYẾT DDL & RÀNG BUỘC TOÀN VẸN]:
--   - PRIMARY KEY + AUTO_INCREMENT: khóa chính duy nhất, không NULL, tự tăng từ 1.
--   - VARCHAR(20) NOT NULL + UNIQUE: bắt buộc nhập, tối đa 20 ký tự, không trùng mã giữa các dòng.
--   - movie_id BIGINT (không ghi NOT NULL): cho phép NULL (áp dụng mọi phim), nhưng nếu có giá trị thì FOREIGN KEY ép phải tồn tại trong movies(id).
--   - CHECK (discount_percent BETWEEN 1 AND 50): CSDL tự từ chối mức giảm <= 0 hoặc > 50.
--   - CHECK (valid_to >= valid_from): ràng buộc mức bảng so sánh 2 cột (cho phép ngày kết thúc bằng ngày bắt đầu).
--   - DEFAULT CURRENT_TIMESTAMP: khi INSERT không truyền created_at, CSDL tự gán thời điểm hiện tại.
CREATE TABLE promotions (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    code             VARCHAR(20) NOT NULL,
    discount_percent INT         NOT NULL,
    movie_id         BIGINT,
    valid_from       DATE        NOT NULL,
    valid_to         DATE        NOT NULL,
    created_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_promotions_code UNIQUE (code),
    CONSTRAINT fk_promotions_movie FOREIGN KEY (movie_id) REFERENCES movies (id),
    CONSTRAINT ck_promotions_discount CHECK (discount_percent BETWEEN 1 AND 50),
    CONSTRAINT ck_promotions_valid_dates CHECK (valid_to >= valid_from)
);
