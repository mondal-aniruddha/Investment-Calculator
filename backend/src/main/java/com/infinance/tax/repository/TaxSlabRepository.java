package com.infinance.tax.repository;

import com.infinance.tax.entity.TaxSlabEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaxSlabRepository extends JpaRepository<TaxSlabEntity, Long> {

    List<TaxSlabEntity> findByFinancialYearOrderByRegimeAscSlabOrderAsc(String financialYear);

    List<TaxSlabEntity> findByFinancialYearAndRegimeOrderBySlabOrderAsc(String financialYear, String regime);

    /**
     * Finds slabs by financial year, regime, and age category, ordered by slab order.
     * Used to load age-specific old regime slabs (NORMAL_BELOW_60, SENIOR_60_TO_80,
     * SUPER_SENIOR_ABOVE_80) and new regime slabs (ALL).
     */
    List<TaxSlabEntity> findByFinancialYearAndRegimeAndAgeCategoryOrderBySlabOrderAsc(
            String financialYear, String regime, String ageCategory);
}
