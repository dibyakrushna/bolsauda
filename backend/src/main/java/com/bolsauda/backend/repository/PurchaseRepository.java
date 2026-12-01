package com.bolsauda.backend.repository;

import com.bolsauda.backend.entity.Purchase;
import com.bolsauda.backend.entity.enums.PurchaseStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PurchaseRepository extends JpaRepository<Purchase, UUID> {

    @EntityGraph(attributePaths = {"items", "items.product"})
    Optional<Purchase> findByIdAndBusinessId(UUID id, UUID businessId);

    List<Purchase> findByBusinessId(UUID businessId);

    List<Purchase> findBySupplierIdAndBusinessId(UUID supplierId, UUID businessId);

    List<Purchase> findByStatusAndBusinessId(PurchaseStatus status, UUID businessId);
}
