package vn.rikkei.cinemabox.common;

/**
 * Ngoại lệ khi thực hiện thao tác không hợp lệ với trạng thái hiện tại
 * (ví dụ: huỷ vé đã CANCELLED thay vì CONFIRMED).
 * Được GlobalExceptionHandler chuyển thành HTTP 409 INVALID_STATE.
 */
public class InvalidStateException extends RuntimeException {

    public InvalidStateException(String message) {
        super(message);
    }
}
