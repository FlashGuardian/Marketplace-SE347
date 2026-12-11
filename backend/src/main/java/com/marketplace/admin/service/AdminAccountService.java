package com.marketplace.admin.service;

import com.marketplace.admin.dto.AdminAccountPage;
import com.marketplace.admin.dto.AdminAccountResponse;
import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAccountService {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 50;

    private final UserRepository users;

    public AdminAccountService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public AdminAccountPage list(Integer page, Integer size) {
        int pageNumber = page == null ? 1 : page;
        int pageSize = size == null ? DEFAULT_SIZE : size;
        if (pageNumber < 1 || pageSize < 1 || pageSize > MAX_SIZE) {
            throw new InvalidAdminAccountQueryException();
        }

        Page<User> result = users.findAll(
                PageRequest.of(pageNumber - 1, pageSize, Sort.by(Sort.Direction.ASC, "id"))
        );
        return new AdminAccountPage(
                result.getContent().stream().map(AdminAccountResponse::from).toList(),
                pageNumber,
                pageSize,
                result.getTotalElements(),
                result.getTotalPages()
        );
    }
}
