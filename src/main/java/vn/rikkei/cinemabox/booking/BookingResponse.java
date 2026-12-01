package vn.rikkei.cinemabox.booking;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/**
 * DTO trả về cho POST /api/bookings (201) và POST /api/bookings/{id}/cancel (200) (Mục 4.3.1 & 4.3.4a).
 * Gồm đúng 8 trường theo đề: id, customerId, showtimeId, quantity, totalAmount, status, paymentRef, createdAt.
 */
public record BookingResponse(
        Long id,
        Long customerId,
        Long showtimeId,
        Integer quantity,
        Long totalAmount,
        String status,
        String paymentRef,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        LocalDateTime createdAt) {

    public static BookingResponse from(Booking b) {
        return new BookingResponse(
                b.getId(),
                b.getCustomer().getId(),
                b.getShowtime().getId(),
                b.getQuantity(),
                b.getTotalAmount(),
                b.getStatus(),
                b.getPaymentRef(),
                b.getCreatedAt()
        );
    }
}
