package com.marketplace.product.repository;

import com.marketplace.product.dto.MyProductItem;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Truy vấn và cập nhật sản phẩm của chính người bán (UC07 chỉnh sửa, UC08 ẩn/hiện và danh sách "Sản phẩm của tôi"). */
@Repository
public class MyProductRepository {

    /** Dòng sản phẩm thuộc người bán, dùng để kiểm tra quyền và quy tắc nghiệp vụ. */
    public record OwnedProduct(long id, long sellerId, String name, String description, long price, int categoryId,
                               String categoryName, String conditionLevel, String pickupLocation, String status,
                               String hiddenBy, String violationReason) {
    }

    public record ImageRow(long id, String url, int sortOrder, boolean thumbnail) {
    }

    private static final String ACTIVE_ORDER_COUNT = """
            (SELECT COUNT(*) FROM order_items oi JOIN orders o ON o.id = oi.order_id
              WHERE oi.product_id = p.id AND o.status IN ('PENDING', 'CONFIRMED', 'SHIPPING'))
            """;

    private final JdbcClient jdbc;
    private final ProductWriteRepository writeRepository;

    public MyProductRepository(JdbcClient jdbc, ProductWriteRepository writeRepository) {
        this.jdbc = jdbc;
        this.writeRepository = writeRepository;
    }

    /** BR-01: chỉ trả về sản phẩm khi đúng là của người bán này. */
    public Optional<OwnedProduct> findOwned(long productId, long sellerId) {
        return jdbc.sql("""
                        SELECT p.id, p.seller_id, p.name, p.description, p.price, p.category_id, c.name AS category_name,
                               p.condition_level, p.pickup_location, p.status, p.hidden_by, p.violation_reason
                        FROM products p JOIN categories c ON c.id = p.category_id
                        WHERE p.id = :id AND p.seller_id = :sellerId
                        """)
                .param("id", productId)
                .param("sellerId", sellerId)
                .query((rs, row) -> new OwnedProduct(
                        rs.getLong("id"), rs.getLong("seller_id"), rs.getString("name"), rs.getString("description"),
                        rs.getLong("price"), rs.getInt("category_id"), rs.getString("category_name"),
                        rs.getString("condition_level"), rs.getString("pickup_location"), rs.getString("status"),
                        rs.getString("hidden_by"), rs.getString("violation_reason")))
                .optional();
    }

    /** BR-08: đơn đang xử lý là đơn Chờ xác nhận, Đã xác nhận hoặc Đang giao nhận. */
    public boolean hasActiveOrder(long productId) {
        Integer count = jdbc.sql("""
                        SELECT COUNT(*) FROM order_items oi JOIN orders o ON o.id = oi.order_id
                        WHERE oi.product_id = :id AND o.status IN ('PENDING', 'CONFIRMED', 'SHIPPING')
                        """)
                .param("id", productId)
                .query(Integer.class)
                .single();
        return count != null && count > 0;
    }

    public List<ImageRow> findImages(long productId) {
        return jdbc.sql("""
                        SELECT id, image_url, sort_order, is_thumbnail
                        FROM product_images WHERE product_id = :id ORDER BY sort_order ASC
                        """)
                .param("id", productId)
                .query((rs, row) -> new ImageRow(rs.getLong("id"), rs.getString("image_url"),
                        rs.getInt("sort_order"), rs.getBoolean("is_thumbnail")))
                .list();
    }

    public List<MyProductItem> findAll(long sellerId, String status) {
        String statusFilter = status == null ? "" : " AND p.status = :status";
        JdbcClient.StatementSpec spec = jdbc.sql("""
                        SELECT p.id, p.name, p.price, p.status, p.hidden_by, p.violation_reason, p.condition_level,
                               p.created_at, p.edited_at, c.name AS category_name,
                               (SELECT pi.image_url FROM product_images pi WHERE pi.product_id = p.id
                                 ORDER BY pi.is_thumbnail DESC, pi.sort_order ASC LIMIT 1) AS thumbnail_url,
                               """ + ACTIVE_ORDER_COUNT + """
                               AS active_orders
                        FROM products p JOIN categories c ON c.id = p.category_id
                        WHERE p.seller_id = :sellerId""" + statusFilter + """

                        ORDER BY p.created_at DESC, p.id DESC
                        LIMIT 200
                        """)
                .param("sellerId", sellerId);
        if (status != null) {
            spec = spec.param("status", status);
        }
        return spec.query((rs, row) -> toItem(rs)).list();
    }

