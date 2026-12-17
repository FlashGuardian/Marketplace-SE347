package com.marketplace.review.repository;

import com.marketplace.review.dto.MyReview;
import com.marketplace.review.dto.ReviewItem;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** SQL cho bảng reviews và cột điểm trung bình trong users. Mọi giá trị đều là tham số. */
@Repository
public class ReviewRepository {

    private final JdbcClient jdbc;

    public ReviewRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public long insert(Long orderId, Long reviewerId, Long revieweeId, int rating, String comment) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO reviews (order_id, reviewer_id, reviewee_id, rating, comment, created_at)
                        VALUES (:orderId, :reviewerId, :revieweeId, :rating, :comment, CURRENT_TIMESTAMP)
                        """)
                .param("orderId", orderId)
                .param("reviewerId", reviewerId)
                .param("revieweeId", revieweeId)
                .param("rating", rating)
                .param("comment", comment)
                .update(keys, "id");
        return keys.getKey().longValue();
    }

    public boolean exists(Long orderId, Long reviewerId) {
        return jdbc.sql("SELECT COUNT(*) FROM reviews WHERE order_id = :orderId AND reviewer_id = :reviewerId")
                .param("orderId", orderId)
                .param("reviewerId", reviewerId)
                .query(Long.class)
                .single() > 0;
    }

    public Optional<MyReview> findMine(Long orderId, Long reviewerId) {
        return jdbc.sql("SELECT rating, comment, created_at FROM reviews WHERE order_id = :orderId AND reviewer_id = :reviewerId")
                .param("orderId", orderId)
                .param("reviewerId", reviewerId)
                .query((rs, row) -> new MyReview(rs.getInt("rating"), rs.getString("comment"),
                        rs.getTimestamp("created_at").toLocalDateTime()))
                .optional();
    }

    public long countFor(Long userId) {
        return jdbc.sql("SELECT COUNT(*) FROM reviews WHERE reviewee_id = :userId")
                .param("userId", userId)
                .query(Long.class)
                .single();
    }

    public double averageFor(Long userId) {
        return jdbc.sql("SELECT COALESCE(ROUND(AVG(rating), 2), 0) FROM reviews WHERE reviewee_id = :userId")
                .param("userId", userId)
                .query(Double.class)
                .single();
    }

    /** Mới nhất trước; kèm id và họ tên người đánh giá. */
    public List<ReviewItem> listFor(Long userId, int limit, int offset) {
        return jdbc.sql("""
                        SELECT r.rating, r.comment, r.created_at, u.id AS reviewer_id, u.full_name
                        FROM reviews r
                        JOIN users u ON u.id = r.reviewer_id
                        WHERE r.reviewee_id = :userId
                        ORDER BY r.created_at DESC, r.id DESC
                        LIMIT :limit OFFSET :offset
                        """)
                .param("userId", userId)
                .param("limit", limit)
                .param("offset", offset)
                .query((rs, row) -> new ReviewItem(
                        rs.getInt("rating"),
                        rs.getString("comment"),
                        new ReviewItem.Reviewer(rs.getLong("reviewer_id"), rs.getString("full_name")),
                        rs.getTimestamp("created_at").toLocalDateTime()))
                .list();
    }

    /** Tính lại điểm trung bình và số đánh giá của một người từ bảng reviews (FR-06.06). */
    public void refreshRating(Long userId) {
        jdbc.sql("""
                        UPDATE users
                        SET rating_count = (SELECT COUNT(*) FROM reviews WHERE reviewee_id = :userId),
                            rating_avg = (SELECT COALESCE(ROUND(AVG(rating), 2), 0) FROM reviews WHERE reviewee_id = :userId)
                        WHERE id = :userId
                        """)
                .param("userId", userId)
                .update();
    }
}
