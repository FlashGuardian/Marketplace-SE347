package com.marketplace.product.repository;

import com.marketplace.product.model.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id in :ids order by p.id")
    List<Product> findAllByIdInForUpdate(@Param("ids") Collection<Long> ids);

    @Modifying(clearAutomatically = true)
    @Query(value = "update products set status = :to where id in (:ids) and status = :from", nativeQuery = true)
    int updateStatusIfCurrent(@Param("ids") Collection<Long> ids, @Param("from") String from, @Param("to") String to);

    long countBySellerId(Long sellerId);
}
