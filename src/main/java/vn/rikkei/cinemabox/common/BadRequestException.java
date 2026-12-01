package vn.rikkei.cinemabox.common;

/**
 * Ngoại lệ nghiệp vụ cho dữ liệu tham số đầu vào không hợp lệ (ví dụ: page < 0, size ngoài 1..20).
 * Kế thừa RuntimeException (unchecked exception) nên không cần khai báo throws,
 * đồng thời Spring @Transactional tự động rollback khi gặp RuntimeException.
 * Được GlobalExceptionHandler bắt và chuyển thành HTTP 400 BAD_REQUEST.
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
