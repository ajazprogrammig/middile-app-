package com.cmart.billing.repository;

import com.cmart.billing.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query("""
            SELECT p FROM Product p
            WHERE p.active = true
              AND (:productId IS NULL OR p.productId = :productId)
              AND (:productName IS NULL OR LOWER(p.productName) LIKE LOWER(CONCAT('%', :productName, '%')))
            ORDER BY p.productId DESC
            """)
    List<Product> searchActiveProducts(
            @Param("productId") Long productId,
            @Param("productName") String productName
    );
}