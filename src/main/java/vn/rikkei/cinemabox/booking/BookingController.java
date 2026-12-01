package vn.rikkei.cinemabox.booking;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tầng Controller cho tài nguyên Vé (/api/bookings).
 * Chỉ chịu trách nhiệm định tuyến HTTP, kích hoạt @Valid và trả mã trạng thái HTTP đúng chuẩn REST.
 */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    /** GET /api/bookings/{id} -> 200 OK kèm BookingDetailResponse (7 trường), hoặc 404 NOT_FOUND. */
    @GetMapping("/{id}")
    public BookingDetailResponse getById(@PathVariable Long id) {
        return bookingService.getById(id);
    }

    /** POST /api/bookings -> 201 Created kèm BookingResponse (8 trường); lỗi trả 400 / 402 / 404 / 409. */
    @PostMapping
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody CreateBookingRequest req) {
        BookingResponse created = bookingService.create(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /** POST /api/bookings/{id}/cancel -> 200 OK kèm BookingResponse (status = CANCELLED), hoặc 404 / 409 INVALID_STATE. */
    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(@PathVariable Long id) {
        return bookingService.cancel(id);
    }
}
