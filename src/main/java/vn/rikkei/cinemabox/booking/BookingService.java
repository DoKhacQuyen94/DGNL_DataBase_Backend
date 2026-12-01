package vn.rikkei.cinemabox.booking;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.InvalidStateException;
import vn.rikkei.cinemabox.common.NotEnoughSeatsException;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;
import vn.rikkei.cinemabox.customer.Customer;
import vn.rikkei.cinemabox.customer.CustomerRepository;
import vn.rikkei.cinemabox.payment.PaymentGateway;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

/**
 * Tầng Service xử lý toàn bộ nghiệp vụ Đặt vé, Xem vé và Huỷ vé.
 *
 * [LÝ THUYẾT @Transactional]:
 * - Đặt @Transactional(readOnly = true) ở cấp class giúp các hàm đọc (như getById) giữ Hibernate Session mở
 *   để đọc các quan hệ LAZY (Customer, Showtime, Movie) mà không bị LazyInitializationException.
 * - Các hàm ghi (create, cancel) ghi đè bằng @Transactional (readOnly = false mặc định) để đảm bảo ACID:
 *   nếu bất kỳ RuntimeException nào bị ném ra (ví dụ PaymentFailedException), Spring tự động ROLLBACK toàn bộ thay đổi DB.
 */
@Service
@Transactional(readOnly = true)
public class BookingService {

    private final BookingRepository bookingRepository;
    private final CustomerRepository customerRepository;
    private final ShowtimeRepository showtimeRepository;
    private final PaymentGateway paymentGateway;

    /** Constructor Injection (chuẩn Spring): mọi dependency đều final, dễ viết unit/integration test. */
    public BookingService(
            BookingRepository bookingRepository,
            CustomerRepository customerRepository,
            ShowtimeRepository showtimeRepository,
            PaymentGateway paymentGateway) {
        this.bookingRepository = bookingRepository;
        this.customerRepository = customerRepository;
        this.showtimeRepository = showtimeRepository;
        this.paymentGateway = paymentGateway;
    }

