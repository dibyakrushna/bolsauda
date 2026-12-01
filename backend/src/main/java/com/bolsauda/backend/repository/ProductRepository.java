package com.bolsauda.backend.repository;

import com.bolsauda.backend.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findByIdAndBusinessId(UUID id, UUID businessId);

    List<Product> findByBusinessId(UUID businessId);

    boolean existsByBusinessIdAndSku(UUID businessId, String sku);

    @Query("select p from Product p where p.business.id = :businessId and " +
            "(lower(p.productName) like lower(concat('%', :keyword, '%')) " +
            "or lower(p.sku) like lower(concat('%', :keyword, '%')))")
    List<Product> searchByBusinessIdAndKeyword(
            @Param("businessId") UUID businessId,
            @Param("keyword") String keyword);
}
