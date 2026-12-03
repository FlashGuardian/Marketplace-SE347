package com.marketplace.product.service;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.product.dto.CreatedProductResponse;
import com.marketplace.product.dto.ProductDetailResponse;
import com.marketplace.product.repository.ProductWriteRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/** UC06 Đăng bán sản phẩm và UC05 Xem chi tiết sản phẩm. */
@Service
public class ProductService {

    private final ProductWriteRepository repository;
    private final UserRepository userRepository;
    private final ImageStorage storage;

    public ProductService(ProductWriteRepository repository, UserRepository userRepository, ImageStorage storage) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.storage = storage;
    }

    /** UC06: kiểm tra toàn bộ dữ liệu trước, rồi lưu ảnh, rồi ghi products và product_images trong một giao dịch. */
    public CreatedProductResponse create(String sellerEmail, String name, String description, Long price,
                                         Integer categoryId, String conditionLevel, String pickupLocation,
                                         Integer thumbnailIndex, List<MultipartFile> rawImages) {
        User seller = userRepository.findByEmail(sellerEmail)
                .orElseThrow(() -> new ProductApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Phiên đăng nhập không hợp lệ."));
        if (seller.getStatus() != User.Status.ACTIVE) {
            throw new ProductApiException(HttpStatus.FORBIDDEN, "ACCOUNT_LOCKED", "Tài khoản đã bị khóa, không thể đăng bán.");
        }

        String cleanName = ProductRules.required(name, "Tên sản phẩm", 200);
        String cleanDescription = ProductRules.required(description, "Mô tả", 2000);
        String cleanPickup = ProductRules.optional(pickupLocation, "Địa điểm giao nhận", 255);
        long cleanPrice = ProductRules.price(price);
        if (categoryId == null || !repository.isActiveCategory(categoryId)) {
            throw ProductRules.bad("CATEGORY_NOT_FOUND", "Danh mục không tồn tại hoặc đã ngừng hoạt động.");
        }
        String cleanCondition = ProductRules.condition(conditionLevel);

        List<MultipartFile> images = ImageFiles.nonEmpty(rawImages);
        ImageFiles.checkCount(images.size());
        List<String> extensions = new ArrayList<>();
        for (MultipartFile image : images) {
            extensions.add(ImageFiles.extensionOf(image));
        }
        int thumb = (thumbnailIndex == null || thumbnailIndex < 0 || thumbnailIndex >= images.size()) ? 0 : thumbnailIndex;

        List<String> urls = new ArrayList<>();
        try {
            for (int i = 0; i < images.size(); i++) {
                urls.add(storage.save(images.get(i), extensions.get(i)));
            }
            long productId = repository.insertProductWithImages(seller.getId(), categoryId, cleanName, cleanDescription,
                    cleanPrice, cleanCondition, cleanPickup, urls, thumb);
            return new CreatedProductResponse(productId, "SELLING", urls);
        } catch (RuntimeException e) {
            urls.forEach(storage::deleteQuietly);
            throw e;
        }
    }

    /** UC05: 404 khi sản phẩm không tồn tại, bị ẩn, bị gỡ, đã bán hoặc người bán bị khóa. */
    public ProductDetailResponse getPublicDetail(long productId) {
        return repository.findPublicDetail(productId)
                .orElseThrow(() -> new ProductApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Không tìm thấy sản phẩm."));
    }
}
