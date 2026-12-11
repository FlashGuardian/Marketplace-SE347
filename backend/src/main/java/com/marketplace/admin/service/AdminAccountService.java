package com.marketplace.admin.service;

import com.marketplace.admin.dto.AdminAccountPage;
import com.marketplace.admin.dto.AdminAccountResponse;
import com.marketplace.admin.dto.AdminAccountDetailsResponse;
import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.order.repository.OrderRepository;
import com.marketplace.product.repository.ProductRepository;
import com.marketplace.report.repository.ReportRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AdminAccountService {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 50;

    private final UserRepository users;
    private final OrderRepository orders;
    private final ProductRepository products;
    private final ReportRepository reports;

    public AdminAccountService(
            UserRepository users,
            OrderRepository orders,
            ProductRepository products,
            ReportRepository reports
    ) {
        this.users = users;
        this.orders = orders;
        this.products = products;
        this.reports = reports;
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
                orders.countByBuyerId(userId),
                orders.countBySellerId(userId),
                products.countBySellerId(userId),
                reports.countAgainstUserAndProducts(userId)
        );
    }

    private static String escapeLikeWildcards(String query) {
        return query.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
