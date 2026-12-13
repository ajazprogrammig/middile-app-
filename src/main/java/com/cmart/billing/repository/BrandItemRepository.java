package com.cmart.billing.repository;

import com.cmart.billing.entity.BrandItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BrandItemRepository extends JpaRepository<BrandItem, Long> {
}