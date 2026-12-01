package com.bolsauda.backend.repository;

import com.bolsauda.backend.entity.QuotationItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface QuotationItemRepository extends JpaRepository<QuotationItem, UUID> {

    @Query("select qi from QuotationItem qi join fetch qi.product where qi.quotation.id = :quotationId")
    List<QuotationItem> findByQuotationIdWithProduct(@Param("quotationId") UUID quotationId);
}