    /**
     * [LUỒNG XEM CHI TIẾT VÉ - GET /api/bookings/{id}]:
     * 1. Mở read-only transaction (giữ Session mở vì open-in-view=false).
     * 2. Tìm booking theo id -> không có ném ResourceNotFoundException (404 NOT_FOUND).
     * 3. Chuyển sang BookingDetailResponse ngay trong transaction để load LAZY customer/showtime/movie an toàn.
     */
    public BookingDetailResponse getById(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + bookingId));
        return BookingDetailResponse.from(booking);
    }

    /**
     * [LUỒNG ĐẶT VÉ AN TOÀN ĐỒNG THỜI - POST /api/bookings]:
     * Bước 1 (Validate input): Controller đã kiểm tra @Valid (@NotNull, quantity 1..8 -> sai trả 400 VALIDATION_FAILED).
     * Bước 2 (Kiểm tra khách hàng): Đọc customer trước khi khoá suất chiếu -> không có trả 404 ngay, tránh giữ khoá vô ích.
     * Bước 3 (Khoá bi quan suất chiếu): Gọi findByIdForUpdate (SELECT ... FOR UPDATE) để khoá độc quyền dòng showtime.
     *        -> Mọi luồng khác đặt CÙNG suất chiếu sẽ chờ tại đây cho tới khi giao dịch này commit hoặc rollback.
     *        -> Luồng đặt KHÁC suất chiếu vẫn chạy song song bình thường.
     * Bước 4 (Kiểm tra đủ ghế): Nếu availableSeats < quantity -> ném NotEnoughSeatsException (409 NOT_ENOUGH_SEATS), không sửa DB.
     * Bước 5 (Tính tiền chính xác bằng số nguyên):
     *        baseAmount = price * quantity.
     *        Nếu khách hạng GOLD -> giảm 15%, tính bằng (baseAmount * 85L) / 100L.
     *        [VÌ SAO KHÔNG DÙNG double * 0.85]: số thực dấu phẩy động có sai số biểu diễn nhị phân (IEEE 754);
     *        chia số nguyên dương trong Java luôn làm tròn xuống (floor) chính xác tuyệt đối tới từng đồng.
     * Bước 6 (Trừ ghế tạm trong transaction): giảm availableSeats và saveAndFlush() xuống DB (cũng kích hoạt CHECK >= 0).
     * Bước 7 (Gọi cổng thanh toán): paymentGateway.charge(customerId, totalAmount).
     *        - Nếu THẤT BẠI (amount > 1.000.000đ): FakePaymentGateway ném PaymentFailedException (RuntimeException).
     *          Spring @Transactional TỰ ĐỘNG ROLLBACK lệnh trừ ghế ở Bước 6, nhả khoá dòng showtime,
     *          và GlobalExceptionHandler trả 402 PAYMENT_FAILED.
     *          -> Luồng kế tiếp đang chờ khoá sẽ đọc được số ghế gốc nguyên vẹn (không bị từ chối nhầm 409!).
     *        - Nếu THÀNH CÔNG: nhận mã giao dịch paymentRef.
     * Bước 8 (Lưu vé CONFIRMED): lưu booking với status="CONFIRMED", paymentRef, @PrePersist tự gán createdAt,
     *        commit transaction, nhả khoá và trả 201 Created kèm BookingResponse.
     */
    @Transactional
    public BookingResponse create(CreateBookingRequest req) {
        Customer customer = customerRepository.findById(req.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + req.customerId()));

        Showtime showtime = showtimeRepository.findByIdForUpdate(req.showtimeId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy suất chiếu id=" + req.showtimeId()));

        if (showtime.getAvailableSeats() < req.quantity()) {
            throw new NotEnoughSeatsException(
                    "Suất chiếu id=" + req.showtimeId() + " không đủ ghế (còn " + showtime.getAvailableSeats() + " ghế)");
        }

        long baseAmount = showtime.getPrice() * req.quantity();
        long totalAmount = "GOLD".equals(customer.getMemberLevel())
                ? (baseAmount * 85L) / 100L
                : baseAmount;

        // Trừ ghế trong transaction đang giữ khoá ghi; nếu thanh toán ném PaymentFailedException sẽ tự động rollback.
        showtime.setAvailableSeats(showtime.getAvailableSeats() - req.quantity());
        showtimeRepository.saveAndFlush(showtime);

        String paymentRef = paymentGateway.charge(customer.getId(), totalAmount);

        Booking booking = new Booking();
        booking.setCustomer(customer);
        booking.setShowtime(showtime);
        booking.setQuantity(req.quantity());
        booking.setTotalAmount(totalAmount);
        booking.setStatus("CONFIRMED");
        booking.setPaymentRef(paymentRef);

        Booking saved = bookingRepository.saveAndFlush(booking);
        return BookingResponse.from(saved);
    }

    /**
     * [LUỒNG HUỶ VÉ - POST /api/bookings/{id}/cancel] (Mục 4.3.4a - Junior+):
     * Bước 1: Khoá ghi dòng booking bằng findByIdForUpdate -> không tồn tại trả 404 NOT_FOUND.
     *         (Chặn tình huống 2 request huỷ cùng 1 vé chạy song song dẫn tới hoàn ghế 2 lần).
     * Bước 2: Kiểm tra trạng thái phải là "CONFIRMED" -> nếu đã CANCELLED thì ném InvalidStateException (409 INVALID_STATE).
     * Bước 3: Đổi trạng thái vé sang "CANCELLED" và lưu xuống DB.
     * Bước 4: Cộng trả lại ghế bằng câu lệnh UPDATE nguyên tử addSeats(showtimeId, quantity).
     *         [KHÔNG DEADLOCK]: luồng create() chỉ khoá showtimes và INSERT dòng bookings mới (không bao giờ khoá dòng bookings cũ),
     *         còn cancel() khoá dòng bookings cũ rồi cập nhật showtimes -> không có vòng chờ khoá (circular wait).
     * Bước 5: Trả 200 OK kèm BookingResponse có status = "CANCELLED".
     */
    @Transactional
    public BookingResponse cancel(Long bookingId) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + bookingId));

        if (!"CONFIRMED".equals(booking.getStatus())) {
            throw new InvalidStateException("Vé id=" + bookingId + " không ở trạng thái CONFIRMED");
        }

        booking.setStatus("CANCELLED");
        Booking saved = bookingRepository.saveAndFlush(booking);
        showtimeRepository.addSeats(booking.getShowtime().getId(), booking.getQuantity());

        return BookingResponse.from(saved);
    }
}
