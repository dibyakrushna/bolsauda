package com.bolsauda.backend.repository;

import com.bolsauda.backend.entity.PurchaseItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PurchaseItemRepository extends JpaRepository<PurchaseItem, UUID> {

    @EntityGraph(attributePaths = {"product"})
    List<PurchaseItem> findByPurchaseId(UUID purchaseId);
}
