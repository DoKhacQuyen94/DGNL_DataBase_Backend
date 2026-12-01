package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

/**
 * Bộ Test chạy trực tiếp 6 file SQL (i1..i3, f1..f3) trên H2 chế độ MySQL
 * để xác nhận tên cột, thứ tự sắp xếp, dữ liệu biên và mọi ràng buộc của bảng promotions.
 */
@SpringBootTest
@Sql(scripts = {"/schema.sql", "/data.sql"}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class SqlQueriesTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String readSql(String relativePath) throws Exception {
        return Files.readString(Path.of(relativePath), StandardCharsets.UTF_8);
    }

    /** Kiểm tra DB-I1a & DB-I1b: Lọc DRAMA/COMEDY, biên 100 phút, đúng tên cột và thứ tự sắp xếp. */
    @Test
    void i1_phimDai_locDungDramaComedyVaBien100Phut() throws Exception {
        // Thêm 1 phim DRAMA dưới 100 phút để bẫy lỗi thiếu ngoặc OR/AND và 1 phim COMEDY đúng biên 100 phút
        jdbcTemplate.update(
                "INSERT INTO movies (title, genre, duration_min, age_rating, release_date) VALUES (?, ?, ?, ?, ?)",
                "Phim Ngắn Chính Kịch", "DRAMA", 95, "T13", "2026-12-01");
        jdbcTemplate.update(
                "INSERT INTO movies (title, genre, duration_min, age_rating, release_date) VALUES (?, ?, ?, ?, ?)",
                "Hài Đúng Biên", "COMEDY", 100, "P", "2026-12-01");

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/intern/i1_phim_dai.sql"));

        assertEquals(4, rows.size());
        assertEquals(List.of("TITLE", "GENRE", "DURATION_MIN"),
                rows.get(0).keySet().stream().map(String::toUpperCase).toList());
        assertEquals("Lời Hứa Năm Ấy", rows.get(0).get("title"));
        assertEquals("Ba Chàng Ngốc Ở Đà Lạt", rows.get(1).get("title"));
        assertEquals("Nụ Cười Mùa Thu", rows.get(2).get("title"));
        assertEquals("Hài Đúng Biên", rows.get(3).get("title"));
    }

    /** Kiểm tra DB-I2a & DB-I2b: JOIN 3 bảng, biên giá 90k..110k, loại suất 0 ghế, đúng cột room_name. */
    @Test
    void i2_suatTheoGia_dungBienGiaVaConGhe() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/intern/i2_suat_theo_gia.sql"));

        // Suất 10 giá 95.000 nhưng available_seats = 0 phải bị loại -> còn 3 suất (110k, 100k, 90k)
        assertEquals(3, rows.size());
        assertEquals(List.of("TITLE", "ROOM_NAME", "START_TIME", "PRICE"),
                rows.get(0).keySet().stream().map(String::toUpperCase).toList());
        assertEquals(110000L, ((Number) rows.get(0).get("price")).longValue());
        assertEquals(100000L, ((Number) rows.get(1).get("price")).longValue());
        assertEquals(90000L, ((Number) rows.get(2).get("price")).longValue());
    }

    /** Kiểm tra DB-I3a & DB-I3b: JOIN 4 bảng, chỉ lấy vé CANCELLED, sắp xếp created_at DESC. */
    @Test
    void i3_veDaHuy_chiLayCancelledVaSapXepGiamDan() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/intern/i3_ve_da_huy.sql"));

        assertEquals(2, rows.size());
        assertEquals(List.of("BOOKING_ID", "FULL_NAME", "EMAIL", "TITLE", "CREATED_AT"),
                rows.get(0).keySet().stream().map(String::toUpperCase).toList());
        assertEquals(8L, ((Number) rows.get(0).get("booking_id")).longValue());
        assertEquals(3L, ((Number) rows.get(1).get("booking_id")).longValue());
    }

    /** Kiểm tra DB-F1a..F1e: Chạy CREATE TABLE promotions và thử chèn cả dữ liệu đúng lẫn dữ liệu vi phạm ràng buộc. */
    @Test
    void f1_promotions_kiemTraToanBoRangBuoc() throws Exception {
        jdbcTemplate.execute("DROP TABLE IF EXISTS promotions");
        jdbcTemplate.execute(readSql("sql/fresher/f1_promotions.sql"));

        // Chèn hợp lệ: movie_id = NULL, valid_to == valid_from, không truyền created_at
        jdbcTemplate.update(
                "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                "SALE10", 10, null, "2026-12-01", "2026-12-01");
        // Chèn hợp lệ: có movie_id tồn tại, biên discount_percent = 50
        jdbcTemplate.update(
                "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                "MAX50", 50, 1L, "2026-12-01", "2026-12-31");

        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT * FROM promotions WHERE code = 'SALE10'");
        assertNotNull(row.get("id"));
        assertNotNull(row.get("created_at"));
        assertNull(row.get("movie_id"));

        // Chặn trùng code (UNIQUE)
        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "INSERT INTO promotions (code, discount_percent, valid_from, valid_to) VALUES (?, ?, ?, ?)",
                "SALE10", 15, "2026-12-01", "2026-12-10"));

        // Chặn movie_id không tồn tại (FOREIGN KEY)
        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "INSERT INTO promotions (code, discount_percent, movie_id, valid_from, valid_to) VALUES (?, ?, ?, ?, ?)",
                "BADMOVIE", 15, 9999L, "2026-12-01", "2026-12-10"));

        // Chặn discount_percent ngoài 1..50 (CHECK)
        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "INSERT INTO promotions (code, discount_percent, valid_from, valid_to) VALUES (?, ?, ?, ?)",
                "ZERO", 0, "2026-12-01", "2026-12-10"));
        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "INSERT INTO promotions (code, discount_percent, valid_from, valid_to) VALUES (?, ?, ?, ?)",
                "OVER50", 51, "2026-12-01", "2026-12-10"));

        // Chặn valid_to < valid_from (CHECK)
        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "INSERT INTO promotions (code, discount_percent, valid_from, valid_to) VALUES (?, ?, ?, ?)",
                "BADDATE", 10, "2026-12-10", "2026-12-01"));

        // Chặn code dài quá 20 ký tự (VARCHAR(20))
        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "INSERT INTO promotions (code, discount_percent, valid_from, valid_to) VALUES (?, ?, ?, ?)",
                "123456789012345678901", 10, "2026-12-01", "2026-12-10"));

        // Chặn NULL trên cột bắt buộc (NOT NULL)
        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "INSERT INTO promotions (code, discount_percent, valid_from, valid_to) VALUES (?, ?, ?, ?)",
                null, 10, "2026-12-01", "2026-12-10"));
    }

    /** Kiểm tra DB-F2a & DB-F2b: Mọi phòng kể cả phòng trống (doanh_thu = 0), đếm suất không trùng. */
    @Test
    void f2_doanhThuTheoPhong_gomCaPhongChuaCoSuatVaDemSuatKhongTrung() throws Exception {
        jdbcTemplate.update("INSERT INTO rooms (name, total_seats) VALUES (?, ?)", "Phòng Trống", 50);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/fresher/f2_doanh_thu_theo_phong.sql"));

        assertEquals(5, rows.size());
        assertEquals(List.of("ROOM_NAME", "SO_SUAT", "DOANH_THU"),
                rows.get(0).keySet().stream().map(String::toUpperCase).toList());

        // Phòng IMAX: 4 suất (1, 4, 11, 14), doanh thu CONFIRMED = 216k + 480k + 324k + 234k = 1.254.000
        assertEquals("Phòng IMAX", rows.get(0).get("room_name"));
        assertEquals(4L, ((Number) rows.get(0).get("so_suat")).longValue());
        assertEquals(1254000L, ((Number) rows.get(0).get("doanh_thu")).longValue());

        // Phòng Trống ở cuối: so_suat = 0, doanh_thu = 0 (không NULL)
        Map<String, Object> emptyRoom = rows.get(rows.size() - 1);
        assertEquals("Phòng Trống", emptyRoom.get("room_name"));
        assertEquals(0L, ((Number) emptyRoom.get("so_suat")).longValue());
        assertEquals(0L, ((Number) emptyRoom.get("doanh_thu")).longValue());
    }

    /** Kiểm tra DB-F3a & DB-F3b: Phim có >= 2 lượt đặt CONFIRMED (HAVING), đúng cột và thứ tự sắp xếp. */
    @Test
    void f3_phimBanChay_havingConfirmedVaSapXepDung() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/fresher/f3_phim_ban_chay.sql"));

        assertEquals(3, rows.size());
        assertEquals(List.of("TITLE", "SO_LUOT_DAT", "TONG_VE"),
                rows.get(0).keySet().stream().map(String::toUpperCase).toList());

        // Biệt Đội Sấm Sét: 3 lượt (2 + 4 + 3 = 9 vé)
        assertEquals("Biệt Đội Sấm Sét", rows.get(0).get("title"));
        assertEquals(3L, ((Number) rows.get(0).get("so_luot_dat")).longValue());
        assertEquals(9L, ((Number) rows.get(0).get("tong_ve")).longValue());

        // Hành Tinh Cát Đỏ: 2 lượt CONFIRMED (6 + 2 = 8 vé; bỏ qua vé CANCELLED)
        assertEquals("Hành Tinh Cát Đỏ", rows.get(1).get("title"));
        assertEquals(2L, ((Number) rows.get(1).get("so_luot_dat")).longValue());
        assertEquals(8L, ((Number) rows.get(1).get("tong_ve")).longValue());

        // Nụ Cười Mùa Thu: 2 lượt (1 + 2 = 3 vé)
        assertEquals("Nụ Cười Mùa Thu", rows.get(2).get("title"));
        assertEquals(2L, ((Number) rows.get(2).get("so_luot_dat")).longValue());
        assertEquals(3L, ((Number) rows.get(2).get("tong_ve")).longValue());
    }
}
