package com.marketplace.review.service;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderStatus;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.review.dto.CreateReviewRequest;
import com.marketplace.review.dto.CreatedReview;
import com.marketplace.review.dto.MyReview;
import com.marketplace.review.dto.ReviewItem;
import com.marketplace.review.dto.UserReviewsPage;
import com.marketplace.review.repository.ReviewRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** UC16 Đánh giá giao dịch: hai bên của đơn đã hoàn thành đánh giá nhau một lần, trong vòng 7 ngày. */
@Service
public class ReviewService {

    public static final int REVIEW_WINDOW_DAYS = 7;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 50;
    static final int MAX_COMMENT_LENGTH = 500;

    private final ReviewRepository reviews;
    private final OrderRepository orders;
    private final UserRepository users;

    public ReviewService(ReviewRepository reviews, OrderRepository orders, UserRepository users) {
        this.reviews = reviews;
        this.orders = orders;
        this.users = users;
    }

    /** UC16.1: người được đánh giá là bên còn lại của đơn; cập nhật điểm trung bình của người đó. */
    @Transactional
    public CreatedReview create(String email, Long orderId, CreateReviewRequest request) {
        Long reviewerId = userId(email);
        int rating = rating(request.rating());
        String comment = comment(request.comment());

        Order order = orders.findById(orderId).orElseThrow(ReviewException::orderNotFound);
        Long revieweeId = counterpart(order, reviewerId);
        if (order.getStatus() != OrderStatus.COMPLETED) {
            throw ReviewException.orderNotCompleted();
        }
        LocalDateTime completedAt = order.getCompletedAt();
        if (completedAt != null && completedAt.plusDays(REVIEW_WINDOW_DAYS).isBefore(LocalDateTime.now())) {
            throw ReviewException.reviewExpired();
        }
        if (reviews.exists(orderId, reviewerId)) {
            throw ReviewException.alreadyReviewed();
        }
        long id;
        try {
            id = reviews.insert(orderId, reviewerId, revieweeId, rating, comment);
        } catch (DataIntegrityViolationException e) {
            // Hai yêu cầu gửi cùng lúc: ràng buộc UNIQUE (order_id, reviewer_id) chặn bản thứ hai.
            throw ReviewException.alreadyReviewed();
        }
        reviews.refreshRating(revieweeId);
        return new CreatedReview(id);
    }

    /** UC16.2: đánh giá mình đã gửi cho đơn; 404 NOT_REVIEWED nếu chưa. */
    @Transactional(readOnly = true)
    public MyReview mine(String email, Long orderId) {
        Long reviewerId = userId(email);
        Order order = orders.findById(orderId).orElseThrow(ReviewException::orderNotFound);
        counterpart(order, reviewerId);
        return reviews.findMine(orderId, reviewerId).orElseThrow(ReviewException::notReviewed);
    }

    /** UC16.3: đánh giá một người nhận được, công khai, mới nhất trước. */
    @Transactional(readOnly = true)
    public UserReviewsPage forUser(Long userId, Integer page, Integer size) {
        int pageNumber = page == null ? 1 : page;
        int pageSize = size == null ? DEFAULT_SIZE : size;
        if (pageNumber < 1 || pageSize < 1 || pageSize > MAX_SIZE) {
            throw ReviewException.invalidPagination();
        }
        if (!users.existsById(userId)) {
            throw ReviewException.userNotFound();
        }
        long total = reviews.countFor(userId);
        long offset = (long) (pageNumber - 1) * pageSize;
        List<ReviewItem> items = offset >= total ? List.of() : reviews.listFor(userId, pageSize, (int) offset);
        int totalPages = (int) ((total + pageSize - 1) / pageSize);
        return new UserReviewsPage(items, reviews.averageFor(userId), total, pageNumber, pageSize, total, totalPages);
    }

    private Long userId(String email) {
        return users.findByEmail(email).map(User::getId).orElseThrow();
    }

    /** Bên còn lại của đơn; 403 NOT_ORDER_PARTY nếu người dùng không thuộc đơn. */
    private static Long counterpart(Order order, Long userId) {
        if (userId.equals(order.getBuyerId())) {
            return order.getSellerId();
        }
        if (userId.equals(order.getSellerId())) {
            return order.getBuyerId();
        }
        throw ReviewException.notOrderParty();
    }

    private static int rating(BigDecimal value) {
        if (value == null || value.stripTrailingZeros().scale() > 0
                || value.compareTo(BigDecimal.ONE) < 0 || value.compareTo(BigDecimal.valueOf(5)) > 0) {
            throw ReviewException.ratingRequired();
        }
        return value.intValueExact();
    }

    /** Nhận xét không bắt buộc: bỏ khoảng trắng hai đầu, rỗng thì lưu NULL. */
    private static String comment(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_COMMENT_LENGTH) {
            throw ReviewException.commentTooLong();
        }
        return trimmed;
    }
}
