package com.marketplace.product.service;

import com.marketplace.common.upload.ImageFileValidator;
import com.marketplace.common.upload.InvalidImageFileException;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Kiểm tra file ảnh upload (G-11): JPG hoặc PNG thật, tối đa 5 MB mỗi ảnh, 1 đến 5 ảnh mỗi sản phẩm. */
final class ImageFiles {

    static final int MIN_IMAGES = 1;
    static final int MAX_IMAGES = 5;
    static final long MAX_IMAGE_BYTES = ImageFileValidator.MAX_IMAGE_BYTES;

    private ImageFiles() {
    }

    /** Bỏ các phần rỗng mà trình duyệt gửi khi người dùng không chọn file nào. */
    static List<MultipartFile> nonEmpty(List<MultipartFile> raw) {
        return raw == null ? List.of() : raw.stream().filter(f -> f != null && !f.isEmpty()).toList();
    }

    static void checkCount(int total) {
        if (total < MIN_IMAGES) {
            throw ProductRules.bad("NOT_ENOUGH_IMAGES", "Cần ít nhất " + MIN_IMAGES + " ảnh.");
        }
        if (total > MAX_IMAGES) {
            throw ProductRules.bad("TOO_MANY_IMAGES", "Chỉ được tải tối đa " + MAX_IMAGES + " ảnh.");
        }
    }

    /** Kiểm tra theo nội dung thật của file (chữ ký JPEG/PNG), không tin vào tên file hay Content-Type. */
    static String extensionOf(MultipartFile image) {
        try {
            return ImageFileValidator.extensionOf(image);
        } catch (InvalidImageFileException exception) {
            throw ProductRules.bad(exception.getCode(), exception.getMessage());
        }
    }
}
