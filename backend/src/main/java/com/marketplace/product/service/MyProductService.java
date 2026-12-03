package com.marketplace.product.service;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.product.dto.MyProductDetail;
import com.marketplace.product.dto.MyProductItem;
import com.marketplace.product.dto.ProductDetailResponse;
import com.marketplace.product.repository.MyProductRepository;
import com.marketplace.product.repository.MyProductRepository.ImageRow;
import com.marketplace.product.repository.MyProductRepository.OwnedProduct;
import com.marketplace.product.repository.ProductWriteRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * UC07 Chỉnh sửa sản phẩm (BR-08: khóa giá và thông tin cốt lõi khi có đơn đang xử lý)
 * và UC08 Ẩn / hiện sản phẩm, trang Sản phẩm của tôi (BR-01: chỉ chủ sở hữu).
 */
@Service
public class MyProductService {

    private static final Set<String> STATUSES = Set.of("SELLING", "HELD", "SOLD", "HIDDEN", "REMOVED");
    private static final Set<String> EDITABLE = Set.of("SELLING", "HELD", "HIDDEN");
    private static final String UPLOAD_PREFIX = "/uploads/products/";

    private final MyProductRepository repository;
    private final ProductWriteRepository writeRepository;
    private final UserRepository userRepository;
    private final ImageStorage storage;

    public MyProductService(MyProductRepository repository, ProductWriteRepository writeRepository,
                            UserRepository userRepository, ImageStorage storage) {
        this.repository = repository;
        this.writeRepository = writeRepository;
        this.userRepository = userRepository;
        this.storage = storage;
    }

    public List<MyProductItem> list(String email, String status) {
        if (status != null && !status.isBlank() && !STATUSES.contains(status)) {
            throw ProductRules.bad("INVALID_REQUEST", "Trạng thái lọc không hợp lệ.");
        }
        return repository.findAll(seller(email).getId(), status == null || status.isBlank() ? null : status);
    }

    public MyProductDetail get(String email, long productId) {
        OwnedProduct product = owned(seller(email), productId);
        boolean locked = isCoreLocked(product);
        List<ProductDetailResponse.Image> images = repository.findImages(productId).stream()
                .map(i -> new ProductDetailResponse.Image(i.id(), i.url(), i.sortOrder(), i.thumbnail()))
                .toList();
        return new MyProductDetail(product.id(), product.name(), product.description(), product.price(),
                product.conditionLevel(), product.pickupLocation(), product.status(), product.hiddenBy(),
                product.violationReason(), locked,
                new ProductDetailResponse.Category(product.categoryId(), product.categoryName()), images);
    }

    /** UC07. Khi sản phẩm đang có đơn, chỉ được đổi địa điểm giao nhận và ảnh; tên, mô tả, giá, danh mục, tình trạng bị khóa. */
    public MyProductDetail update(String email, long productId, String name, String description, Long price,
                                  Integer categoryId, String conditionLevel, String pickupLocation,
                                  List<Long> removeImageIds, List<MultipartFile> newImages) {
        User seller = activeSeller(email);
        OwnedProduct product = owned(seller, productId);
        if (!EDITABLE.contains(product.status())) {
            throw ProductRules.conflict("PRODUCT_NOT_EDITABLE", "Sản phẩm đã bán hoặc đã bị gỡ, không thể chỉnh sửa.");
        }

        String cleanName = ProductRules.required(name, "Tên sản phẩm", 200);
        String cleanDescription = ProductRules.required(description, "Mô tả", 2000);
        String cleanPickup = ProductRules.optional(pickupLocation, "Địa điểm giao nhận", 255);
        long cleanPrice = ProductRules.price(price);
        String cleanCondition = ProductRules.condition(conditionLevel);
        if (categoryId == null) {
            throw ProductRules.bad("CATEGORY_NOT_FOUND", "Vui lòng chọn danh mục.");
        }

        if (isCoreLocked(product)) {
            boolean changed = !cleanName.equals(product.name().trim())
                    || !normalize(cleanDescription).equals(normalize(product.description()).trim())
                    || cleanPrice != product.price()
                    || categoryId != product.categoryId()
                    || !cleanCondition.equals(product.conditionLevel());
            if (changed) {
                throw ProductRules.conflict("PRODUCT_LOCKED",
                        "Sản phẩm đang có đơn hàng, không thể chỉnh sửa tên, mô tả, giá, danh mục và tình trạng.");
            }
        } else if (categoryId != product.categoryId() && !writeRepository.isActiveCategory(categoryId)) {
            throw ProductRules.bad("CATEGORY_NOT_FOUND", "Danh mục không tồn tại hoặc đã ngừng hoạt động.");
        }

        List<ImageRow> existing = repository.findImages(productId);
        Set<Long> existingIds = new LinkedHashSet<>();
        existing.forEach(i -> existingIds.add(i.id()));
        List<Long> removeIds = removeImageIds == null ? List.of() : new ArrayList<>(new LinkedHashSet<>(removeImageIds));
        if (!existingIds.containsAll(removeIds)) {
            throw ProductRules.bad("INVALID_REQUEST", "Ảnh cần xóa không thuộc sản phẩm này.");
        }
        List<ImageRow> remaining = existing.stream().filter(i -> !removeIds.contains(i.id())).toList();
        List<MultipartFile> added = ImageFiles.nonEmpty(newImages);
        ImageFiles.checkCount(remaining.size() + added.size());
        List<String> extensions = new ArrayList<>();
        for (MultipartFile image : added) {
            extensions.add(ImageFiles.extensionOf(image));
        }

        List<String> newUrls = new ArrayList<>();
        try {
            for (int i = 0; i < added.size(); i++) {
                newUrls.add(storage.save(added.get(i), extensions.get(i)));
            }
            repository.applyEdit(productId, cleanName, cleanDescription, cleanPrice, categoryId, cleanCondition,
                    cleanPickup, removeIds, remaining, newUrls);
        } catch (RuntimeException e) {
            newUrls.forEach(storage::deleteQuietly);
            throw e;
        }
        // Chỉ xóa file đã upload qua hệ thống; ảnh dữ liệu mẫu (/images/...) không nằm trong thư mục upload.
        existing.stream().filter(i -> removeIds.contains(i.id()) && i.url().startsWith(UPLOAD_PREFIX))
                .forEach(i -> storage.deleteQuietly(i.url()));
        return get(email, productId);
    }

