package vn.rikkei.cinemabox.booking;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * DTO nhận body JSON cho POST /api/bookings (Mục 4.3.1).
 * [LÝ THUYẾT]: Dùng kiểu wrapper (Long, Integer) thay vì kiểu nguyên thủy (long, int)
 * để @NotNull phát hiện được khi client không gửi trường đó (nếu dùng int, giá trị thiếu tự thành 0).
 */
public record CreateBookingRequest(
        @NotNull(message = "customerId không được để trống")
        Long customerId,

        @NotNull(message = "showtimeId không được để trống")
        Long showtimeId,

        @NotNull(message = "quantity không được để trống")
        @Min(value = 1, message = "Số lượng vé phải từ 1 đến 8")
        @Max(value = 8, message = "Số lượng vé phải từ 1 đến 8")
        Integer quantity) {
}
