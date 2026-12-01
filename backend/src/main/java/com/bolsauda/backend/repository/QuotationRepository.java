package com.bolsauda.backend.repository;

import com.bolsauda.backend.entity.Quotation;
import com.bolsauda.backend.entity.enums.QuotationStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuotationRepository extends JpaRepository<Quotation, UUID> {

    @EntityGraph(attributePaths = {"business", "supplier", "items", "items.product"})
    @Query("select distinct q from Quotation q where q.id = :id and q.business.id = :businessId")
    Optional<Quotation> findByIdAndBusinessIdWithItems(
            @Param("id") UUID id,
            @Param("businessId") UUID businessId);

    @EntityGraph(attributePaths = {"business", "supplier", "items", "items.product"})
    @Query("select distinct q from Quotation q where q.business.id = :businessId order by q.quotationDate desc, q.createdAt desc")
    List<Quotation> findByBusinessId(@Param("businessId") UUID businessId);

    @EntityGraph(attributePaths = {"business", "supplier", "items", "items.product"})
    @Query("select distinct q from Quotation q where q.supplier.id = :supplierId and q.business.id = :businessId order by q.quotationDate desc")
    List<Quotation> findBySupplierIdAndBusinessId(
            @Param("supplierId") UUID supplierId,
            @Param("businessId") UUID businessId);

    @EntityGraph(attributePaths = {"business", "supplier", "items", "items.product"})
    @Query("select distinct q from Quotation q where q.status = :status and q.business.id = :businessId order by q.quotationDate desc")
    List<Quotation> findByStatusAndBusinessId(
            @Param("status") QuotationStatus status,
            @Param("businessId") UUID businessId);

    /**
     * Loads only confirmed quotations containing the requested product, together
     * with the matching item, product, supplier, and business in one query.
     * The item collection intentionally contains only the item being compared.
     */
    @Query("select distinct q from Quotation q " +
            "join fetch q.business " +
            "join fetch q.supplier " +
            "join fetch q.items qi " +
            "join fetch qi.product " +
            "where q.business.id = :businessId " +
            "and qi.product.id = :productId " +
            "and q.status = com.bolsauda.backend.entity.enums.QuotationStatus.CONFIRMED " +
            "order by q.quotationDate desc, q.createdAt desc")
    List<Quotation> findConfirmedByBusinessIdAndProductIdForComparison(
            @Param("businessId") UUID businessId,
            @Param("productId") UUID productId);
}
