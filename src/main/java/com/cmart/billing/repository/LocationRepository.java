package com.cmart.billing.repository;

import com.cmart.billing.entity.Location;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface LocationRepository extends JpaRepository<Location, Long> {

    List<Location> findByDeletedAndActiveOrderByLocationIdDesc(Integer deleted, Integer active);

    @Query("SELECT l.stateCode FROM Location l WHERE l.stateCode LIKE 'ST-%'")
    List<String> findAllStateCodes();

    @Query("SELECT l.districtCode FROM Location l WHERE l.districtCode LIKE 'DST-%'")
    List<String> findAllDistrictCodes();
}