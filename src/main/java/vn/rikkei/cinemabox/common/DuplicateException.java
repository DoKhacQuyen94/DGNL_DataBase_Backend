package vn.rikkei.cinemabox.common;

/**
 * Ngoại lệ khi tạo mới bị trùng dữ liệu duy nhất (ví dụ: trùng email khách hàng).
 * Kế thừa RuntimeException để GlobalExceptionHandler chuyển thành HTTP 409 CONFLICT.
 */
public class DuplicateException extends RuntimeException {

    public DuplicateException(String message) {
        super(message);
    }
}
