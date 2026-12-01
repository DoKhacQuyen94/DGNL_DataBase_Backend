package vn.rikkei.cinemabox.customer;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Tầng Repository truy cập bảng customers bằng Spring Data JPA.
 * Kế thừa JpaRepository<Customer, Long> nên tự có sẵn: findById, findAll(Pageable), save, saveAndFlush, count...
 */
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    /**
     * Derived Query Method: Spring Data JPA tự phân tích tên hàm "existsByEmail"
     * để sinh câu truy vấn kiểm tra nhanh có dòng nào trùng email chưa (trả về boolean).
     */
    boolean existsByEmail(String email);
}
