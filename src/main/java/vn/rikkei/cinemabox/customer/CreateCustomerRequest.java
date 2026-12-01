package vn.rikkei.cinemabox.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * DTO (Java record) nhận body JSON cho POST /api/customers.
 *
 * [LÝ THUYẾT JAVA RECORD & BEAN VALIDATION]:
 * - Java record (từ Java 16+) là lớp bất biến (immutable), tự sinh constructor, getter (fullName(), email()...), equals/hashCode.
 * - Khi Controller gắn @Valid @RequestBody CreateCustomerRequest req, Spring kích hoạt Hibernate Validator kiểm tra từng trường.
 * - Lưu ý quan trọng: @Pattern và @Size coi giá trị null là HỢP LỆ -> rất phù hợp cho các trường không bắt buộc (phone, memberLevel).
 * - Dùng String + @Pattern cho memberLevel thay vì Enum: khi gửi giá trị lạ (vd "VIP"), Bean Validation trả đúng 400 VALIDATION_FAILED
 *   kèm details[{"field": "memberLevel", ...}] thay vì lỗi parse JSON chung chung.
 */
public record CreateCustomerRequest(
        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 100, message = "Họ tên tối đa 100 ký tự")
        String fullName,

        @NotBlank(message = "Email không được để trống")
        @Email(message = "Email không đúng định dạng")
        @Size(max = 150, message = "Email tối đa 150 ký tự")
        String email,

        // Không bắt buộc (null hợp lệ); nếu có giá trị thì phải đúng regex: bắt đầu bằng 0 + 9 chữ số nữa = 10 chữ số
        @Pattern(regexp = "^0[0-9]{9}$", message = "Số điện thoại phải gồm đúng 10 chữ số, bắt đầu bằng 0")
        String phone,

        // Không bắt buộc (null -> Service tự gán STANDARD); nếu gửi thì chỉ nhận STANDARD hoặc GOLD
        @Pattern(regexp = "^(STANDARD|GOLD)$", message = "Hạng thành viên chỉ nhận STANDARD hoặc GOLD")
        String memberLevel) {
}
