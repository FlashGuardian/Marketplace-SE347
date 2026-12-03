package com.marketplace.product.controller;

import com.marketplace.product.dto.MyProductDetail;
import com.marketplace.product.dto.MyProductItem;
import com.marketplace.product.service.MyProductService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** UC07 và UC08: người bán quản lý sản phẩm của chính mình. Mọi đường dẫn /api/my/** cần đăng nhập. */
@RestController
@RequestMapping("/api/my/products")
public class MyProductController {

    private final MyProductService service;

    public MyProductController(MyProductService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<MyProductItem>> list(Authentication authentication,
                                                    @RequestParam(required = false) String status) {
        return ResponseEntity.ok(service.list(authentication.getName(), status));
    }

    @GetMapping("/{id:\\d+}")
    public ResponseEntity<MyProductDetail> detail(Authentication authentication, @PathVariable long id) {
        return ResponseEntity.ok(service.get(authentication.getName(), id));
    }

    /** UC07: dùng POST multipart (thay vì PUT) để tương thích mọi máy chủ khi gửi kèm file ảnh. */
    @PostMapping(value = "/{id:\\d+}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MyProductDetail> update(
            Authentication authentication,
            @PathVariable long id,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) Long price,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) String conditionLevel,
            @RequestParam(required = false) String pickupLocation,
            @RequestParam(value = "removeImageIds", required = false) List<Long> removeImageIds,
            @RequestParam(value = "images", required = false) List<MultipartFile> images
    ) {
        return ResponseEntity.ok(service.update(authentication.getName(), id, name, description, price, categoryId,
                conditionLevel, pickupLocation, removeImageIds, images));
    }

    @PostMapping("/{id:\\d+}/hide")
    public ResponseEntity<MyProductItem> hide(Authentication authentication, @PathVariable long id) {
        return ResponseEntity.ok(service.hide(authentication.getName(), id));
    }

    @PostMapping("/{id:\\d+}/show")
    public ResponseEntity<MyProductItem> show(Authentication authentication, @PathVariable long id) {
        return ResponseEntity.ok(service.show(authentication.getName(), id));
    }
}
