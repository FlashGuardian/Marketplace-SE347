package com.marketplace.auth.repository;

import com.marketplace.auth.model.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);
    @Query("select u.tokenVersion from User u where u.email = :email")
    Optional<Long> findTokenVersionByEmail(@Param("email") String email);
    boolean existsByEmail(String email);
    boolean existsByPhone(String phone);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select u from User u
            where (:status is null or u.status = :status)
              and (
                  :pattern is null
                  or lower(u.fullName) like :pattern escape '!'
                  or lower(u.email) like :pattern escape '!'
              )
            """)
    Page<User> findAccounts(
            @Param("pattern") String pattern,
            @Param("status") User.Status status,
            Pageable pageable
    );
}
