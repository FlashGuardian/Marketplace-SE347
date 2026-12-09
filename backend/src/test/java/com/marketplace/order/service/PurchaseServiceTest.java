package com.marketplace.order.service;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.cart.model.CartItem;
import com.marketplace.cart.repository.CartItemRepository;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.PurchaseRequest;
import com.marketplace.order.model.PurchaseRequest.PurchaseSource;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.order.repository.PurchaseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** UC10: tách đơn theo người bán, Mua ngay, giữ hàng, chống đặt trùng (FR-001..FR-009, FR-021). */
@SpringBootTest
class PurchaseServiceTest {

    static final Timestamp T = Timestamp.valueOf(LocalDateTime.of(2026, 12, 1, 9, 0));

    @Autowired PurchaseService purchaseService;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired PurchaseRepository purchases;
    @Autowired OrderRepository orders;
    @Autowired CartItemRepository cartItems;

    @BeforeEach
    void setUpProductsTable() {
        jdbc.execute("DROP TABLE IF EXISTS products");
        jdbc.execute("CREATE TABLE products (id BIGINT AUTO_INCREMENT PRIMARY KEY, seller_id BIGINT NOT NULL, "
                + "category_id INT NOT NULL, name VARCHAR(200) NOT NULL, description VARCHAR(2000) NOT NULL, price DECIMAL(12,0) NOT NULL, "
                + "condition_level VARCHAR(20) NOT NULL, pickup_location VARCHAR(255), status VARCHAR(20) NOT NULL, "
                + "hidden_by VARCHAR(10), violation_reason VARCHAR(500), edited_at TIMESTAMP, "
                + "created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL)");
    }

    @Test
    void singleSellerPurchaseCreatesOnePartAndHoldsTheProduct() {
        long buyer = user("buyer-single");
        long seller = user("seller-single");
        long product = product(seller, "Sách A", 50000, "SELLING");

        PurchaseService.Result result = purchaseService.createPurchase(email("buyer-single"),
                request(PurchaseSource.BUY_NOW, product), key());

        assertThat(result.created()).isTrue();
        assertThat(result.response().parts()).hasSize(1);
        assertThat(result.response().totalAmount()).isEqualByComparingTo("50000");
        assertThat(result.response().parts().get(0).items().get(0).unitPrice()).isEqualByComparingTo("50000");
        assertThat(productStatus(product)).isEqualTo("HELD");
        assertThat(purchases.findByBuyerIdAndIdempotencyKey(buyer, lastKey)).isPresent();
    }

    @Test
    void twoSellersAreSplitIntoTwoPartsAndEachPartHoldsOnlyItsOwnProducts() {
        user("buyer-split");
        long sellerA = user("seller-split-a");
        long sellerB = user("seller-split-b");
        long productA = product(sellerA, "Đèn bàn", 150000, "SELLING");
        long productB = product(sellerB, "Tai nghe", 320000, "SELLING");

        PurchaseService.Result result = purchaseService.createPurchase(email("buyer-split"),
                request(PurchaseSource.CART, productA, productB), key());

        List<Order> parts = orders.findByPurchaseIdIn(List.of(result.response().id()));
        assertThat(parts).hasSize(2);
        assertThat(parts).extracting(Order::getSellerId).containsExactlyInAnyOrder(sellerA, sellerB);
        assertThat(result.response().totalAmount()).isEqualByComparingTo("470000");
        assertThat(productStatus(productA)).isEqualTo("HELD");
        assertThat(productStatus(productB)).isEqualTo("HELD");
    }

    @Test
    void cartSourceRemovesPurchasedItemsFromCartButBuyNowLeavesCartUntouched() {
        long buyer = user("buyer-cart");
        long seller = user("seller-cart");
        long inCart = product(seller, "Ghế cũ", 80000, "SELLING");
        long buyNow = product(seller, "Bàn cũ", 90000, "SELLING");
        cartItems.save(new CartItem(buyer, inCart));
        cartItems.save(new CartItem(buyer, buyNow));

        purchaseService.createPurchase(email("buyer-cart"), request(PurchaseSource.BUY_NOW, buyNow), key());
        assertThat(cartItems.findByUserIdAndProductId(buyer, inCart)).isPresent();

        purchaseService.createPurchase(email("buyer-cart"), request(PurchaseSource.CART, inCart), key());
        assertThat(cartItems.findByUserIdAndProductId(buyer, inCart)).isEmpty();
    }

