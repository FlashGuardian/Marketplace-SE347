package com.marketplace.product.repository;

import com.marketplace.product.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    long countBySellerId(Long sellerId);
}
