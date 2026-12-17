package com.marketplace.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/** Phục vụ ảnh đã upload tại /uploads/** (công khai, chỉ đọc). */
@Configuration
public class UploadWebConfig implements WebMvcConfigurer {

    private final Path uploadRoot;
    private final Path userAvatarRoot;

    public UploadWebConfig(
            @Value("${app.upload.dir:uploads}") String uploadDir,
            @Value("${app.upload.user-avatar-dir:uploads/user_avatar}") String userAvatarDir
    ) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.userAvatarRoot = Paths.get(userAvatarDir).toAbsolutePath().normalize();
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/user_avatar/**")
                .addResourceLocations(fileLocation(userAvatarRoot));
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(fileLocation(uploadRoot));
    }

    private String fileLocation(Path directory) {
        return "file:" + directory.toString().replace("\\", "/") + "/";
    }
}
