package vn.rikkei.cinemabox.booking;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/**
 * DTO trả về cho GET /api/bookings/{id} (Mục 4.1.4 - tầng Intern), gồm đúng 7 trường theo đề.
 *
 * [LÝ THUYẾT QUAN TRỌNG VỀ LAZY LOADING]:
 * - Trong Entity Booking, quan hệ customer và showtime là FetchType.LAZY; trong Showtime, movie cũng là LAZY.
 * - Vì application.properties đặt spring.jpa.open-in-view=false, Hibernate Session đóng ngay khi rời Service.
 * - Do đó hàm from(Booking b) BẮT BUỘC phải được gọi bên trong BookingService có @Transactional,
 *   nếu gọi ở Controller sẽ nổ LazyInitializationException (HTTP 500).
 */
public record BookingDetailResponse(
        Long id,
        String customerName,
        String movieTitle,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        LocalDateTime startTime,
        Integer quantity,
        Long totalAmount,
        String status) {

    public static BookingDetailResponse from(Booking b) {
        return new BookingDetailResponse(
                b.getId(),
                b.getCustomer().getFullName(),          // Truy cập quan hệ LAZY: booking -> customer
                b.getShowtime().getMovie().getTitle(),  // Truy cập quan hệ LAZY 2 cấp: booking -> showtime -> movie
                b.getShowtime().getStartTime(),
                b.getQuantity(),
                b.getTotalAmount(),
                b.getStatus()
        );
    }
}