    @Test
    void unavailableProductRejectsTheWholePurchaseAndHoldsNothing() {
        long buyer = user("buyer-stock");
        long seller = user("seller-stock");
        long available = product(seller, "Sách B", 40000, "SELLING");
        long hidden = product(seller, "Sách C", 60000, "HIDDEN");

        assertThatThrownBy(() -> purchaseService.createPurchase(email("buyer-stock"),
                request(PurchaseSource.CART, available, hidden), key()))
                .isInstanceOfSatisfying(PurchaseException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("PRODUCTS_UNAVAILABLE");
                    assertThat(exception.getProductIds()).containsExactly(hidden);
                });

        assertThat(productStatus(available)).isEqualTo("SELLING");
        assertThat(purchases.findAll()).noneMatch(p -> p.getBuyerId() == buyer);
    }

    @Test
    void ownProductIsRejected() {
        long seller = user("seller-own");
        long product = product(seller, "Sách tự bán", 30000, "SELLING");

        assertThatThrownBy(() -> purchaseService.createPurchase(email("seller-own"),
                request(PurchaseSource.BUY_NOW, product), key()))
                .isInstanceOfSatisfying(PurchaseException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("OWN_PRODUCT"));
    }

    @Test
    void sameKeyAndPayloadReturnsTheOriginalPurchaseWithoutNewHolds() {
        user("buyer-replay");
        long seller = user("seller-replay");
        long product = product(seller, "Xe đạp", 500000, "SELLING");
        String key = key();

        PurchaseService.Result first = purchaseService.createPurchase(email("buyer-replay"),
                request(PurchaseSource.BUY_NOW, product), key);
        PurchaseService.Result replayed = purchaseService.createPurchase(email("buyer-replay"),
                request(PurchaseSource.BUY_NOW, product), key);

        assertThat(first.created()).isTrue();
        assertThat(replayed.created()).isFalse();
        assertThat(replayed.response().id()).isEqualTo(first.response().id());
        assertThat(orders.findByPurchaseIdIn(List.of(first.response().id()))).hasSize(1);
    }

    @Test
    void sameKeyWithDifferentPayloadIsRejected() {
        user("buyer-reuse");
        long seller = user("seller-reuse");
        long first = product(seller, "Quạt", 100000, "SELLING");
        long second = product(seller, "Nồi", 200000, "SELLING");
        String key = key();
        purchaseService.createPurchase(email("buyer-reuse"), request(PurchaseSource.BUY_NOW, first), key);

        assertThatThrownBy(() -> purchaseService.createPurchase(email("buyer-reuse"),
                request(PurchaseSource.BUY_NOW, second), key))
                .isInstanceOfSatisfying(PurchaseException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("IDEMPOTENCY_KEY_REUSED"));
    }

    private String lastKey;

    private String key() {
        lastKey = UUID.randomUUID().toString();
        return lastKey;
    }

    private PurchaseRequest request(PurchaseSource source, long... productIds) {
        return new PurchaseRequest(source, java.util.Arrays.stream(productIds).boxed().toList(),
                "Người nhận", "0900000000", "Địa chỉ nhận", Order.DeliveryMethod.MEET, null);
    }

    private String email(String prefix) {
        return prefix + "@example.com";
    }

    private long user(String prefix) {
        String email = email(prefix);
        jdbc.update("DELETE FROM users WHERE email = ?", email);
        jdbc.update("INSERT INTO users (email, password_hash, full_name, phone, role, status) VALUES (?, 'x', ?, ?, 'USER', 'ACTIVE')",
                email, prefix, String.format("09%08d", System.nanoTime() % 100000000L));
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private long product(long seller, String name, int price, String status) {
        jdbc.update("INSERT INTO products (seller_id, category_id, name, description, price, condition_level, pickup_location, status, hidden_by, created_at, updated_at) "
                + "VALUES (?, 1, ?, 'Mô tả', ?, 'GOOD', 'KTX A', ?, NULL, ?, ?)", seller, name, price, status, T, T);
        return jdbc.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }

    private String productStatus(long productId) {
        return jdbc.queryForObject("SELECT status FROM products WHERE id = ?", String.class, productId);
    }
}
