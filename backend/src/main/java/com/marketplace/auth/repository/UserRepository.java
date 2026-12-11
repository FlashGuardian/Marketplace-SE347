package com.marketplace.auth.repository;

import com.marketplace.auth.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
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

    @Query("""
            select u from User u
            where lower(u.fullName) like :pattern escape '!'
               or lower(u.email) like :pattern escape '!'
            """)
    Page<User> searchAccounts(@Param("pattern") String pattern, Pageable pageable);
}
