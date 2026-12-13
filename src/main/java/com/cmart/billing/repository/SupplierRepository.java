package com.cmart.billing.repository;

import com.cmart.billing.entity.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    Optional<Supplier> findFirstBySupplierNameIgnoreCaseAndDeleted(String supplierName, Integer deleted);

    @Query("SELECT s.supplierCode FROM Supplier s WHERE s.supplierCode LIKE 'SUP-%'")
    List<String> findAllSupplierCodes();

    List<Supplier> findByDeletedOrderBySupplierIdDesc(Integer deleted);
}