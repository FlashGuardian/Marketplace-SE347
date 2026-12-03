package com.marketplace.product.repository;

import com.marketplace.product.dto.ProductDetailResponse;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Ghi (UC06) và đọc chi tiết (UC05) sản phẩm bằng SQL trực tiếp, cùng cách làm với CatalogRepository của UC03/UC04,
 * nên không phụ thuộc entity Product (entity đó chỉ có vài cột phục vụ giỏ hàng).
 */
@Repository
public class ProductWriteRepository {

    private final JdbcClient jdbc;

    public ProductWriteRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** BR-10: chỉ danh mục đang hoạt động mới được chọn khi đăng bán. */
    public boolean isActiveCategory(int categoryId) {
        Integer count = jdbc.sql("SELECT COUNT(*) FROM categories WHERE id = :id AND is_active = TRUE")
                .param("id", categoryId)
                .query(Integer.class)
                .single();
        return count != null && count > 0;
    }

    /** Ghi products và product_images trong một giao dịch: lỗi ở bất kỳ ảnh nào thì không còn sản phẩm dở dang. */
    @Transactional
    public long insertProductWithImages(long sellerId, int categoryId, String name, String description, long price,
                                        String conditionLevel, String pickupLocation, List<String> imageUrls,
                                        int thumbnailIndex) {
        long productId = insertProduct(sellerId, categoryId, name, description, price, conditionLevel, pickupLocation);
        for (int i = 0; i < imageUrls.size(); i++) {
            insertImage(productId, imageUrls.get(i), i + 1, i == thumbnailIndex);
        }
        return productId;
    }

    public long insertProduct(long sellerId, int categoryId, String name, String description, long price,
                              String conditionLevel, String pickupLocation) {
        KeyHolder keys = new GeneratedKeyHolder();
        LocalDateTime now = LocalDateTime.now();
        jdbc.sql("""
                        INSERT INTO products (seller_id, category_id, name, description, price, condition_level,
                                              pickup_location, status, created_at, updated_at)
                        VALUES (:sellerId, :categoryId, :name, :description, :price, :conditionLevel,
                                :pickupLocation, 'SELLING', :now, :now)
                        """)
                .param("sellerId", sellerId)
                .param("categoryId", categoryId)
                .param("name", name)
                .param("description", description)
                .param("price", price)
                .param("conditionLevel", conditionLevel)
                .param("pickupLocation", pickupLocation)
                .param("now", now)
                .update(keys);
        Number key = keys.getKey();
        if (key == null) {
            throw new IllegalStateException("Không lấy được id sản phẩm vừa tạo.");
        }
        return key.longValue();
    }

    public void insertImage(long productId, String imageUrl, int sortOrder, boolean thumbnail) {
        jdbc.sql("""
                        INSERT INTO product_images (product_id, image_url, sort_order, is_thumbnail, created_at)
                        VALUES (:productId, :url, :sortOrder, :thumbnail, :now)
                        """)
                .param("productId", productId)
                .param("url", imageUrl)
                .param("sortOrder", sortOrder)
                .param("thumbnail", thumbnail)
                .param("now", LocalDateTime.now())
                .update();
    }

    /** QĐ-05 và QĐ-03: chỉ sản phẩm Đang bán hoặc Đang giữ của người bán đang hoạt động mới xem được công khai. */
    public Optional<ProductDetailResponse> findPublicDetail(long productId) {
        Optional<ProductDetailResponse> product = jdbc.sql("""
                        SELECT p.id, p.name, p.description, p.price, p.condition_level, p.pickup_location, p.status,
                               p.created_at, c.id AS category_id, c.name AS category_name,
                               u.id AS seller_id, u.full_name AS seller_name
                        FROM products p
                        JOIN users u ON u.id = p.seller_id
                        JOIN categories c ON c.id = p.category_id
                        WHERE p.id = :id AND p.status IN ('SELLING', 'HELD') AND u.status = 'ACTIVE'
                        """)
                .param("id", productId)
                .query((rs, row) -> new ProductDetailResponse(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getString("description"),
                        rs.getLong("price"),
                        rs.getString("condition_level"),
                        rs.getString("pickup_location"),
                        rs.getString("status"),
                        rs.getTimestamp("created_at").toLocalDateTime(),
                        new ProductDetailResponse.Category(rs.getInt("category_id"), rs.getString("category_name")),
                        new ProductDetailResponse.Seller(rs.getLong("seller_id"), rs.getString("seller_name")),
                        List.of()))
                .optional();
        return product.map(p -> new ProductDetailResponse(p.id(), p.name(), p.description(), p.price(),
                p.conditionLevel(), p.pickupLocation(), p.status(), p.createdAt(), p.category(), p.seller(),
                findImages(productId)));
    }

    private List<ProductDetailResponse.Image> findImages(long productId) {
        return jdbc.sql("""
                        SELECT id, image_url, sort_order, is_thumbnail
                        FROM product_images WHERE product_id = :id ORDER BY sort_order ASC
                        """)
                .param("id", productId)
                .query((rs, row) -> new ProductDetailResponse.Image(
                        rs.getLong("id"),
                        rs.getString("image_url"),
                        rs.getInt("sort_order"),
                        rs.getBoolean("is_thumbnail")))
                .list();
    }
}
