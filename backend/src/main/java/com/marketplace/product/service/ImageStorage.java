package com.marketplace.product.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/** Lưu ảnh sản phẩm trên đĩa (thư mục app.upload.dir) và trả về đường dẫn công khai /uploads/products/... */
@Component
public class ImageStorage {

    private final Path productDir;

    public ImageStorage(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.productDir = Paths.get(uploadDir, "products").toAbsolutePath().normalize();
    }

    /** Lưu file với tên ngẫu nhiên; extension là jpg hoặc png do service đã kiểm tra nội dung thật của file. */
    public String save(MultipartFile file, String extension) {
        try {
            Files.createDirectories(productDir);
            String name = UUID.randomUUID() + "." + extension;
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, productDir.resolve(name));
            }
            return "/uploads/products/" + name;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Xóa file đã lưu khi việc ghi database thất bại; bỏ qua lỗi để không che lỗi gốc. */
    public void deleteQuietly(String publicUrl) {
        try {
            String name = publicUrl.substring(publicUrl.lastIndexOf('/') + 1);
            Files.deleteIfExists(productDir.resolve(name));
        } catch (IOException | RuntimeException ignored) {
            // không làm gì
        }
    }
}
