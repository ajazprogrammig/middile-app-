package com.cmart.billing.repository;

import com.cmart.billing.entity.SupplierItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierItemRepository extends JpaRepository<SupplierItem, Long> {
}