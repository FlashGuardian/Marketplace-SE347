package com.marketplace.order.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderItem;
import com.marketplace.order.model.OrderStatus;
import com.marketplace.order.repository.OrderItemRepository;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.order.repository.OrderStatusHistoryRepository;
import com.marketplace.order.service.OrderStatusService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest
class OrderSellerDecisionApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private OrderStatusHistoryRepository historyRepository;

    @Autowired
    private OrderStatusService orderStatusService;

    @Test
    void sellerDecisionEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/orders/mine"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/orders/1/accept"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/orders/1/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Cannot fulfill"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/orders/1/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Changed my mind"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userCanListOrdersAsBuyerOrSellerWithOrderItemSnapshots() throws Exception {
        RegisteredUser buyer = registerUser();
        RegisteredUser seller = registerUser();
        Order order = createOrder(buyer.userId(), seller.userId());
        orderItemRepository.saveAndFlush(new OrderItem(
                order.getId(), 42L, "Tai nghe Sony", BigDecimal.valueOf(450_000)
        ));

        mockMvc.perform(get("/api/orders/mine")
                        .header("Authorization", bearer(buyer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].orderId").value(order.getId()))
                .andExpect(jsonPath("$[0].orderCode").value(order.getOrderCode()))
                .andExpect(jsonPath("$[0].statusLabel").value("Chờ xác nhận"))
                .andExpect(jsonPath("$[0].items[0].productName").value("Tai nghe Sony"))
                .andExpect(jsonPath("$[0].items[0].unitPrice").value(450_000));

        mockMvc.perform(get("/api/orders/mine")
                        .param("party", "SELLER")
                        .header("Authorization", bearer(seller.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].orderId").value(order.getId()));

        mockMvc.perform(get("/api/orders/mine")
                        .param("party", "SELLER")
                        .header("Authorization", bearer(buyer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void onlyTheOrderSellerCanAcceptIt() throws Exception {
        RegisteredUser seller = registerUser();
        RegisteredUser buyer = registerUser();
        RegisteredUser otherSeller = registerUser();
        Order order = createOrder(buyer.userId(), seller.userId());

        mockMvc.perform(post("/api/orders/{orderId}/accept", order.getId())
                        .header("Authorization", bearer(otherSeller.accessToken())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACTOR_NOT_ALLOWED"));

        mockMvc.perform(post("/api/orders/{orderId}/accept", order.getId())
                        .header("Authorization", bearer(buyer.accessToken())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/orders/{orderId}/accept", order.getId())
                        .header("Authorization", bearer(seller.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(order.getId()))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.rejectReason").value(nullValue()))
                .andExpect(jsonPath("$.changedAt").exists());

        assertEquals(OrderStatus.CONFIRMED, orderRepository.findById(order.getId()).orElseThrow().getStatus());
        assertEquals(1, historyRepository.findByOrderIdOrderByCreatedAtAscIdAsc(order.getId()).size());
    }

    @Test
    void rejectionRequiresAReasonAndRecordsTheTrimmedReason() throws Exception {
        RegisteredUser seller = registerUser();
        RegisteredUser buyer = registerUser();
        Order order = createOrder(buyer.userId(), seller.userId());

        mockMvc.perform(post("/api/orders/{orderId}/reject", order.getId())
                        .header("Authorization", bearer(seller.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.reason").exists());

        assertEquals(OrderStatus.PENDING, orderRepository.findById(order.getId()).orElseThrow().getStatus());
        assertEquals(0, historyRepository.findByOrderIdOrderByCreatedAtAscIdAsc(order.getId()).size());

        mockMvc.perform(post("/api/orders/{orderId}/reject", order.getId())
                        .header("Authorization", bearer(seller.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"  Cannot fulfill  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectReason").value("Cannot fulfill"));

        assertEquals(OrderStatus.REJECTED, orderRepository.findById(order.getId()).orElseThrow().getStatus());
        assertEquals("Cannot fulfill", historyRepository
                .findByOrderIdOrderByCreatedAtAscIdAsc(order.getId())
                .get(0)
                .getReason());
    }

    @Test
    void eitherPartyCanCancelPendingOrConfirmedOrdersAndSourceIsRecorded() throws Exception {
        RegisteredUser seller = registerUser();
        RegisteredUser buyer = registerUser();
        RegisteredUser otherUser = registerUser();
        Order pendingOrder = createOrder(buyer.userId(), seller.userId());

        mockMvc.perform(post("/api/orders/{orderId}/cancel", pendingOrder.getId())
                        .header("Authorization", bearer(otherUser.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Not my order"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/orders/{orderId}/cancel", pendingOrder.getId())
                        .header("Authorization", bearer(seller.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"  Seller cancellation  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("Seller cancellation"));

        Order sellerCancelled = orderRepository.findById(pendingOrder.getId()).orElseThrow();
        assertEquals(OrderStatus.CANCELLED, sellerCancelled.getStatus());
        assertEquals(Order.CancelSource.SELLER, sellerCancelled.getCancelSource());
        assertEquals("Seller cancellation", sellerCancelled.getCancelReason());

        Order confirmedOrder = createOrder(buyer.userId(), seller.userId());
        orderStatusService.transition(confirmedOrder.getId(), seller.userId(), OrderStatus.CONFIRMED, null);

        mockMvc.perform(post("/api/orders/{orderId}/cancel", confirmedOrder.getId())
                        .header("Authorization", bearer(buyer.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Buyer cancellation"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("Buyer cancellation"));

        Order buyerCancelled = orderRepository.findById(confirmedOrder.getId()).orElseThrow();
        assertEquals(Order.CancelSource.BUYER, buyerCancelled.getCancelSource());
        assertEquals("Buyer cancellation", buyerCancelled.getCancelReason());
    }

    @Test
    void cancellationRequiresANonBlankReason() throws Exception {
        RegisteredUser seller = registerUser();
        RegisteredUser buyer = registerUser();
        Order order = createOrder(buyer.userId(), seller.userId());

        mockMvc.perform(post("/api/orders/{orderId}/cancel", order.getId())
                        .header("Authorization", bearer(buyer.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"  "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.reason").exists());

        Order unchanged = orderRepository.findById(order.getId()).orElseThrow();
        assertEquals(OrderStatus.PENDING, unchanged.getStatus());
        assertNull(unchanged.getCancelReason());
        assertNull(unchanged.getCancelSource());
    }

    @Test
    void onlySellerCanShipAndOnlyBuyerCanConfirmReceipt() throws Exception {
        RegisteredUser seller = registerUser();
        RegisteredUser buyer = registerUser();
        Order order = createOrder(buyer.userId(), seller.userId());
        orderStatusService.transition(order.getId(), seller.userId(), OrderStatus.CONFIRMED, null);

        mockMvc.perform(post("/api/orders/{orderId}/ship", order.getId())
                        .header("Authorization", bearer(buyer.accessToken())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACTOR_NOT_ALLOWED"));

        mockMvc.perform(post("/api/orders/{orderId}/ship", order.getId())
                        .header("Authorization", bearer(seller.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPING"));

        mockMvc.perform(post("/api/orders/{orderId}/received", order.getId())
                        .header("Authorization", bearer(seller.accessToken())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACTOR_NOT_ALLOWED"));

        mockMvc.perform(post("/api/orders/{orderId}/received", order.getId())
                        .header("Authorization", bearer(buyer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        assertEquals(OrderStatus.COMPLETED, orderRepository.findById(order.getId()).orElseThrow().getStatus());
    }

    private RegisteredUser registerUser() throws Exception {
        String email = "order." + UUID.randomUUID() + "@example.com";
        String phone = "09" + String.format("%08d", Math.abs(System.nanoTime() % 100_000_000));
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Order Test User",
                                  "email": "%s",
                                  "phone": "%s",
                                  "password": "12345678"
                                }
                                """.formatted(email, phone)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var json = objectMapper.readTree(response);
        return new RegisteredUser(json.get("userId").asLong(), json.get("accessToken").asText());
    }

    private Order createOrder(long buyerId, long sellerId) {
        String orderCode = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 15);
        return orderRepository.saveAndFlush(new Order(
                orderCode,
                buyerId,
                sellerId,
                "Order Test Receiver",
                "0900000000",
                "Order Test Address",
                Order.DeliveryMethod.MEET,
                BigDecimal.valueOf(100_000),
                LocalDateTime.now().plusDays(2)
        ));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record RegisteredUser(long userId, String accessToken) {
    }
}