    /** UC08: Đang bán -> Ẩn, chỉ khi không có đơn đang xử lý (BR-08). */
    public MyProductItem hide(String email, long productId) {
        User seller = activeSeller(email);
        OwnedProduct product = owned(seller, productId);
        if ("HELD".equals(product.status()) || repository.hasActiveOrder(productId)) {
            throw ProductRules.conflict("PRODUCT_HAS_ACTIVE_ORDER", "Sản phẩm đang có đơn hàng đang xử lý, không thể ẩn.");
        }
        if (!"SELLING".equals(product.status())) {
            throw ProductRules.conflict("INVALID_STATE", "Chỉ sản phẩm đang bán mới được ẩn.");
        }
        repository.updateStatus(productId, "HIDDEN", "SELLER");
        return item(seller, productId);
    }

    /** UC08: Ẩn -> Đang bán, chỉ khi chính người bán đã ẩn và sản phẩm chưa bị gỡ. */
    public MyProductItem show(String email, long productId) {
        User seller = activeSeller(email);
        OwnedProduct product = owned(seller, productId);
        if ("REMOVED".equals(product.status())) {
            throw ProductRules.conflict("PRODUCT_REMOVED", "Sản phẩm đã bị gỡ do vi phạm, không thể hiện lại.");
        }
        if (!"HIDDEN".equals(product.status())) {
            throw ProductRules.conflict("INVALID_STATE", "Chỉ sản phẩm đang ẩn mới được hiện lại.");
        }
        if (product.hiddenBy() != null && !"SELLER".equals(product.hiddenBy())) {
            throw new ProductApiException(HttpStatus.FORBIDDEN, "HIDDEN_BY_ADMIN",
                    "Sản phẩm bị ẩn bởi quản trị viên hoặc do tài khoản bị khóa, bạn không thể hiện lại.");
        }
        repository.updateStatus(productId, "SELLING", null);
        return item(seller, productId);
    }

    private boolean isCoreLocked(OwnedProduct product) {
        return "HELD".equals(product.status()) || repository.hasActiveOrder(product.id());
    }

    private MyProductItem item(User seller, long productId) {
        return repository.findItem(productId, seller.getId()).orElseThrow(MyProductService::notFound);
    }

    private OwnedProduct owned(User seller, long productId) {
        return repository.findOwned(productId, seller.getId()).orElseThrow(MyProductService::notFound);
    }

    private User seller(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ProductApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Phiên đăng nhập không hợp lệ."));
    }

    private User activeSeller(String email) {
        User seller = seller(email);
        if (seller.getStatus() != User.Status.ACTIVE) {
            throw new ProductApiException(HttpStatus.FORBIDDEN, "ACCOUNT_LOCKED", "Tài khoản đã bị khóa.");
        }
        return seller;
    }

    private static String normalize(String text) {
        return text == null ? "" : text.replace("\r\n", "\n");
    }

    private static ProductApiException notFound() {
        return new ProductApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Không tìm thấy sản phẩm.");
    }
}
