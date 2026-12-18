package com.marketplace.order.repository;

import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    long countByBuyerId(Long buyerId);

    long countBySellerId(Long sellerId);

    List<Order> findByBuyerIdOrderByCreatedAtDescIdDesc(Long buyerId);

    List<Order> findBySellerIdOrderByCreatedAtDescIdDesc(Long sellerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o from Order o
            where o.status in :statuses
              and (o.buyerId = :userId or o.sellerId = :userId)
            order by o.id
            """)
    List<Order> findOpenOrdersForUser(
            @Param("userId") Long userId,
            @Param("statuses") List<OrderStatus> statuses
    );

    @Query("select o from Order o where o.status = :status and o.expiresAt <= :now")
    List<Order> findExpiredPending(@Param("status") OrderStatus status, @Param("now") LocalDateTime now);

    Page<Order> findBySellerIdOrderByCreatedAtDescIdDesc(Long sellerId, Pageable pageable);

    List<Order> findByPurchaseIdIn(Collection<Long> purchaseIds);

    Optional<Order> findByIdAndSellerId(Long id, Long sellerId);
}
