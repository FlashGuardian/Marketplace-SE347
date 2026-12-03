package com.marketplace.notification.repository;

import com.marketplace.notification.model.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("select n from Notification n where n.userId = :userId order by n.createdAt desc, n.id desc")
    Page<Notification> findMine(@Param("userId") Long userId, Pageable pageable);

    @Query("select n from Notification n where n.userId = :userId and n.read = :read order by n.createdAt desc, n.id desc")
    Page<Notification> findMineByRead(@Param("userId") Long userId, @Param("read") boolean read, Pageable pageable);

    long countByUserIdAndRead(Long userId, boolean read);

    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("update Notification n set n.read = true where n.userId = :userId and n.read = false")
    int markAllRead(@Param("userId") Long userId);
}
