package vn.rikkei.cinemabox.booking;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository truy cập bảng bookings.
 */
public interface BookingRepository extends JpaRepository<Booking, Long> {

    /**
     * Khoá ghi cấp dòng (SELECT ... FOR UPDATE) trên một vé cụ thể khi thực hiện huỷ vé.
     * [VÌ SAO CẦN KHOÁ]: Nếu 2 request POST /api/bookings/{id}/cancel gửi lên cùng lúc cho 1 vé CONFIRMED,
     * luồng 1 giữ khoá, đổi thành CANCELLED và cộng trả ghế; luồng 2 chờ xong đọc thấy CANCELLED
     * nên bị chặn bằng 409 INVALID_STATE -> KHÔNG BAO GIỜ hoàn ghế 2 lần (double-refund).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Booking b WHERE b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);
}
