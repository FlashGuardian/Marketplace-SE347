package com.marketplace.order.service;

import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.catalog.dto.PageResponse;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderItem;
import com.marketplace.order.model.OrderStatusHistory;
import com.marketplace.order.model.OrderPartResponse;
import com.marketplace.order.model.OrderStatusHistoryResponse;
import com.marketplace.order.model.Purchase;
import com.marketplace.order.model.PurchaseResponse;
import com.marketplace.order.model.PurchaseSummaryResponse;
import com.marketplace.order.model.SellerPartSummaryResponse;
import com.marketplace.order.repository.OrderItemRepository;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.order.repository.OrderStatusHistoryRepository;
import com.marketplace.order.repository.PurchaseRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class OrderQueryService {

    private static final int MAX_PAGE_SIZE = 50;

    private final UserRepository userRepository;
    private final PurchaseRepository purchaseRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;

    public OrderQueryService(
            UserRepository userRepository,
            PurchaseRepository purchaseRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OrderStatusHistoryRepository historyRepository
    ) {
        this.userRepository = userRepository;
        this.purchaseRepository = purchaseRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.historyRepository = historyRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<PurchaseSummaryResponse> listBuyerPurchases(String email, int page, int size) {
        validatePaging(page, size);
        Long buyerId = userId(email);
        Page<Purchase> result = purchaseRepository.findByBuyerIdOrderByCreatedAtDescIdDesc(
                buyerId, PageRequest.of(page - 1, size));
        Map<Long, List<Order>> partsByPurchase = orderRepository
                .findByPurchaseIdIn(result.getContent().stream().map(Purchase::getId).toList())
                .stream().collect(Collectors.groupingBy(Order::getPurchaseId));
        List<PurchaseSummaryResponse> items = result.getContent().stream()
                .map(purchase -> {
                    List<Order> parts = partsByPurchase.getOrDefault(purchase.getId(), List.of());
                    return new PurchaseSummaryResponse(
                            purchase.getId(), purchase.getPurchaseCode(), purchase.getCreatedAt(),
                            purchase.getTotalAmount(), parts.size(),
                            parts.stream().map(Order::getStatus).toList());
                })
                .toList();
        return PageResponse.of(items, page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public PageResponse<SellerPartSummaryResponse> listSellerParts(String email, int page, int size) {
        validatePaging(page, size);
        Long sellerId = userId(email);
        Page<Order> result = orderRepository.findBySellerIdOrderByCreatedAtDescIdDesc(
                sellerId, PageRequest.of(page - 1, size));
        List<Order> parts = result.getContent();
        Map<Long, String> buyerNames = names(parts.stream().map(Order::getBuyerId).toList());
        Map<Long, List<OrderItem>> itemsByOrder = itemsByOrder(parts.stream().map(Order::getId).toList());
        List<SellerPartSummaryResponse> items = parts.stream()
                .map(part -> new SellerPartSummaryResponse(
                        part.getId(), part.getOrderCode(), buyerNames.get(part.getBuyerId()),
                        part.getStatus(), part.getCreatedAt(), part.getTotalAmount(),
                        toItems(itemsByOrder.getOrDefault(part.getId(), List.of()))))
                .toList();
        return PageResponse.of(items, page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public PurchaseResponse getPurchaseForBuyer(String email, Long purchaseId) {
        Long buyerId = userId(email);
        Purchase purchase = purchaseRepository.findByIdAndBuyerId(purchaseId, buyerId)
                .orElseThrow(() -> new PurchaseException(PurchaseException.Code.ORDER_NOT_FOUND));
        return toPurchaseResponse(purchase);
    }

    @Transactional(readOnly = true)
    public OrderPartResponse getPart(String email, Long partId) {
        Order part = accessiblePart(email, partId);
        List<OrderItem> items = orderItemRepository.findByOrderIdIn(List.of(part.getId()));
        Map<Long, String> names = names(List.of(part.getBuyerId(), part.getSellerId()));
        return new OrderPartResponse(
                part.getId(), part.getOrderCode(), part.getPurchaseId(),
                part.getSellerId(), names.get(part.getSellerId()),
                part.getBuyerId(), names.get(part.getBuyerId()),
                part.getStatus(), part.getTotalAmount(), part.getCreatedAt(),
                toItems(items));
    }

    @Transactional(readOnly = true)
    public List<OrderStatusHistoryResponse> getHistory(String email, Long partId) {
        Order part = accessiblePart(email, partId);
        return historyRepository.findByOrderIdOrderByCreatedAtAscIdAsc(part.getId()).stream()
                .map(OrderQueryService::toHistory)
                .toList();
    }

    /** Builds the full purchase response (all seller parts) used by the create and detail endpoints. */
    @Transactional(readOnly = true)
    public PurchaseResponse toPurchaseResponse(Purchase purchase) {
        List<Order> orders = orderRepository.findByPurchaseIdIn(List.of(purchase.getId()));
        Map<Long, String> sellerNames = names(orders.stream().map(Order::getSellerId).toList());
        Map<Long, List<OrderItem>> itemsByOrder = itemsByOrder(orders.stream().map(Order::getId).toList());
        List<PurchaseResponse.Part> parts = orders.stream()
                .map(order -> new PurchaseResponse.Part(
                        order.getId(), order.getOrderCode(), order.getSellerId(),
                        sellerNames.get(order.getSellerId()), order.getStatus(), order.getTotalAmount(),
                        toItems(itemsByOrder.getOrDefault(order.getId(), List.of()))))
                .toList();
        return new PurchaseResponse(purchase.getId(), purchase.getPurchaseCode(), purchase.getTotalAmount(),
                purchase.getCreatedAt(), parts);
    }

    /** Buyer of the purchase or seller of the part; anyone else gets the same ORDER_NOT_FOUND as a missing id. */
    private Order accessiblePart(String email, Long partId) {
        Long userId = userId(email);
        Order part = orderRepository.findById(partId)
                .orElseThrow(() -> new PurchaseException(PurchaseException.Code.ORDER_NOT_FOUND));
        boolean seller = part.getSellerId().equals(userId);
        boolean buyer = purchaseRepository.findById(part.getPurchaseId())
                .map(purchase -> purchase.getBuyerId().equals(userId))
                .orElse(false);
        if (!seller && !buyer) {
            throw new PurchaseException(PurchaseException.Code.ORDER_NOT_FOUND);
        }
        return part;
    }

    private Long userId(String email) {
        return userRepository.findByEmail(email)
                .map(User::getId)
                .orElseThrow(() -> new IllegalStateException("Authenticated user does not exist"));
    }

    private Map<Long, String> names(Collection<Long> userIds) {
        return userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));
    }

    private Map<Long, List<OrderItem>> itemsByOrder(Collection<Long> orderIds) {
        return orderItemRepository.findByOrderIdIn(orderIds).stream()
                .collect(Collectors.groupingBy(OrderItem::getOrderId));
    }

    private static List<PurchaseResponse.Item> toItems(List<OrderItem> items) {
        return items.stream()
                .map(item -> new PurchaseResponse.Item(item.getProductId(), item.getProductName(), item.getUnitPrice()))
                .toList();
    }

    private static OrderStatusHistoryResponse toHistory(OrderStatusHistory history) {
        return new OrderStatusHistoryResponse(history.getFromStatus(), history.getToStatus(),
                history.getChangedBy(), history.getReason(), history.getCreatedAt());
    }

    private static void validatePaging(int page, int size) {
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new PurchaseException(PurchaseException.Code.VALIDATION_ERROR);
        }
    }
}
