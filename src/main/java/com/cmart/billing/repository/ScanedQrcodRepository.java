package com.cmart.billing.repository;

import com.cmart.billing.entity.ScanedQrcod;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScanedQrcodRepository extends JpaRepository<ScanedQrcod, Long> {
    boolean existsByqRcode(String qRcode);
}