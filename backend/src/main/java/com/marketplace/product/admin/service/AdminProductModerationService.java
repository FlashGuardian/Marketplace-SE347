package com.marketplace.product.admin.service;

import com.marketplace.product.admin.dto.AdminProductItem;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
public class AdminProductModerationService {
    private final JdbcClient jdbc;
    public AdminProductModerationService(JdbcClient jdbc) { this.jdbc = jdbc; }

    public List<AdminProductItem> list(String status, String keyword) {
        if (status != null && !status.isBlank() && !List.of("SELLING", "HELD", "SOLD", "HIDDEN", "REMOVED").contains(status))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trạng thái sản phẩm không hợp lệ.");
        StringBuilder sql = new StringBuilder("""
            SELECT p.id, p.name, p.price, p.status, p.seller_id, u.full_name AS seller_name, c.name AS category_name,
                   (SELECT pi.image_url FROM product_images pi WHERE pi.product_id=p.id ORDER BY pi.is_thumbnail DESC, pi.sort_order LIMIT 1) AS thumbnail_url,
                   p.created_at, p.violation_reason
            FROM products p JOIN users u ON u.id=p.seller_id JOIN categories c ON c.id=p.category_id
            WHERE 1=1
            """);
        if (status != null && !status.isBlank()) sql.append(" AND p.status=:status");
        if (keyword != null && !keyword.isBlank()) sql.append(" AND (p.name LIKE CONCAT('%', :keyword, '%') OR u.full_name LIKE CONCAT('%', :keyword, '%'))");
        sql.append(" ORDER BY p.created_at DESC, p.id DESC LIMIT 300");
        var query = jdbc.sql(sql.toString());
        if (status != null && !status.isBlank()) query = query.param("status", status);
        if (keyword != null && !keyword.isBlank()) query = query.param("keyword", keyword.trim());
        return query.query((rs, row) -> new AdminProductItem(rs.getLong("id"), rs.getString("name"), rs.getLong("price"),
                rs.getString("status"), rs.getLong("seller_id"), rs.getString("seller_name"), rs.getString("category_name"),
                rs.getString("thumbnail_url"), rs.getTimestamp("created_at").toLocalDateTime(), rs.getString("violation_reason"))).list();
    }

    @Transactional
    public void hide(long id, String reason) { update(id, "HIDDEN", reason); }
    @Transactional
    public void remove(long id, String reason) { update(id, "REMOVED", reason); }

    private void update(long id, String status, String reason) {
        String clean = reason == null ? "" : reason.trim();
        if (clean.isEmpty() || clean.length() > 500)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lý do xử lý bắt buộc và tối đa 500 ký tự.");
        String current = jdbc.sql("SELECT status FROM products WHERE id=:id")
                .param("id", id).query(String.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm."));
        if ("REMOVED".equals(current))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sản phẩm đã bị gỡ.");
        jdbc.sql("UPDATE products SET status=:status, hidden_by='ADMIN', violation_reason=:reason, updated_at=CURRENT_TIMESTAMP WHERE id=:id")
                .param("status", status).param("reason", clean).param("id", id).update();
    }
}
