package vn.rikkei.cinemabox.booking;

import org.springframework.stereotype.Service;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;


@Service
public class BookingService {
    public final BookingRepository bookingRepository;
    public BookingService(BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }
    public BookingResponse getBooking(long bookingId) {
        Booking b= bookingRepository.findById(bookingId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé có id=" + bookingId));
        return BookingResponse.from(b);
    }

}
