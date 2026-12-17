package com.marketplace.review.controller;

import com.marketplace.review.dto.CreateReviewRequest;
import com.marketplace.review.dto.CreatedReview;
import com.marketplace.review.dto.MyReview;
import com.marketplace.review.dto.UserReviewsPage;
import com.marketplace.review.service.ReviewException;
import com.marketplace.review.service.ReviewService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** UC16: gửi đánh giá và xem đánh giá của mình (cần đăng nhập); xem đánh giá của một người (công khai). */
@RestController
@RequestMapping("/api")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/orders/{id}/reviews")
    public ResponseEntity<CreatedReview> create(
            Authentication authentication, @PathVariable Long id, @RequestBody CreateReviewRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewService.create(email(authentication), id, request));
    }

    @GetMapping("/orders/{id}/reviews/mine")
    public ResponseEntity<MyReview> mine(Authentication authentication, @PathVariable Long id) {
        return ResponseEntity.ok(reviewService.mine(email(authentication), id));
    }

    @GetMapping("/users/{id}/reviews")
    public ResponseEntity<UserReviewsPage> forUser(
            @PathVariable Long id,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        return ResponseEntity.ok(reviewService.forUser(id, page, size));
    }

    /** Hai API đầu cần đăng nhập; thiếu hoặc sai token thì trả 401 theo tài liệu. */
    private static String email(Authentication authentication) {
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken || !authentication.isAuthenticated()) {
            throw ReviewException.unauthorized();
        }
        return authentication.getName();
    }
}
