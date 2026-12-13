package com.cmart.billing.repository;

import com.cmart.billing.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query(value = """
            SELECT *
            FROM product
            LEFT JOIN scaned_qrcod  ON scaned_qrcod.q_rcode = product.qr_code
            WHERE TRIM(batch_id) = TRIM(:batchId)
              AND is_active = 1
              AND (is_deleted IS NULL OR is_deleted = 0)
              AND scaned_qrcod.q_rcode is null 
            ORDER BY product_id ASC
            LIMIT :limitCount
            """, nativeQuery = true)
    List<Product> findActiveBatchProductsLimit(@Param("batchId") String batchId,
                                               @Param("limitCount") int limitCount);

    @Query(value = """
            SELECT COUNT(*)
            FROM product
            LEFT JOIN scaned_qrcod ON scaned_qrcod.q_rcode = product.qr_code 
            WHERE TRIM(batch_id) = TRIM(:batchId)
              AND is_active = 1
              AND (is_deleted IS NULL OR is_deleted = 0)
              AND scaned_qrcod.q_rcode is null 
            """, nativeQuery = true)
    int countActiveBatchProducts(@Param("batchId") String batchId);
}