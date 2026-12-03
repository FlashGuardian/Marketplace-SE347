package com.marketplace.product;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.auth.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** UC07 chỉnh sửa sản phẩm (BR-08) và UC08 ẩn / hiện, danh sách Sản phẩm của tôi (BR-01). */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "app.upload.dir=target/test-uploads")
class MyProductApiTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};
    static final Timestamp T = Timestamp.valueOf(LocalDateTime.of(2026, 11, 2, 9, 0));

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired JwtService jwt;

    String sellerToken;
    String otherToken;
    String lockedToken;
    long sellerId;
    long otherId;
    long lockedId;
    int books;
    int toys;
    int inactive;
    int orderCounter;

    @BeforeEach
    void setUp() {
        jdbc.execute("DROP TABLE IF EXISTS products");
        jdbc.execute("CREATE TABLE IF NOT EXISTS categories (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(100) NOT NULL, "
                + "description VARCHAR(500), is_active BOOLEAN NOT NULL, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL)");
        jdbc.execute("CREATE TABLE products (id BIGINT AUTO_INCREMENT PRIMARY KEY, seller_id BIGINT NOT NULL, "
                + "category_id INT NOT NULL, name VARCHAR(200) NOT NULL, description VARCHAR(2000) NOT NULL, price DECIMAL(12,0) NOT NULL, "
                + "condition_level VARCHAR(20) NOT NULL, pickup_location VARCHAR(255), status VARCHAR(20) NOT NULL, "
                + "hidden_by VARCHAR(10), violation_reason VARCHAR(500), edited_at TIMESTAMP, "
                + "created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS product_images (id BIGINT AUTO_INCREMENT PRIMARY KEY, product_id BIGINT NOT NULL, "
                + "image_url VARCHAR(500) NOT NULL, sort_order TINYINT NOT NULL, is_thumbnail BOOLEAN NOT NULL, created_at TIMESTAMP NOT NULL)");
        jdbc.execute("DROP TABLE IF EXISTS order_items");
        jdbc.execute("CREATE TABLE order_items (id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, product_id BIGINT NOT NULL, "
                + "product_name VARCHAR(200) NOT NULL, unit_price DECIMAL(12,0) NOT NULL)");
        jdbc.update("DELETE FROM product_images");
        jdbc.update("DELETE FROM categories");
        jdbc.update("DELETE FROM orders WHERE order_code LIKE 'UC78-%'");

        sellerId = user("uc78.seller@example.com", "0944000001", "ACTIVE");
        otherId = user("uc78.other@example.com", "0944000002", "ACTIVE");
        lockedId = user("uc78.locked@example.com", "0944000003", "LOCKED");
        sellerToken = token("uc78.seller@example.com");
        otherToken = token("uc78.other@example.com");
        lockedToken = token("uc78.locked@example.com");
        books = category("Sách UC78", true);
        toys = category("Đồ chơi UC78", true);
        inactive = category("Ngừng UC78", false);
    }

    long user(String email, String phone, String status) {
        jdbc.update("DELETE FROM users WHERE email = ?", email);
        jdbc.update("INSERT INTO users (email, password_hash, full_name, phone, role, status) VALUES (?, 'x', 'Người dùng UC78', ?, 'USER', ?)",
                email, phone, status);
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    String token(String email) {
        User user = users.findByEmail(email).orElseThrow();
        return jwt.generateAccessToken(user);
    }

    int category(String name, boolean active) {
        jdbc.update("INSERT INTO categories (name, is_active, created_at, updated_at) VALUES (?, ?, ?, ?)", name, active, T, T);
        return jdbc.queryForObject("SELECT id FROM categories WHERE name = ?", Integer.class, name);
    }

    /** Tạo sản phẩm kèm 2 ảnh; ảnh 1 là ảnh đại diện. */
    long product(long seller, String status, String hiddenBy) {
        jdbc.update("INSERT INTO products (seller_id, category_id, name, description, price, condition_level, pickup_location, status, hidden_by, created_at, updated_at) "
                + "VALUES (?, ?, 'Sách cũ', 'Mô tả gốc', 50000, 'GOOD', 'KTX A', ?, ?, ?, ?)", seller, books, status, hiddenBy, T, T);
        long id = jdbc.queryForObject("SELECT MAX(id) FROM products", Long.class);
        jdbc.update("INSERT INTO product_images (product_id, image_url, sort_order, is_thumbnail, created_at) VALUES (?, '/images/a.jpg', 1, TRUE, ?)", id, T);
        jdbc.update("INSERT INTO product_images (product_id, image_url, sort_order, is_thumbnail, created_at) VALUES (?, '/images/b.jpg', 2, FALSE, ?)", id, T);
        return id;
    }

    void order(long productId, long buyer, long seller, String orderStatus) {
        String code = "UC78-" + (++orderCounter) + "-" + System.nanoTime() % 100000;
        jdbc.update("INSERT INTO orders (order_code, buyer_id, seller_id, status, receiver_name, receiver_phone, receiver_address, "
                + "delivery_method, total_amount, expires_at, created_at, updated_at) VALUES (?, ?, ?, ?, 'A', '0900000000', 'Địa chỉ', 'MEET', 50000, ?, ?, ?)",
                code, buyer, seller, orderStatus, T, T, T);
        long orderId = jdbc.queryForObject("SELECT id FROM orders WHERE order_code = ?", Long.class, code);
        jdbc.update("INSERT INTO order_items (order_id, product_id, product_name, unit_price) VALUES (?, ?, 'Sách cũ', 50000)", orderId, productId);
    }

    String auth(String token) {
        return "Bearer " + token;
    }

    ResultActions edit(String token, long id, String price, int categoryId, String pickup, List<Long> remove, MockMultipartFile... files) throws Exception {
        MockMultipartHttpServletRequestBuilder request = MockMvcRequestBuilders.multipart("/api/my/products/" + id);
        for (MockMultipartFile file : files) {
            request.file(file);
        }
        request.param("name", "Sách đã sửa")
                .param("description", "Mô tả mới")
                .param("price", price)
                .param("categoryId", String.valueOf(categoryId))
                .param("conditionLevel", "LIKE_NEW");
        if (pickup != null) {
            request.param("pickupLocation", pickup);
        }
        for (Long imageId : remove) {
            request.param("removeImageIds", String.valueOf(imageId));
        }
        return mvc.perform(request.header("Authorization", auth(token)));
    }

    List<Long> imageIds(long productId) {
        return jdbc.queryForList("SELECT id FROM product_images WHERE product_id = ? ORDER BY sort_order", Long.class, productId);
    }

    // ---------- UC08: danh sách và ẩn / hiện ----------

    @Test
    void everyMyProductsEndpointRequiresLogin() throws Exception {
        mvc.perform(get("/api/my/products")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/my/products/1/hide")).andExpect(status().isUnauthorized());
    }

    @Test
    void theListHasOnlyMyProductsInEveryStatusWithTheActionFlags() throws Exception {
        long selling = product(sellerId, "SELLING", null);
        long hidden = product(sellerId, "HIDDEN", "SELLER");
        long adminHidden = product(sellerId, "HIDDEN", "ADMIN");
        long held = product(sellerId, "HELD", null);
        product(sellerId, "SOLD", null);
        product(otherId, "SELLING", null);
        order(held, otherId, sellerId, "PENDING");

        mvc.perform(get("/api/my/products").header("Authorization", auth(sellerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[?(@.id==" + selling + ")].canHide", org.hamcrest.Matchers.contains(true)))
                .andExpect(jsonPath("$[?(@.id==" + selling + ")].canEdit", org.hamcrest.Matchers.contains(true)))
                .andExpect(jsonPath("$[?(@.id==" + hidden + ")].canShow", org.hamcrest.Matchers.contains(true)))
                .andExpect(jsonPath("$[?(@.id==" + adminHidden + ")].canShow", org.hamcrest.Matchers.contains(false)))
                .andExpect(jsonPath("$[?(@.id==" + held + ")].canHide", org.hamcrest.Matchers.contains(false)))
                .andExpect(jsonPath("$[?(@.id==" + held + ")].hasActiveOrder", org.hamcrest.Matchers.contains(true)))
                .andExpect(jsonPath("$[?(@.id==" + selling + ")].thumbnailUrl", org.hamcrest.Matchers.contains("/images/a.jpg")));

        mvc.perform(get("/api/my/products").param("status", "HIDDEN").header("Authorization", auth(sellerToken)))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/api/my/products").param("status", "NOPE").header("Authorization", auth(sellerToken)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void hidingTakesTheProductOffThePublicPageAndShowingBringsItBack() throws Exception {
        long id = product(sellerId, "SELLING", null);
        mvc.perform(get("/api/products/" + id)).andExpect(status().isOk());

        mvc.perform(post("/api/my/products/" + id + "/hide").header("Authorization", auth(sellerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("HIDDEN")))
                .andExpect(jsonPath("$.hiddenBy", is("SELLER")))
                .andExpect(jsonPath("$.canShow", is(true)));
        mvc.perform(get("/api/products/" + id)).andExpect(status().isNotFound());

        mvc.perform(post("/api/my/products/" + id + "/show").header("Authorization", auth(sellerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SELLING")))
                .andExpect(jsonPath("$.hiddenBy", nullValue()));
        mvc.perform(get("/api/products/" + id)).andExpect(status().isOk());
    }

    @Test
    void aProductWithAnActiveOrderCannotBeHidden() throws Exception {
        long held = product(sellerId, "HELD", null);
        order(held, otherId, sellerId, "PENDING");
        mvc.perform(post("/api/my/products/" + held + "/hide").header("Authorization", auth(sellerToken)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("PRODUCT_HAS_ACTIVE_ORDER")));

        long selling = product(sellerId, "SELLING", null);
        order(selling, otherId, sellerId, "CONFIRMED");
        mvc.perform(post("/api/my/products/" + selling + "/hide").header("Authorization", auth(sellerToken)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("PRODUCT_HAS_ACTIVE_ORDER")));
    }

    @Test
    void aFinishedOrderDoesNotBlockHiding() throws Exception {
        long id = product(sellerId, "SELLING", null);
        order(id, otherId, sellerId, "CANCELLED");
        mvc.perform(post("/api/my/products/" + id + "/hide").header("Authorization", auth(sellerToken)))
                .andExpect(status().isOk());
    }

    @Test
    void onlyTheOwnerCanHideShowOrEdit() throws Exception {
        long id = product(sellerId, "SELLING", null);
        mvc.perform(post("/api/my/products/" + id + "/hide").header("Authorization", auth(otherToken)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/my/products/" + id).header("Authorization", auth(otherToken)))
                .andExpect(status().isNotFound());
        edit(otherToken, id, "60000", books, "KTX", List.of(), new MockMultipartFile("images", "n.jpg", "image/jpeg", JPEG))
                .andExpect(status().isNotFound());
    }

    @Test
    void anAdminHiddenOrRemovedProductCannotBeShownBySeller() throws Exception {
        long adminHidden = product(sellerId, "HIDDEN", "ADMIN");
        mvc.perform(post("/api/my/products/" + adminHidden + "/show").header("Authorization", auth(sellerToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", is("HIDDEN_BY_ADMIN")));
        long removed = product(sellerId, "REMOVED", "ADMIN");
        mvc.perform(post("/api/my/products/" + removed + "/show").header("Authorization", auth(sellerToken)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("PRODUCT_REMOVED")));
        long selling = product(sellerId, "SELLING", null);
        mvc.perform(post("/api/my/products/" + selling + "/show").header("Authorization", auth(sellerToken)))
                .andExpect(status().isConflict());
        long sold = product(sellerId, "SOLD", null);
        mvc.perform(post("/api/my/products/" + sold + "/hide").header("Authorization", auth(sellerToken)))
                .andExpect(status().isConflict());
    }

    @Test
    void aLockedAccountCannotChangeAnything() throws Exception {
        long id = product(lockedId, "SELLING", null);
        mvc.perform(post("/api/my/products/" + id + "/hide").header("Authorization", auth(lockedToken)))
                .andExpect(status().isForbidden());
    }

    // ---------- UC07: chỉnh sửa ----------

    @Test
    void theEditFormGetsTheProductAndWhetherTheCoreFieldsAreLocked() throws Exception {
        long free = product(sellerId, "SELLING", null);
        mvc.perform(get("/api/my/products/" + free).header("Authorization", auth(sellerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coreLocked", is(false)))
                .andExpect(jsonPath("$.images", hasSize(2)))
                .andExpect(jsonPath("$.category.id", is(books)));
        long held = product(sellerId, "HELD", null);
        mvc.perform(get("/api/my/products/" + held).header("Authorization", auth(sellerToken)))
                .andExpect(jsonPath("$.coreLocked", is(true)));
        long busy = product(sellerId, "SELLING", null);
        order(busy, otherId, sellerId, "SHIPPING");
        mvc.perform(get("/api/my/products/" + busy).header("Authorization", auth(sellerToken)))
                .andExpect(jsonPath("$.coreLocked", is(true)));
    }

    @Test
    void aFreeProductCanBeEditedIncludingPriceCategoryAndImages() throws Exception {
        long id = product(sellerId, "SELLING", null);
        List<Long> before = imageIds(id);

        edit(sellerToken, id, "65000", toys, "KTX B", List.of(before.get(0)),
                new MockMultipartFile("images", "new.jpg", "image/jpeg", JPEG))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Sách đã sửa")))
                .andExpect(jsonPath("$.price", is(65000)))
                .andExpect(jsonPath("$.conditionLevel", is("LIKE_NEW")))
                .andExpect(jsonPath("$.pickupLocation", is("KTX B")))
                .andExpect(jsonPath("$.category.id", is(toys)))
                .andExpect(jsonPath("$.images", hasSize(2)))
                .andExpect(jsonPath("$.images[0].id", is(before.get(1).intValue())))
                .andExpect(jsonPath("$.images[0].sortOrder", is(1)))
                .andExpect(jsonPath("$.images[0].thumbnail", is(true)))
                .andExpect(jsonPath("$.images[1].sortOrder", is(2)))
                .andExpect(jsonPath("$.images[1].thumbnail", is(false)));

        Integer edited = jdbc.queryForObject("SELECT COUNT(*) FROM products WHERE id = ? AND edited_at IS NOT NULL", Integer.class, id);
        org.junit.jupiter.api.Assertions.assertEquals(1, edited);
    }

    @Test
    void aProductWithAnActiveOrderLocksPriceAndCoreInformationButNotPickupOrImages() throws Exception {
        long id = product(sellerId, "SELLING", null);
        order(id, otherId, sellerId, "PENDING");

        edit(sellerToken, id, "99000", books, "KTX A", List.of(), new MockMultipartFile("images", "n.jpg", "image/jpeg", JPEG))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", is("PRODUCT_LOCKED")));

        // Giữ nguyên các trường cốt lõi (khớp với dữ liệu gốc), chỉ đổi địa điểm và thêm ảnh.
        var request = MockMvcRequestBuilders.multipart("/api/my/products/" + id)
                .file(new MockMultipartFile("images", "n.jpg", "image/jpeg", JPEG))
                .param("name", "Sách cũ")
                .param("description", "Mô tả gốc")
                .param("price", "50000")
                .param("categoryId", String.valueOf(books))
                .param("conditionLevel", "GOOD")
                .param("pickupLocation", "Cổng trường");
        mvc.perform(request.header("Authorization", auth(sellerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pickupLocation", is("Cổng trường")))
                .andExpect(jsonPath("$.images", hasSize(3)))
                .andExpect(jsonPath("$.coreLocked", is(true)));
    }

    @Test
    void soldAndRemovedProductsCannotBeEdited() throws Exception {
        for (String state : new String[]{"SOLD", "REMOVED"}) {
            long id = product(sellerId, state, null);
            edit(sellerToken, id, "60000", books, "KTX", List.of(), new MockMultipartFile("images", "n.jpg", "image/jpeg", JPEG))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code", is("PRODUCT_NOT_EDITABLE")));
        }
    }

    @Test
    void editValidationMatchesPosting() throws Exception {
        long id = product(sellerId, "SELLING", null);
        List<Long> imgs = imageIds(id);
        edit(sellerToken, id, "0", books, "KTX", List.of())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code", is("INVALID_PRICE")));
        edit(sellerToken, id, "60000", inactive, "KTX", List.of())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code", is("CATEGORY_NOT_FOUND")));
        edit(sellerToken, id, "60000", books, "KTX", List.of(imgs.get(0), imgs.get(1)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code", is("NOT_ENOUGH_IMAGES")));
        edit(sellerToken, id, "60000", books, "KTX", List.of(999999L))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code", is("INVALID_REQUEST")));
        edit(sellerToken, id, "60000", books, "KTX", List.of(),
                new MockMultipartFile("images", "1.jpg", "image/jpeg", JPEG), new MockMultipartFile("images", "2.jpg", "image/jpeg", JPEG),
                new MockMultipartFile("images", "3.jpg", "image/jpeg", JPEG), new MockMultipartFile("images", "4.jpg", "image/jpeg", JPEG))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code", is("TOO_MANY_IMAGES")));
        edit(sellerToken, id, "60000", books, "KTX", List.of(),
                new MockMultipartFile("images", "virus.jpg", "image/jpeg", "not an image".getBytes()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code", is("INVALID_IMAGE_TYPE")));
        // Không có sửa nào được ghi khi có lỗi.
        String name = jdbc.queryForObject("SELECT name FROM products WHERE id = ?", String.class, id);
        org.junit.jupiter.api.Assertions.assertEquals("Sách cũ", name);
    }

    @Test
    void anUnchangedCategoryThatWasDeactivatedStillSavesAfterOtherChanges() throws Exception {
        long id = product(sellerId, "SELLING", null);
        jdbc.update("UPDATE categories SET is_active = FALSE WHERE id = ?", books);
        edit(sellerToken, id, "70000", books, "KTX", List.of()).andExpect(status().isOk());
    }
}