    public Optional<MyProductItem> findItem(long productId, long sellerId) {
        return jdbc.sql("""
                        SELECT p.id, p.name, p.price, p.status, p.hidden_by, p.violation_reason, p.condition_level,
                               p.created_at, p.edited_at, c.name AS category_name,
                               (SELECT pi.image_url FROM product_images pi WHERE pi.product_id = p.id
                                 ORDER BY pi.is_thumbnail DESC, pi.sort_order ASC LIMIT 1) AS thumbnail_url,
                               """ + ACTIVE_ORDER_COUNT + """
                               AS active_orders
                        FROM products p JOIN categories c ON c.id = p.category_id
                        WHERE p.id = :id AND p.seller_id = :sellerId
                        """)
                .param("id", productId)
                .param("sellerId", sellerId)
                .query((rs, row) -> toItem(rs))
                .optional();
    }

    private static MyProductItem toItem(java.sql.ResultSet rs) throws java.sql.SQLException {
        String status = rs.getString("status");
        String hiddenBy = rs.getString("hidden_by");
        boolean activeOrder = rs.getInt("active_orders") > 0;
        Timestamp edited = rs.getTimestamp("edited_at");
        boolean canEdit = "SELLING".equals(status) || "HELD".equals(status) || "HIDDEN".equals(status);
        boolean canHide = "SELLING".equals(status) && !activeOrder;
        boolean canShow = "HIDDEN".equals(status) && (hiddenBy == null || "SELLER".equals(hiddenBy));
        return new MyProductItem(rs.getLong("id"), rs.getString("name"), rs.getLong("price"), status, hiddenBy,
                rs.getString("violation_reason"), rs.getString("condition_level"), rs.getString("category_name"),
                rs.getString("thumbnail_url"), rs.getTimestamp("created_at").toLocalDateTime(),
                edited == null ? null : edited.toLocalDateTime(), activeOrder, canEdit, canHide, canShow);
    }

    /** UC08: đổi trạng thái hiển thị. hiddenBy = SELLER khi người bán ẩn, null khi hiện lại. */
    public void updateStatus(long productId, String status, String hiddenBy) {
        jdbc.sql("UPDATE products SET status = :status, hidden_by = :hiddenBy, updated_at = :now WHERE id = :id")
                .param("status", status)
                .param("hiddenBy", hiddenBy)
                .param("now", LocalDateTime.now())
                .param("id", productId)
                .update();
    }

    /**
     * UC07: cập nhật thông tin và ảnh trong một giao dịch. Thứ tự xóa, xếp lại, thêm giúp không vi phạm ràng buộc
     * duy nhất (product_id, sort_order): sau khi xóa, các ảnh còn lại dồn về 1..k theo thứ tự tăng dần rồi mới thêm ảnh mới.
     */
    @Transactional
    public void applyEdit(long productId, String name, String description, long price, int categoryId,
                          String conditionLevel, String pickupLocation, List<Long> removeImageIds,
                          List<ImageRow> remaining, List<String> newImageUrls) {
        LocalDateTime now = LocalDateTime.now();
        jdbc.sql("""
                        UPDATE products SET name = :name, description = :description, price = :price,
                               category_id = :categoryId, condition_level = :conditionLevel,
                               pickup_location = :pickupLocation, edited_at = :now, updated_at = :now
                        WHERE id = :id
                        """)
                .param("name", name)
                .param("description", description)
                .param("price", price)
                .param("categoryId", categoryId)
                .param("conditionLevel", conditionLevel)
                .param("pickupLocation", pickupLocation)
                .param("now", now)
                .param("id", productId)
                .update();

        if (!removeImageIds.isEmpty()) {
            jdbc.sql("DELETE FROM product_images WHERE product_id = :productId AND id IN (:ids)")
                    .param("productId", productId)
                    .param("ids", removeImageIds)
                    .update();
        }
        for (int i = 0; i < remaining.size(); i++) {
            ImageRow image = remaining.get(i);
            if (image.sortOrder() != i + 1) {
                jdbc.sql("UPDATE product_images SET sort_order = :sortOrder WHERE id = :id")
                        .param("sortOrder", i + 1)
                        .param("id", image.id())
                        .update();
            }
        }
        for (int j = 0; j < newImageUrls.size(); j++) {
            writeRepository.insertImage(productId, newImageUrls.get(j), remaining.size() + j + 1, false);
        }
        // Ảnh đầu tiên luôn là ảnh đại diện.
        jdbc.sql("UPDATE product_images SET is_thumbnail = CASE WHEN sort_order = 1 THEN TRUE ELSE FALSE END WHERE product_id = :id")
                .param("id", productId)
                .update();
    }
}
