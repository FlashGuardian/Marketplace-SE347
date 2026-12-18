package com.marketplace.order.service;

import com.marketplace.product.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.Collection;

@Service
public class ProductHoldService {

    private final ProductRepository productRepository;

    public ProductHoldService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /** Must run inside the caller's transaction; the caller has already locked the products. */
    public void hold(Collection<Long> productIds) {
        int updated = productRepository.updateStatusIfCurrent(productIds, "SELLING", "HELD");
        if (updated != productIds.size()) {
            throw new PurchaseException(PurchaseException.Code.PRODUCTS_UNAVAILABLE, productIds);
        }
    }
}
