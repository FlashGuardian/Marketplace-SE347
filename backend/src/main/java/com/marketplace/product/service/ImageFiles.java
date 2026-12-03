package com.marketplace.product.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** Kiểm tra file ảnh upload (G-11): JPG hoặc PNG thật, tối đa 5 MB mỗi ảnh, 1 đến 5 ảnh mỗi sản phẩm. */
final class ImageFiles {

    static final int MIN_IMAGES = 1;
    static final int MAX_IMAGES = 5;
    static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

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
        if (image.getSize() > MAX_IMAGE_BYTES) {
            throw ProductRules.bad("IMAGE_TOO_LARGE", "Mỗi ảnh tối đa 5 MB.");
        }
        byte[] head = new byte[8];
        int read;
        try (InputStream in = image.getInputStream()) {
            read = in.readNBytes(head, 0, head.length);
        } catch (IOException e) {
            throw ProductRules.bad("INVALID_IMAGE_TYPE", "Không đọc được file ảnh.");
        }
        boolean jpeg = read >= 3 && (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8 && (head[2] & 0xFF) == 0xFF;
        boolean png = read >= 8 && (head[0] & 0xFF) == 0x89 && head[1] == 'P' && head[2] == 'N' && head[3] == 'G'
                && head[4] == 0x0D && head[5] == 0x0A && head[6] == 0x1A && head[7] == 0x0A;
        if (jpeg) {
            return "jpg";
        }
        if (png) {
            return "png";
        }
        throw ProductRules.bad("INVALID_IMAGE_TYPE", "Chỉ chấp nhận ảnh JPG hoặc PNG.");
    }
}
