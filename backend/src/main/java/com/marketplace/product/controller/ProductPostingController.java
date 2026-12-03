package com.marketplace.product.controller;

import com.marketplace.product.dto.CreatedProductResponse;
import com.marketplace.product.service.ProductService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** UC06 Đăng bán sản phẩm: multipart/form-data, cần đăng nhập. */
@RestController
@RequestMapping("/api/products")
public class ProductPostingController {

    private final ProductService productService;

    public ProductPostingController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CreatedProductResponse> create(
            Authentication authentication,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) Long price,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) String conditionLevel,
            @RequestParam(required = false) String pickupLocation,
            @RequestParam(required = false) Integer thumbnailIndex,
            @RequestParam(value = "images", required = false) List<MultipartFile> images
    ) {
        CreatedProductResponse created = productService.create(authentication.getName(), name, description, price,
                categoryId, conditionLevel, pickupLocation, thumbnailIndex, images);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
