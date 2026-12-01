package vn.rikkei.cinemabox.common;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import vn.rikkei.cinemabox.payment.PaymentFailedException;

/**
 * XỬ LÝ LỖI TẬP TRUNG (Centralized Exception Handling).
 *
 * [LÝ THUYẾT]:
 * - @RestControllerAdvice = @ControllerAdvice + @ResponseBody: tự động đánh chặn (intercept) mọi exception
 *   phát sinh từ tất cả @RestController trong ứng dụng và trả về JSON theo đúng khung ApiError.
 * - Nhờ có lớp này, Controller và Service chỉ cần throw exception gọn gàng, không phải lặp try-catch ở mọi nơi.
 *
 * [LUỒNG XỬ LÝ KHI CÓ LỖI]:
 * Client -> DispatcherServlet -> Controller/Service ném Exception
 *        -> Spring tìm @ExceptionHandler khớp cụ thể nhất trong GlobalExceptionHandler
 *        -> build(HttpStatus, errorCode, message, req, details) -> Trả JSON ApiError + mã HTTP tương ứng.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Bắt lỗi Bean Validation khi DTO gắn @Valid vi phạm các annotation (@NotBlank, @Email, @Pattern, @Min, @Max...).
     * Lấy danh sách FieldError từ BindingResult để chuyển sang details[{field, message}] -> 400 VALIDATION_FAILED.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<ApiError.FieldViolation> details = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new ApiError.FieldViolation(fe.getField(), fe.getDefaultMessage()))
                .toList();
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Dữ liệu đầu vào không hợp lệ", req, details);
    }

    /** Lỗi tham số logic ngoài phạm vi cho phép (page < 0, size ngoài 1..20) -> 400 BAD_REQUEST. */
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiError> handleBadRequest(BadRequestException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", ex.getMessage(), req, List.of());
    }

    /** Jackson không parse được JSON (JSON cú pháp hỏng, body rỗng hoặc truyền chữ vào trường số) -> 400 BAD_REQUEST. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Nội dung JSON không hợp lệ hoặc sai kiểu dữ liệu", req, List.of());
    }

    /** Tham số đường dẫn hoặc query sai kiểu (ví dụ: ?page=abc, /api/customers/xyz) -> 400 BAD_REQUEST. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        String message = "Tham số '" + ex.getName() + "' không hợp lệ";
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", message, req, List.of());
    }

    /** Thiếu @RequestParam bắt buộc -> 400 BAD_REQUEST. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParam(MissingServletRequestParameterException ex, HttpServletRequest req) {
        String message = "Thiếu tham số bắt buộc '" + ex.getParameterName() + "'";
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", message, req, List.of());
    }

    /** Client gửi sai Content-Type (không phải application/json) -> 400 BAD_REQUEST, tránh rơi vào 500. */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Định dạng nội dung không được hỗ trợ", req, List.of());
    }

    /** Không tìm thấy bản ghi theo id (phim, khách hàng, suất chiếu, vé) -> 404 NOT_FOUND. */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage(), req, List.of());
    }

    /** Trùng dữ liệu duy nhất (email đã tồn tại) -> 409 CONFLICT. */
    @ExceptionHandler(DuplicateException.class)
    public ResponseEntity<ApiError> handleDuplicate(DuplicateException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "CONFLICT", ex.getMessage(), req, List.of());
    }

    /** Suất chiếu không còn đủ ghế trống khi đặt vé -> 409 NOT_ENOUGH_SEATS. */
    @ExceptionHandler(NotEnoughSeatsException.class)
    public ResponseEntity<ApiError> handleNotEnoughSeats(NotEnoughSeatsException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "NOT_ENOUGH_SEATS", ex.getMessage(), req, List.of());
    }

    /** Trạng thái không cho phép thao tác (ví dụ huỷ vé đã CANCELLED) -> 409 INVALID_STATE. */
    @ExceptionHandler(InvalidStateException.class)
    public ResponseEntity<ApiError> handleInvalidState(InvalidStateException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "INVALID_STATE", ex.getMessage(), req, List.of());
    }

    /** Cổng thanh toán PaymentGateway từ chối giao dịch -> 402 PAYMENT_FAILED. */
    @ExceptionHandler(PaymentFailedException.class)
    public ResponseEntity<ApiError> handlePaymentFailed(PaymentFailedException ex, HttpServletRequest req) {
        return build(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_FAILED", ex.getMessage(), req, List.of());
    }

    /**
     * Lưới bảo vệ tầng CSDL: nếu 2 request tạo trùng email chạy đúng cùng 1 thời điểm và cùng vượt qua existsByEmail,
     * ràng buộc UNIQUE ở DB sẽ ném DataIntegrityViolationException -> vẫn trả 409 CONFLICT thay vì 500.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "CONFLICT", "Dữ liệu bị trùng hoặc vi phạm ràng buộc", req, List.of());
    }

    /** Gọi tới đường dẫn không có endpoint nào -> 404 NOT_FOUND. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoEndpoint(NoResourceFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", "Không có endpoint " + req.getRequestURI(), req, List.of());
    }

    /** Sai HTTP method (ví dụ dùng DELETE lên endpoint chỉ hỗ trợ GET/POST) -> 405 METHOD_NOT_ALLOWED. */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethod(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", ex.getMessage(), req, List.of());
    }

    /** Lưới an toàn cuối cùng: chỉ các lỗi hệ thống thật sự chưa lường trước mới rơi về 500 INTERNAL_ERROR. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOther(Exception ex, HttpServletRequest req) {
        log.error("Lỗi chưa xử lý tại {}", req.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Lỗi hệ thống", req, List.of());
    }

    protected ResponseEntity<ApiError> build(HttpStatus status, String error, String message,
                                             HttpServletRequest req, List<ApiError.FieldViolation> details) {
        ApiError body = ApiError.of(status.value(), error, message, req.getRequestURI(), details);
        return ResponseEntity.status(status).body(body);
    }
}
