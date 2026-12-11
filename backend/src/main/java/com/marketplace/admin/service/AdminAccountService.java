package com.marketplace.admin.service;

import com.marketplace.admin.dto.AdminAccountDetailsResponse;
import com.marketplace.admin.dto.AdminAccountPage;
import com.marketplace.admin.dto.AdminAccountResponse;
import com.marketplace.audit.model.AuditLog;
import com.marketplace.audit.service.AuditLogService;
import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.notification.model.NotificationType;
import com.marketplace.notification.service.NotificationService;
import com.marketplace.order.model.Order;
import com.marketplace.order.model.OrderStatus;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.order.service.OrderStatusService;
import com.marketplace.product.repository.ProductRepository;
import com.marketplace.report.repository.ReportRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class AdminAccountService {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 50;

    private final UserRepository users;
    private final AuditLogService auditLog;
    private final OrderRepository orders;
    private final OrderStatusService orderStatus;
    private final ProductRepository products;
    private final ReportRepository reports;
    private final NotificationService notifications;

    public AdminAccountService(
            UserRepository users,
            AuditLogService auditLog,
            OrderRepository orders,
            OrderStatusService orderStatus,
            ProductRepository products,
            ReportRepository reports,
            NotificationService notifications
    ) {
        this.users = users;
        this.auditLog = auditLog;
        this.orders = orders;
        this.orderStatus = orderStatus;
        this.products = products;
        this.reports = reports;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public AdminAccountPage list(Integer page, Integer size, String query, User.Status status) {
        int pageNumber = page == null ? 1 : page;
        int pageSize = size == null ? DEFAULT_SIZE : size;
        if (pageNumber < 1 || pageSize < 1 || pageSize > MAX_SIZE) {
            throw new InvalidAdminAccountQueryException();
        }

        PageRequest pageRequest = PageRequest.of(
                pageNumber - 1, pageSize, Sort.by(Sort.Direction.ASC, "id")
        );
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String pattern = normalizedQuery.isEmpty()
                ? null
                : "%" + escapeLikeWildcards(normalizedQuery) + "%";
        Page<User> result = users.findAccounts(pattern, status, pageRequest);
        return new AdminAccountPage(
                result.getContent().stream().map(AdminAccountResponse::from).toList(),
                pageNumber,
                pageSize,
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public AdminAccountDetailsResponse getDetails(Long userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new AdminAccountNotFoundException(userId));
        return new AdminAccountDetailsResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getAvatarUrl(),
                user.getRole(),
                user.getStatus(),
                user.getLockReason(),
                orders.countByBuyerId(userId),
                orders.countBySellerId(userId),
                products.countBySellerId(userId),
                reports.countAgainstUserAndProducts(userId)
        );
    }

    @Transactional
    public void lockAccount(Long userId, String reason, String actorEmail) {
        User user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new AdminAccountNotFoundException(userId));
        if (actorEmail == null
                || user.getRole() == User.Role.ADMIN
                || user.getEmail().equalsIgnoreCase(actorEmail)) {
            throw new AdminAccountLockNotAllowedException();
        }
        if (user.getStatus() == User.Status.LOCKED) {
            return;
        }

        Long adminId = adminId(actorEmail);
        user.lockAccount(reason);
        for (Order order : orders.findOpenOrdersForUser(
                userId, List.of(OrderStatus.PENDING, OrderStatus.CONFIRMED))) {
            orderStatus.transition(
                    order.getId(),
                    null,
                    OrderStatus.CANCELLED,
                    "Tài khoản của một bên trong đơn hàng đã bị khóa"
            );
        }
        notifications.notify(
                userId,
                NotificationType.ACCOUNT_LOCKED,
                "Tài khoản của bạn đã bị khóa. Lý do: " + reason,
                null,
                null
        );
        auditLog.record(
                adminId,
                "LOCK_USER",
                AuditLog.TargetType.USER,
                userId,
                "Tài khoản bị khóa theo lý do do quản trị viên ghi nhận."
        );
    }

    @Transactional
    public void unlockAccount(Long userId, String actorEmail) {
        User user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new AdminAccountNotFoundException(userId));
        if (user.getStatus() == User.Status.ACTIVE) {
            return;
        }

        Long adminId = adminId(actorEmail);
        user.unlockAccount();
        notifications.notify(
                userId,
                NotificationType.ACCOUNT_UNLOCKED,
                "Tài khoản của bạn đã được mở khóa. Bạn có thể đăng nhập và sử dụng các chức năng của hệ thống.",
                null,
                null
        );
        auditLog.record(
                adminId,
                "UNLOCK_USER",
                AuditLog.TargetType.USER,
                userId,
                "Tài khoản được mở khóa theo quyết định của quản trị viên."
        );
    }

    private Long adminId(String adminEmail) {
        return users.findByEmail(adminEmail).map(User::getId).orElseThrow();
    }

    private static String escapeLikeWildcards(String query) {
        return query.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
