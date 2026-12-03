package com.marketplace.product.controller;

import com.marketplace.product.dto.ProductDetailResponse;
import com.marketplace.product.service.ProductService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** UC05 Xem chi tiết sản phẩm: công khai, không cần đăng nhập. */
@RestController
@RequestMapping("/api/products")
public class ProductDetailController {

    private final ProductService productService;

    public ProductDetailController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/{id:\\d+}")
    public ResponseEntity<ProductDetailResponse> detail(@PathVariable long id) {
        return ResponseEntity.ok(productService.getPublicDetail(id));
    }
}
