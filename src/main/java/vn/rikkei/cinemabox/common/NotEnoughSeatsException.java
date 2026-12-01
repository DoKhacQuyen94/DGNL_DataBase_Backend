package vn.rikkei.cinemabox.common;

/**
 * Ngoại lệ khi suất chiếu không còn đủ ghế trống (availableSeats < quantity).
 * Được GlobalExceptionHandler chuyển thành HTTP 409 NOT_ENOUGH_SEATS.
 */
public class NotEnoughSeatsException extends RuntimeException {

    public NotEnoughSeatsException(String message) {
        super(message);
    }
}
