package com.marketplace.common.upload;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

public final class ImageFileValidator {

    public static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

    private ImageFileValidator() {
    }

    public static String extensionOf(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new InvalidImageFileException("INVALID_IMAGE_TYPE", "Cần chọn một ảnh.");
        }
        if (image.getSize() > MAX_IMAGE_BYTES) {
            throw new InvalidImageFileException("IMAGE_TOO_LARGE", "Mỗi ảnh tối đa 5 MB.");
        }

        byte[] head = new byte[8];
        int read;
        try (InputStream input = image.getInputStream()) {
            read = input.readNBytes(head, 0, head.length);
        } catch (IOException exception) {
            throw new InvalidImageFileException("INVALID_IMAGE_TYPE", "Không đọc được file ảnh.");
        }

        boolean jpeg = read >= 3
                && (head[0] & 0xFF) == 0xFF
                && (head[1] & 0xFF) == 0xD8
                && (head[2] & 0xFF) == 0xFF;
        boolean png = read >= 8
                && (head[0] & 0xFF) == 0x89
                && head[1] == 'P'
                && head[2] == 'N'
                && head[3] == 'G'
                && head[4] == 0x0D
                && head[5] == 0x0A
                && head[6] == 0x1A
                && head[7] == 0x0A;

        if (jpeg) {
            return "jpg";
        }
        if (png) {
            return "png";
        }
        throw new InvalidImageFileException("INVALID_IMAGE_TYPE", "Chỉ chấp nhận ảnh JPG hoặc PNG.");
    }
}
