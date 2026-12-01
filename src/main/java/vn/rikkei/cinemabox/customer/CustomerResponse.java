package vn.rikkei.cinemabox.customer;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/**
 * DTO trả ra ngoài cho tất cả API khách hàng (không bao giờ trả trực tiếp JPA Entity Customer).
 *
 * [LÝ THUYẾT]:
 * - Tách DTO giúp kiểm soát chính xác các trường JSON trả về, tránh lộ cấu trúc bảng hoặc lỗi Lazy/vòng lặp serialize.
 * - @JsonFormat ép định dạng LocalDateTime theo chuẩn ISO yyyy-MM-dd'T'HH:mm:ss nhất quán.
 */
public record CustomerResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        String memberLevel,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        LocalDateTime createdAt) {

    /** Static factory method chuyển Entity -> DTO ngay bên trong tầng Service (khi transaction còn mở). */
    public static CustomerResponse from(Customer c) {
        return new CustomerResponse(
                c.getId(),
                c.getFullName(),
                c.getEmail(),
                c.getPhone(),
                c.getMemberLevel(),
                c.getCreatedAt()
        );
    }
}
