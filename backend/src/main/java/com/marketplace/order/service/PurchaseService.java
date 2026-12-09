package com.marketplace.order.service;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.cart.service.CartService;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderItem;
import com.marketplace.order.model.OrderStatus;
import com.marketplace.order.model.OrderStatusHistory;
import com.marketplace.order.model.Purchase;
import com.marketplace.order.model.PurchaseRequest;
import com.marketplace.order.model.PurchaseResponse;
import com.marketplace.order.repository.OrderItemRepository;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.order.repository.OrderStatusHistoryRepository;
import com.marketplace.order.repository.PurchaseRepository;
import com.marketplace.product.model.Product;
import com.marketplace.product.repository.ProductRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PurchaseService {

    private static final int MIN_KEY_LENGTH = 8;
    private static final int MAX_KEY_LENGTH = 64;
    private static final int ORDER_TTL_HOURS = 48;

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final PurchaseRepository purchaseRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final ProductHoldService productHoldService;
    private final CartService cartService;
    private final OrderQueryService orderQueryService;
    private final TransactionTemplate transactionTemplate;

    public PurchaseService(
            UserRepository userRepository,
            ProductRepository productRepository,
            PurchaseRepository purchaseRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OrderStatusHistoryRepository historyRepository,
            ProductHoldService productHoldService,
            CartService cartService,
            OrderQueryService orderQueryService,
            PlatformTransactionManager transactionManager
    ) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.purchaseRepository = purchaseRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.historyRepository = historyRepository;
        this.productHoldService = productHoldService;
        this.cartService = cartService;
        this.orderQueryService = orderQueryService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /** created = false means the same idempotency key and payload was replayed (HTTP 200). */
    public record Result(PurchaseResponse response, boolean created) {
    }

    public Result createPurchase(String email, PurchaseRequest request, String idempotencyKey) {
        validate(request, idempotencyKey);
        User buyer = findUser(email);
        String requestHash = requestHash(request);
        try {
            return transactionTemplate.execute(status -> create(buyer, request, idempotencyKey, requestHash));
        } catch (DataIntegrityViolationException exception) {
            // A concurrent request with the same key won the race; return its stored result.
            return replay(buyer.getId(), idempotencyKey, requestHash).orElseThrow(() -> exception);
        }
    }

    private Result create(User buyer, PurchaseRequest request, String idempotencyKey, String requestHash) {
        Optional<Result> existing = replay(buyer.getId(), idempotencyKey, requestHash);
        if (existing.isPresent()) {
            return existing.get();
        }

        List<Long> productIds = request.productIds().stream().sorted().toList();
        List<Product> products = productRepository.findAllByIdInForUpdate(productIds);
        Map<Long, Product> byId = products.stream().collect(Collectors.toMap(Product::getId, p -> p));

        List<Long> missing = productIds.stream().filter(id -> !byId.containsKey(id)).toList();
        if (!missing.isEmpty()) {
            throw new PurchaseException(PurchaseException.Code.PRODUCTS_UNAVAILABLE, missing);
        }

        List<Long> own = products.stream()
                .filter(p -> p.getSellerId().equals(buyer.getId()))
                .map(Product::getId).toList();
        if (!own.isEmpty()) {
            throw new PurchaseException(PurchaseException.Code.OWN_PRODUCT, own);
        }

        Map<Long, User> sellers = userRepository.findAllById(
                products.stream().map(Product::getSellerId).distinct().toList()
        ).stream().collect(Collectors.toMap(User::getId, u -> u));
        List<Long> unavailable = products.stream()
                .filter(p -> p.getStatus() != Product.ProductStatus.SELLING
                        || sellers.get(p.getSellerId()) == null
                        || sellers.get(p.getSellerId()).getStatus() != User.Status.ACTIVE)
                .map(Product::getId).toList();
        if (!unavailable.isEmpty()) {
            throw new PurchaseException(PurchaseException.Code.PRODUCTS_UNAVAILABLE, unavailable);
        }

        // Snapshot product data before the hold update clears the persistence context.
        Map<Long, List<Product>> productsBySeller = new LinkedHashMap<>();
        for (Long id : productIds) {
            Product product = byId.get(id);
            productsBySeller.computeIfAbsent(product.getSellerId(), ignored -> new ArrayList<>()).add(product);
        }
        Map<Long, String> sellerNames = sellers.values().stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));
        Map<Long, String> productNames = byId.values().stream()
                .collect(Collectors.toMap(Product::getId, Product::getName));
        Map<Long, BigDecimal> productPrices = byId.values().stream()
                .collect(Collectors.toMap(Product::getId, Product::getPrice));
        BigDecimal total = productPrices.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        productHoldService.hold(productIds);

        Purchase purchase = purchaseRepository.save(new Purchase(
                newCode("PO"), buyer.getId(), total, idempotencyKey, requestHash));
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusHours(ORDER_TTL_HOURS);

        List<PurchaseResponse.Part> parts = new ArrayList<>();
        for (Map.Entry<Long, List<Product>> entry : productsBySeller.entrySet()) {
            Long sellerId = entry.getKey();
            BigDecimal partTotal = entry.getValue().stream()
                    .map(Product::getPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
            Order order = orderRepository.save(new Order(
                    purchase.getId(), newCode("DH"), buyer.getId(), sellerId,
                    request.receiverName(), request.receiverPhone(), request.receiverAddress(),
                    request.deliveryMethod(), partTotal, expiresAt));
            List<PurchaseResponse.Item> items = new ArrayList<>();
            for (Product product : entry.getValue()) {
                orderItemRepository.save(new OrderItem(
                        order.getId(), product.getId(), product.getName(), product.getPrice()));
                items.add(new PurchaseResponse.Item(product.getId(), product.getName(), product.getPrice()));
            }
            historyRepository.save(new OrderStatusHistory(
                    order.getId(), null, OrderStatus.PENDING, buyer.getId(), null, now));
            parts.add(new PurchaseResponse.Part(
                    order.getId(), order.getOrderCode(), sellerId, sellerNames.get(sellerId),
                    OrderStatus.PENDING, partTotal, items));
        }

        if (request.source() == PurchaseRequest.PurchaseSource.CART) {
            cartService.removeItems(buyer.getId(), productIds);
        }

        return new Result(new PurchaseResponse(purchase.getId(), purchase.getPurchaseCode(), total, now, parts), true);
    }

    private Optional<Result> replay(Long buyerId, String idempotencyKey, String requestHash) {
        return purchaseRepository.findByBuyerIdAndIdempotencyKey(buyerId, idempotencyKey)
                .map(existing -> {
                    if (!existing.getRequestHash().equals(requestHash)) {
                        throw new PurchaseException(PurchaseException.Code.IDEMPOTENCY_KEY_REUSED);
                    }
                    return new Result(loadResponse(existing), false);
                });
    }

    private PurchaseResponse loadResponse(Purchase purchase) {
        return orderQueryService.toPurchaseResponse(purchase);
    }

    private void validate(PurchaseRequest request, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.length() < MIN_KEY_LENGTH || idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw new PurchaseException(PurchaseException.Code.VALIDATION_ERROR);
        }
        Set<Long> distinct = new TreeSet<>(request.productIds());
        if (distinct.size() != request.productIds().size()) {
            throw new PurchaseException(PurchaseException.Code.VALIDATION_ERROR);
        }
        if (request.source() == PurchaseRequest.PurchaseSource.BUY_NOW && request.productIds().size() != 1) {
            throw new PurchaseException(PurchaseException.Code.VALIDATION_ERROR);
        }
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Authenticated user does not exist"));
    }

    private String requestHash(PurchaseRequest request) {
        String canonical = String.join("|",
                request.source().name(),
                request.productIds().stream().sorted().map(String::valueOf).collect(Collectors.joining(",")),
                request.receiverName(),
                request.receiverPhone(),
                request.receiverAddress(),
                request.deliveryMethod().name(),
                request.note() == null ? "" : request.note());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private String newCode(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }
}
