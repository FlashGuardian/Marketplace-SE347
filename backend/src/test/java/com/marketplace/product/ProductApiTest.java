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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** UC06 đăng bán và UC05 chi tiết sản phẩm qua HTTP. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "app.upload.dir=target/test-uploads")
class ProductApiTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired JwtService jwt;

    String sellerToken;
    String lockedToken;
    long sellerId;
    long lockedId;
    int activeCategory;
    int inactiveCategory;

    @BeforeEach
    void setUp() {
        // Bảng products có thể đã được Hibernate tạo từ entity Product (chỉ vài cột) nên tạo lại đủ cột.
        jdbc.execute("DROP TABLE IF EXISTS products");
        jdbc.execute("CREATE TABLE IF NOT EXISTS categories (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(100) NOT NULL, "
                + "description VARCHAR(500), is_active BOOLEAN NOT NULL, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL)");
        jdbc.execute("CREATE TABLE products (id BIGINT AUTO_INCREMENT PRIMARY KEY, seller_id BIGINT NOT NULL, "
                + "category_id INT NOT NULL, name VARCHAR(200) NOT NULL, description VARCHAR(2000) NOT NULL, price DECIMAL(12,0) NOT NULL, "
                + "condition_level VARCHAR(20) NOT NULL, pickup_location VARCHAR(255), status VARCHAR(20) NOT NULL, "
                + "created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS product_images (id BIGINT AUTO_INCREMENT PRIMARY KEY, product_id BIGINT NOT NULL, "
                + "image_url VARCHAR(500) NOT NULL, sort_order TINYINT NOT NULL, is_thumbnail BOOLEAN NOT NULL, created_at TIMESTAMP NOT NULL)");
        jdbc.update("DELETE FROM product_images");
        jdbc.update("DELETE FROM categories");

        sellerId = user("uc06.seller@example.com", "0933000001", "ACTIVE");
        lockedId = user("uc06.locked@example.com", "0933000002", "LOCKED");
        sellerToken = token("uc06.seller@example.com");
        lockedToken = token("uc06.locked@example.com");
        activeCategory = category("Sách UC06", true);
        inactiveCategory = category("Ngừng UC06", false);
    }

    long user(String email, String phone, String status) {
        jdbc.update("DELETE FROM users WHERE email = ?", email);
        jdbc.update("INSERT INTO users (email, password_hash, full_name, phone, role, status) VALUES (?, 'x', 'Người bán UC06', ?, 'USER', ?)",
                email, phone, status);
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    String token(String email) {
        User user = users.findByEmail(email).orElseThrow();
        return jwt.generateAccessToken(user);
    }

    int category(String name, boolean active) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.of(2026, 11, 1, 8, 0));
        jdbc.update("INSERT INTO categories (name, is_active, created_at, updated_at) VALUES (?, ?, ?, ?)", name, active, now, now);
        return jdbc.queryForObject("SELECT id FROM categories WHERE name = ?", Integer.class, name);
    }

    MockMultipartFile jpeg(String name) {
        return new MockMultipartFile("images", name, "image/jpeg", JPEG);
    }

    MockMultipartFile png(String name) {
        return new MockMultipartFile("images", name, "image/png", PNG);
    }

    ResultActions post(String token, int categoryId, String price, MockMultipartFile... files) throws Exception {
        MockMultipartHttpServletRequestBuilder request = MockMvcRequestBuilders.multipart("/api/products");
        for (MockMultipartFile file : files) {
            request.file(file);
        }
        request.param("name", "Giáo trình Giải tích")
                .param("description", "Còn mới 90%")
                .param("price", price)
                .param("categoryId", String.valueOf(categoryId))
                .param("conditionLevel", "GOOD")
                .param("pickupLocation", "KTX khu B");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(request);
    }

    long insertProduct(long seller, String status) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.of(2026, 11, 2, 9, 0));
        jdbc.update("INSERT INTO products (seller_id, category_id, name, description, price, condition_level, status, created_at, updated_at) "
                + "VALUES (?, ?, 'Sp seed', 'mô tả', 50000, 'GOOD', ?, ?, ?)", seller, activeCategory, status, now, now);
        return jdbc.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }

    @Test
    void postingRequiresLogin() throws Exception {
        post(null, activeCategory, "100000", jpeg("a.jpg")).andExpect(status().isUnauthorized());
    }

    @Test
    void anActiveSellerCanPostAndTheProductShowsInDetailAndList() throws Exception {
        String body = post(sellerToken, activeCategory, "150000", jpeg("a.jpg"), png("b.png"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("SELLING")))
                .andExpect(jsonPath("$.imageUrls", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mvc.perform(get("/api/products/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Giáo trình Giải tích")))
                .andExpect(jsonPath("$.price", is(150000)))
                .andExpect(jsonPath("$.status", is("SELLING")))
                .andExpect(jsonPath("$.category.id", is(activeCategory)))
                .andExpect(jsonPath("$.seller.id", is((int) sellerId)))
                .andExpect(jsonPath("$.images", hasSize(2)))
                .andExpect(jsonPath("$.images[0].thumbnail", is(true)))
                .andExpect(jsonPath("$.images[1].thumbnail", is(false)))
                .andExpect(jsonPath("$.seller.email").doesNotExist())
                .andExpect(jsonPath("$.seller.phone").doesNotExist());

        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id", is((int) id)))
                .andExpect(jsonPath("$.items[0].thumbnailUrl", containsString("/uploads/products/")));
    }

    @Test
    void thePriceMustBePositive() throws Exception {
        post(sellerToken, activeCategory, "0", jpeg("a.jpg"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("INVALID_PRICE")));
        post(sellerToken, activeCategory, "-5", jpeg("a.jpg"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("INVALID_PRICE")));
        post(sellerToken, activeCategory, "abc", jpeg("a.jpg"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("INVALID_REQUEST")));
    }

    @Test
    void aMissingOrInactiveCategoryIsRejected() throws Exception {
        post(sellerToken, inactiveCategory, "100000", jpeg("a.jpg"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("CATEGORY_NOT_FOUND")));
        post(sellerToken, 999999, "100000", jpeg("a.jpg"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("CATEGORY_NOT_FOUND")));
    }

    @Test
    void atLeastOneAndAtMostFiveImagesAreRequired() throws Exception {
        post(sellerToken, activeCategory, "100000")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("NOT_ENOUGH_IMAGES")));
        post(sellerToken, activeCategory, "100000", jpeg("1.jpg"), jpeg("2.jpg"), jpeg("3.jpg"), jpeg("4.jpg"), jpeg("5.jpg"), jpeg("6.jpg"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("TOO_MANY_IMAGES")));
        post(sellerToken, activeCategory, "100000", jpeg("1.jpg"), jpeg("2.jpg"), jpeg("3.jpg"), jpeg("4.jpg"), jpeg("5.jpg"))
                .andExpect(status().isCreated());
    }

    @Test
    void onlyRealJpegOrPngFilesAreAccepted() throws Exception {
        MockMultipartFile fake = new MockMultipartFile("images", "virus.jpg", "image/jpeg", "not an image".getBytes());
        post(sellerToken, activeCategory, "100000", fake)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("INVALID_IMAGE_TYPE")));
        MockMultipartFile gif = new MockMultipartFile("images", "a.gif", "image/gif", "GIF89a......".getBytes());
        post(sellerToken, activeCategory, "100000", gif)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("INVALID_IMAGE_TYPE")));
    }

    @Test
    void anImageOverFiveMegabytesIsRejected() throws Exception {
        byte[] big = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(JPEG, 0, big, 0, JPEG.length);
        post(sellerToken, activeCategory, "100000", new MockMultipartFile("images", "big.jpg", "image/jpeg", big))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("IMAGE_TOO_LARGE")));
    }

    @Test
    void aLockedAccountCannotPost() throws Exception {
        post(lockedToken, activeCategory, "100000", jpeg("a.jpg")).andExpect(status().isForbidden());
    }

    @Test
    void detailShowsSellingAndHeldButNotHiddenSoldRemovedOrLockedSellers() throws Exception {
        long selling = insertProduct(sellerId, "SELLING");
        long held = insertProduct(sellerId, "HELD");
        mvc.perform(get("/api/products/" + selling)).andExpect(status().isOk());
        mvc.perform(get("/api/products/" + held)).andExpect(status().isOk()).andExpect(jsonPath("$.status", is("HELD")));
        for (String hidden : new String[]{"HIDDEN", "SOLD", "REMOVED"}) {
            long id = insertProduct(sellerId, hidden);
            mvc.perform(get("/api/products/" + id))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code", is("PRODUCT_NOT_FOUND")));
        }
        long ofLocked = insertProduct(lockedId, "SELLING");
        mvc.perform(get("/api/products/" + ofLocked)).andExpect(status().isNotFound());
        mvc.perform(get("/api/products/999999")).andExpect(status().isNotFound());
    }

    @Test
    void searchStillWorksAlongsideTheDetailEndpoint() throws Exception {
        insertProduct(sellerId, "SELLING");
        mvc.perform(get("/api/products/search").param("q", "seed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", not(hasSize(0))));
    }
}
