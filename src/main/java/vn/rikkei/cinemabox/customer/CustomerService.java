package vn.rikkei.cinemabox.customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.BadRequestException;
import vn.rikkei.cinemabox.common.DuplicateException;
import vn.rikkei.cinemabox.common.PageResponse;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;

/**
 * Tầng Service xử lý nghiệp vụ Khách hàng (Mục 4.2.4).
 *
 * [LÝ THUYẾT]:
 * - @Service: đánh dấu Bean tầng nghiệp vụ để Spring IoC quản lý và tiêm (DI) qua constructor vào Controller.
 * - @Transactional(readOnly = true) đặt ở cấp lớp: mặc định mọi hàm đọc chạy trong transaction chỉ đọc
 *   (tối ưu hiệu năng Hibernate vì tắt dirty-checking); riêng hàm ghi (create) ghi đè bằng @Transactional.
 */
@Service
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    /**
     * [LUỒNG TẠO KHÁCH HÀNG - POST /api/customers]:
     * 1. Controller đã chạy @Valid kiểm tra định dạng 4 trường.
     * 2. Service kiểm tra email đã tồn tại chưa -> nếu trùng ném DuplicateException (409 CONFLICT).
     * 3. Khởi tạo Entity Customer, trim họ tên, mặc định memberLevel = "STANDARD" nếu client không gửi.
     * 4. Gọi saveAndFlush() để ghi xuống DB ngay trong transaction (kích hoạt @PrePersist gán createdAt
     *    và bắt sớm lỗi UNIQUE constraint nếu có trùng đồng thời).
     * 5. Chuyển Entity sang CustomerResponse trả về Controller (HTTP 201).
     */
    @Transactional
    public CustomerResponse create(CreateCustomerRequest req) {
        if (customerRepository.existsByEmail(req.email())) {
            throw new DuplicateException("Email đã tồn tại: " + req.email());
        }

        Customer customer = new Customer();
        customer.setFullName(req.fullName().trim());
        customer.setEmail(req.email());
        customer.setPhone(req.phone());
        customer.setMemberLevel(req.memberLevel() == null ? "STANDARD" : req.memberLevel());

        Customer saved = customerRepository.saveAndFlush(customer);
        return CustomerResponse.from(saved);
    }

    /**
     * [LUỒNG XEM CHI TIẾT - GET /api/customers/{id}]:
     * Tìm theo id -> không thấy thì ném ResourceNotFoundException (404 NOT_FOUND) -> có thì map sang DTO.
     */
    public CustomerResponse getById(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + id));
        return CustomerResponse.from(customer);
    }

    /**
     * [LUỒNG PHÂN TRANG - GET /api/customers?page=0&size=5]:
     * 1. Kiểm tra biên page >= 0 và 1 <= size <= 20 -> vi phạm ném BadRequestException (400 BAD_REQUEST).
     * 2. Tạo PageRequest sắp xếp createdAt DESC (khách mới đăng ký đứng trước; nếu trùng thời điểm thì theo id DESC).
     * 3. findAll(pageable) tự sinh 2 truy vấn: SELECT LIMIT/OFFSET lấy dữ liệu trang + COUNT(*) lấy totalElements.
     *    Nếu page vượt quá tổng số trang, Spring Data tự trả content rỗng [] nhưng vẫn giữ đúng totalElements/totalPages.
     * 4. Chuyển Page<Customer> -> Page<CustomerResponse> -> bọc vào PageResponse theo khung đề bài.
     */
    public PageResponse<CustomerResponse> list(int page, int size) {
        if (page < 0) {
            throw new BadRequestException("Tham số page phải lớn hơn hoặc bằng 0");
        }
        if (size < 1 || size > 20) {
            throw new BadRequestException("Tham số size phải nằm trong khoảng từ 1 đến 20");
        }

        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))
        );
        Page<CustomerResponse> result = customerRepository.findAll(pageable).map(CustomerResponse::from);
        return PageResponse.from(result);
    }
}
