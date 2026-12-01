package vn.rikkei.cinemabox.showtime;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository truy cập bảng showtimes, kèm cơ chế khoá ghi cấp dòng và cập nhật ghế nguyên tử
 * để chống tranh chấp đồng thời (race condition / overselling).
 */
public interface ShowtimeRepository extends JpaRepository<Showtime, Long> {

    /**
     * [LÝ THUYẾT PESSIMISTIC LOCK]:
     * - @Lock(LockModeType.PESSIMISTIC_WRITE) bảo Hibernate sinh câu SQL:
     *   "SELECT ... FROM showtimes WHERE id = ? FOR UPDATE".
     * - Cơ chế: khóa ĐỘC QUYỀN đúng 1 dòng suất chiếu theo id cho đến khi transaction hiện tại commit hoặc rollback.
     * - Các luồng khác đặt CÙNG suất chiếu phải xếp hàng chờ (tối đa LOCK_TIMEOUT=10000ms theo application.properties).
     * - Các luồng đặt KHÁC suất chiếu KHÔNG bị chặn, chạy song song bình thường.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Showtime s WHERE s.id = :id")
    Optional<Showtime> findByIdForUpdate(@Param("id") Long id);

    /**
     * [LÝ THUYẾT ATOMIC UPDATE]:
     * - @Modifying đánh dấu câu JPQL là câu lệnh thay đổi dữ liệu (UPDATE/DELETE) thay vì SELECT.
     * - Câu lệnh cộng trực tiếp trên DB: "UPDATE showtimes SET available_seats = available_seats + :delta WHERE id = :id".
     * - Dùng khi huỷ vé để tránh lỗi dữ liệu cũ (stale L1 cache) nếu đồng thời đang có giao dịch đặt vé khác cập nhật ghế.
     */
    @Modifying
    @Query("UPDATE Showtime s SET s.availableSeats = s.availableSeats + :delta WHERE s.id = :id")
    int addSeats(@Param("id") Long id, @Param("delta") int delta);
}
