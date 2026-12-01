package vn.rikkei.cinemabox.booking;


import vn.rikkei.cinemabox.customer.Customer;

import java.time.LocalDateTime;

public record BookingResponse(
        Long id,
        String customerName,
        String movieTitle,
        LocalDateTime startTime,
        int quantity,
        Long totalAmount,
        String status) {

    public static BookingResponse from(Booking b) {
        return new BookingResponse(
                b.getId(),
                b.getCustomer().getFullName(),
                b.getShowtime().getMovie().getTitle(),
                b.getShowtime().getStartTime(),
                b.getQuantity(),
                b.getTotalAmount(),
                b.getStatus()
        );
    }
}