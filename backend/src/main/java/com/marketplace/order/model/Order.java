package com.marketplace.order.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "order_code", nullable = false, unique = true, length = 20)
    private String orderCode;

    @Column(name = "buyer_id", nullable = false)
    private Long buyerId;

    @Column(name = "seller_id", nullable = false)
    private Long sellerId;

    // DB NOT NULL (migration 002). Nullable mapping keeps helpers that save orders without a purchase working.
    @Column(name = "purchase_id")
    private Long purchaseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(name = "receiver_name", nullable = false, length = 100)
    private String receiverName;

    @Column(name = "receiver_phone", nullable = false, length = 15)
    private String receiverPhone;

    @Column(name = "receiver_address", nullable = false, length = 255)
    private String receiverAddress;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_method", nullable = false)
    private DeliveryMethod deliveryMethod;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 0)
    private BigDecimal totalAmount;

    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancel_source")
    private CancelSource cancelSource;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Order() {
    }

    public Order(
            String orderCode,
            Long buyerId,
            Long sellerId,
            String receiverName,
            String receiverPhone,
            String receiverAddress,
            DeliveryMethod deliveryMethod,
            BigDecimal totalAmount,
            LocalDateTime expiresAt
    ) {
        this(null, orderCode, buyerId, sellerId, receiverName, receiverPhone, receiverAddress,
                deliveryMethod, totalAmount, expiresAt);
    }

    public Order(
            Long purchaseId,
            String orderCode,
            Long buyerId,
            Long sellerId,
            String receiverName,
            String receiverPhone,
            String receiverAddress,
            DeliveryMethod deliveryMethod,
            BigDecimal totalAmount,
            LocalDateTime expiresAt
    ) {
        this.purchaseId = purchaseId;
        this.orderCode = orderCode;
        this.buyerId = buyerId;
        this.sellerId = sellerId;
        this.receiverName = receiverName;
        this.receiverPhone = receiverPhone;
        this.receiverAddress = receiverAddress;
        this.deliveryMethod = deliveryMethod;
        this.totalAmount = totalAmount;
        this.expiresAt = expiresAt;
    }

    @PrePersist
    private void setCreationTimestamps() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    private void setUpdatedTimestamp() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getPurchaseId() {
        return purchaseId;
    }

    public String getOrderCode() {
        return orderCode;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Long getBuyerId() {
        return buyerId;
    }

    public Long getSellerId() {
        return sellerId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public CancelSource getCancelSource() {
        return cancelSource;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void transitionTo(OrderStatus status, Long actorUserId, String reason, LocalDateTime changedAt) {
        this.status = status;
        if (status == OrderStatus.CONFIRMED) {
            confirmedAt = changedAt;
        } else if (status == OrderStatus.COMPLETED) {
            completedAt = changedAt;
        } else if (status == OrderStatus.REJECTED) {
            rejectReason = reason;
        } else if (status == OrderStatus.CANCELLED) {
            cancelReason = reason;
            cancelledAt = changedAt;
            cancelSource = actorUserId == null
                    ? CancelSource.SYSTEM
                    : actorUserId.equals(buyerId) ? CancelSource.BUYER : CancelSource.SELLER;
        }
    }

    public enum DeliveryMethod {
        MEET,
        SELLER_DELIVERS
    }

    public enum CancelSource {
        BUYER,
        SELLER,
        SYSTEM,
        ADMIN
    }
}
