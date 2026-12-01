package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.rikkei.cinemabox.booking.BookingRepository;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

/**
 * Bộ Integration Test cho toàn bộ API Đặt vé, Xem vé, Huỷ vé, Rollback và Đồng thời (Mục 4.1.4 & 4.3).
 *
 * [LÝ THUYẾT TEST]:
 * - @SpringBootTest: khởi động toàn bộ Spring Context (Controller -> Service -> Repository -> H2).
 * - @AutoConfigureMockMvc: cung cấp MockMvc để gửi HTTP request giả lập qua đầy đủ tầng web (Jackson, @Valid, GlobalExceptionHandler).
 * - @Sql(BEFORE_TEST_METHOD): reset sạch schema.sql + data.sql trước MỖI hàm test để các test độc lập, không ảnh hưởng lẫn nhau.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = {"/schema.sql", "/data.sql"}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class BookingApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ShowtimeRepository showtimeRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Kiểm tra Mục 4.1.4 (BE-I1..I5): GET /api/bookings/{id} trả đủ 7 trường, đúng startTime và 404 khi không có. */
    @Test
    void xemChiTietVe_dung7Truong_vaKhongTonTaiTra404() throws Exception {
        mvc.perform(get("/api/bookings/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.customerName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.movieTitle").value("Hành Tinh Cát Đỏ"))
                .andExpect(jsonPath("$.startTime").value("2026-12-04T20:30:00"))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(180000))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mvc.perform(get("/api/bookings/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    /** Kiểm tra Mục 4.3.1 (BE-J1, DB-J1): Đặt vé hợp lệ trừ đúng ghế; hạng GOLD giảm 15% làm tròn xuống. */
    @Test
    void datVeHopLe_standardVaGoldGiam15PhanTram() throws Exception {
        // Customer 2 (STANDARD), showtime 9 (price 80.000, available 100), qty 2 -> 160.000
        String standardReq = """
                { "customerId": 2, "showtimeId": 9, "quantity": 2 }
                """;
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(standardReq))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(2))
                .andExpect(jsonPath("$.showtimeId").value(9))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(160000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef").isNotEmpty());

        assertEquals(98, showtimeRepository.findById(9L).orElseThrow().getAvailableSeats());

        // Customer 1 (GOLD), showtime 3 (price 75.000, available 42), qty 1 -> floor(75000 * 85 / 100) = 63.750
        String goldReq = """
                { "customerId": 1, "showtimeId": 3, "quantity": 1 }
                """;
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(goldReq))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(63750))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    /** Kiểm tra BE-J2, BE-J3, DB-J2: Dữ liệu sai (400), không tồn tại (404), không đủ ghế (409) không làm đổi DB. */
    @Test
    void datVeSaiDuLieu_khongTonTai_hoacKhongDuGhe() throws Exception {
        // quantity = 9 ngoài biên 1..8 -> 400 VALIDATION_FAILED
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"customerId\": 2, \"showtimeId\": 9, \"quantity\": 9 }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("quantity"));

        // customer không tồn tại -> 404 NOT_FOUND
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"customerId\": 9999, \"showtimeId\": 9, \"quantity\": 1 }"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        // showtime 10 còn 0 ghế -> 409 NOT_ENOUGH_SEATS, không thêm bản ghi nào
        long beforeBookings = bookingRepository.count();
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"customerId\": 2, \"showtimeId\": 10, \"quantity\": 1 }"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));

        assertEquals(0, showtimeRepository.findById(10L).orElseThrow().getAvailableSeats());
        assertEquals(beforeBookings, bookingRepository.count());
    }

    /**
     * Kiểm tra Mục 4.3.3 (BE-J4, BE-J5): Test BẮT BUỘC chứng minh thanh toán lỗi thì dữ liệu được hoàn tác.
     * Showtime 14 có giá 250.000đ -> đặt 5 vé = 1.250.000đ > hạn mức 1.000.000đ của FakePaymentGateway
     * -> ném PaymentFailedException -> Spring @Transactional rollback số ghế đã trừ -> trả 402 PAYMENT_FAILED.
     */
    @Test
    void thanhToanBiTuChoi_tra402VaHoanTacDuLieu() throws Exception {
        int seatsBefore = showtimeRepository.findById(14L).orElseThrow().getAvailableSeats();
        long countBefore = bookingRepository.count();

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"customerId\": 2, \"showtimeId\": 14, \"quantity\": 5 }"))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        assertEquals(seatsBefore, showtimeRepository.findById(14L).orElseThrow().getAvailableSeats());
        assertEquals(countBefore, bookingRepository.count());
    }

    /** Kiểm tra Mục 4.3.4a (BE-JA1, DB-JA3): Huỷ vé CONFIRMED trả lại ghế; huỷ lần 2 trả 409 INVALID_STATE. */
    @Test
    void huyVeConfirmed_traLaiGhe_vaHuyLanHaiTra409InvalidState() throws Exception {
        int seatsBefore = showtimeRepository.findById(9L).orElseThrow().getAvailableSeats();

        MvcResult created = mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"customerId\": 2, \"showtimeId\": 9, \"quantity\": 3 }"))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(created.getResponse().getContentAsString());
        long bookingId = json.get("id").asLong();
        assertEquals(seatsBefore - 3, showtimeRepository.findById(9L).orElseThrow().getAvailableSeats());

        // Huỷ lần 1 -> 200 CANCELLED và hoàn lại 3 ghế
        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(bookingId))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.quantity").value(3));

        assertEquals(seatsBefore, showtimeRepository.findById(9L).orElseThrow().getAvailableSeats());

        // Huỷ lần 2 (đã CANCELLED) -> 409 INVALID_STATE
        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));

        // Vé không tồn tại -> 404 NOT_FOUND
        mvc.perform(post("/api/bookings/9999/cancel"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    /** Kiểm tra Mục 4.3.4b (DB-JA1): Ràng buộc CHECK (available_seats >= 0) trong schema.sql tự chặn số ghế âm. */
    @Test
    void rangBuocCSDL_chanSoGheAm() {
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbcTemplate.update("UPDATE showtimes SET available_seats = -1 WHERE id = 1"));
    }

    /**
     * Kiểm tra Mục 4.3.2 & 4.3.4c (DB-J3, DB-J5, BE-JA2): Nhiều luồng cùng đặt 1 suất chiếu.
     * [LÝ THUYẾT CountDownLatch]:
     * - ready.countDown() + ready.await(): đợi đủ 15 luồng vào vạch xuất phát.
     * - start.countDown(): bắn hiệu lệnh để cả 15 luồng lao vào POST /api/bookings CÙNG LÚC (tạo tranh chấp thật).
     */
    @Test
    void datVeDongThoiNhieuLuong_khongBanVuotGheVaKhongTuChoiNham() throws Exception {
        // Showtime 7: price 90.000, available_seats = 8.
        // 15 luồng đồng thời mỗi luồng đặt 1 vé -> đúng 8 luồng 201, 7 luồng 409 NOT_ENOUGH_SEATS.
        int totalThreads = 15;
        int initialSeats = showtimeRepository.findById(7L).orElseThrow().getAvailableSeats();
        assertEquals(8, initialSeats);

        ExecutorService pool = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch ready = new CountDownLatch(totalThreads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < totalThreads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"customerId\": 2, \"showtimeId\": 7, \"quantity\": 1 }"))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        ready.await();
        start.countDown();

        int successCount = 0;
        int conflictCount = 0;
        for (Future<Integer> f : futures) {
            int code = f.get();
            if (code == 201) {
                successCount++;
            } else if (code == 409) {
                conflictCount++;
            } else {
                fail("Mã trạng thái không mong đợi: " + code);
            }
        }
        pool.shutdown();

        Showtime after = showtimeRepository.findById(7L).orElseThrow();
        assertEquals(8, successCount);
        assertEquals(7, conflictCount);
        assertEquals(0, after.getAvailableSeats());

        Integer confirmedWithoutRef = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE showtime_id = 7 AND status = 'CONFIRMED' AND payment_ref IS NULL",
                Integer.class);
        assertEquals(0, confirmedWithoutRef);
    }

    /**
     * Kiểm tra DB-J4: Nhiều request đồng thời vào HAI suất chiếu khác nhau cùng lúc.
     * Khoá cấp dòng (row-level lock) trên showtimes giúp 2 suất chạy độc lập, không suất nào bán vượt ghế.
     */
    @Test
    void datVeDongThoiHaiSuatChieu_khongSuatNaoBanVuotGhe() throws Exception {
        // Đặt lại suất 7 còn 5 ghế và suất 9 còn 6 ghế
        jdbcTemplate.update("UPDATE showtimes SET available_seats = 5 WHERE id = 7");
        jdbcTemplate.update("UPDATE showtimes SET available_seats = 6 WHERE id = 9");

        int threadsPerShowtime = 9;
        int totalThreads = threadsPerShowtime * 2;
        ExecutorService pool = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch ready = new CountDownLatch(totalThreads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> showtime7Futures = new ArrayList<>();
        List<Future<Integer>> showtime9Futures = new ArrayList<>();

        for (int i = 0; i < threadsPerShowtime; i++) {
            showtime7Futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"customerId\": 2, \"showtimeId\": 7, \"quantity\": 1 }"))
                        .andReturn().getResponse().getStatus();
            }));
            showtime9Futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"customerId\": 2, \"showtimeId\": 9, \"quantity\": 1 }"))
                        .andReturn().getResponse().getStatus();
            }));
        }

        ready.await();
        start.countDown();

        int ok7 = 0;
        for (Future<Integer> f : showtime7Futures) {
            if (f.get() == 201) ok7++;
        }
        int ok9 = 0;
        for (Future<Integer> f : showtime9Futures) {
            if (f.get() == 201) ok9++;
        }
        pool.shutdown();

        assertEquals(5, ok7);
        assertEquals(6, ok9);
        assertEquals(0, showtimeRepository.findById(7L).orElseThrow().getAvailableSeats());
        assertEquals(0, showtimeRepository.findById(9L).orElseThrow().getAvailableSeats());
    }

    /**
     * Kiểm tra Mục 4.3.4d (DB-JA2, BE-JA3): Đồng thời lẫn request bị thanh toán từ chối.
     * Nhờ PESSIMISTIC_WRITE giữ khoá cho tới khi rollback xong, request hợp lệ đứng sau không bị từ chối nhầm 409,
     * đặt đủ hết 10 ghế, còn request vượt hạn mức nhận 402 (hoặc 409 nếu ghế đã hết trước).
     */
    @Test
    void datVeDongThoiLanThanhToanLoi_duLieuVaMaTraVeVanDung() throws Exception {
        // Showtime 14: price 250.000, đặt lại còn 10 ghế để kiểm tra rõ.
        jdbcTemplate.update("UPDATE showtimes SET available_seats = 10 WHERE id = 14");

        int validTotal = 8;        // 5 request đầu (qty 2 = 500k) phải 201, 3 request sau 409
        int failPaymentTotal = 4;  // qty 5 = 1.250k > 1.000k -> 402 (hoặc 409 nếu chạy sau khi hết ghế)
        int totalThreads = validTotal + failPaymentTotal;

        ExecutorService pool = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch ready = new CountDownLatch(totalThreads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> validFutures = new ArrayList<>();
        List<Future<Integer>> failPaymentFutures = new ArrayList<>();

        for (int i = 0; i < failPaymentTotal; i++) {
            failPaymentFutures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"customerId\": 2, \"showtimeId\": 14, \"quantity\": 5 }"))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        for (int i = 0; i < validTotal; i++) {
            validFutures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"customerId\": 2, \"showtimeId\": 14, \"quantity\": 2 }"))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        ready.await();
        start.countDown();

        int validSuccess = 0;
        int validConflict = 0;
        for (Future<Integer> f : validFutures) {
            int code = f.get();
            if (code == 201) {
                validSuccess++;
            } else if (code == 409) {
                validConflict++;
            } else {
                fail("Request hợp lệ nhận mã lạ: " + code);
            }
        }

        for (Future<Integer> f : failPaymentFutures) {
            int code = f.get();
            assertTrue(code == 402 || code == 409, "Request vượt hạn mức chỉ được trả 402 hoặc 409, nhận: " + code);
        }
        pool.shutdown();

        int remainingSeats = showtimeRepository.findById(14L).orElseThrow().getAvailableSeats();
        Integer soldSeats = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM bookings WHERE showtime_id = 14 AND status = 'CONFIRMED'",
                Integer.class);

        assertEquals(5, validSuccess);
        assertEquals(3, validConflict);
        assertEquals(0, remainingSeats);
        assertEquals(10, soldSeats);
        assertEquals(10, remainingSeats + soldSeats);
    }
}
