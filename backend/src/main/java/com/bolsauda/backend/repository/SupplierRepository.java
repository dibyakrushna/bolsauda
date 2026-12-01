package com.bolsauda.backend.repository;

import com.bolsauda.backend.entity.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SupplierRepository extends JpaRepository<Supplier, UUID> {
    Optional<Supplier> findByIdAndBusinessId(UUID id, UUID businessId);
    List<Supplier> findByBusinessId(UUID businessId);
    boolean existsByIdAndBusinessId(UUID id, UUID businessId);
    boolean existsByBusinessIdAndPhoneNumber(UUID businessId, String phoneNumber);

    @Query("select s from Supplier s where s.business.id = :businessId and " +
            "(lower(s.supplierName) like lower(concat('%', :keyword, '%')) or s.phoneNumber like concat('%', :keyword, '%'))")
    List<Supplier> searchByBusinessIdAndKeyword(@Param("businessId") UUID businessId, @Param("keyword") String keyword);
}
