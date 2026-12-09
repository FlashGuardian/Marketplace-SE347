package com.marketplace.order.repository;

import com.marketplace.order.model.Purchase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    Optional<Purchase> findByBuyerIdAndIdempotencyKey(Long buyerId, String idempotencyKey);

    Optional<Purchase> findByIdAndBuyerId(Long id, Long buyerId);

    Page<Purchase> findByBuyerIdOrderByCreatedAtDescIdDesc(Long buyerId, Pageable pageable);
}
