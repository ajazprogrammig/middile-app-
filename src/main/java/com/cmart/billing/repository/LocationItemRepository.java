package com.cmart.billing.repository;

import com.cmart.billing.entity.LocationItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationItemRepository extends JpaRepository<LocationItem, Long> {
}