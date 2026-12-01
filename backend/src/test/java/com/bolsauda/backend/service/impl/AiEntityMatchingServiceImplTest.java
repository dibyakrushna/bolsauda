package com.bolsauda.backend.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bolsauda.backend.dto.response.AiExtractedQuotationItemResponse;
import com.bolsauda.backend.dto.response.AiExtractedQuotationResponse;
import com.bolsauda.backend.dto.response.AiMatchStatus;
import com.bolsauda.backend.dto.response.AiQuotationMatchResponse;
import com.bolsauda.backend.dto.response.ProductResponse;
import com.bolsauda.backend.dto.response.SupplierResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.enums.ProductUnit;
import com.bolsauda.backend.security.BusinessAccessService;
import com.bolsauda.backend.service.ProductService;
import com.bolsauda.backend.service.SupplierService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;

class AiEntityMatchingServiceImplTest {

    private BusinessAccessService businessAccessService;
    private SupplierService supplierService;
    private ProductService productService;
    private AiEntityMatchingServiceImpl service;

    private UUID businessId;
    private Business business;

    @BeforeEach
    void setUp() {
        businessAccessService = Mockito.mock(BusinessAccessService.class);
        supplierService = Mockito.mock(SupplierService.class);
        productService = Mockito.mock(ProductService.class);
        service = new AiEntityMatchingServiceImpl(businessAccessService, supplierService, productService);

        businessId = UUID.randomUUID();
        business = new Business();
        business.setId(businessId);
        business.setBusinessName("Ramesh Hardware");
    }

    @Test
    void matchesExactSupplierAndProductsForAuthorizedBusiness() {
        UUID supplierId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        when(businessAccessService.getAuthorizedBusiness(businessId)).thenReturn(business);
        when(supplierService.getSuppliersByBusiness(businessId))
                .thenReturn(List.of(supplier(supplierId, businessId, "Shree Ganesh Traders", true)));
        when(productService.getProductsByBusiness(businessId))
                .thenReturn(List.of(product(productId, businessId, "OPC 53 Cement", true)));

        AiExtractedQuotationResponse quotation = quotation(
                "  shree ganesh   traders ",
                List.of(item("OPC 53 Cement", ProductUnit.BAG)));

        AiQuotationMatchResponse result = service.matchQuotationEntities(businessId, quotation);

        assertEquals(businessId, result.getBusinessId());
        assertEquals(AiMatchStatus.MATCHED, result.getSupplierMatch().getStatus());
        assertEquals(supplierId, result.getSupplierMatch().getMatchedId());
        assertFalse(result.getSupplierMatch().isRequiresManualSelection());
        assertEquals(1, result.getItems().size());
        assertEquals(AiMatchStatus.MATCHED, result.getItems().get(0).getProductMatch().getStatus());
        assertEquals(productId, result.getItems().get(0).getProductMatch().getMatchedId());
        assertFalse(result.isRequiresManualSelection());
        assertTrue(result.getWarnings().isEmpty());

        verify(supplierService, never()).createSupplier(any());
        verify(productService, never()).createProduct(any());
    }

    @Test
    void rejectsUnauthorizedBusinessAccessAndDoesNotQueryEntities() {
        when(businessAccessService.getAuthorizedBusiness(businessId))
                .thenThrow(new AccessDeniedException("You do not have access to this business"));

        AiExtractedQuotationResponse quotation = quotation("Shree Ganesh Traders", List.of());

        assertThrows(AccessDeniedException.class, () -> service.matchQuotationEntities(businessId, quotation));
        verifyNoInteractions(supplierService, productService);
    }

    @Test
    void marksAmbiguousAndUnmatchedEntitiesForManualSelection() {
        UUID product1 = UUID.randomUUID();
        UUID product2 = UUID.randomUUID();

        when(businessAccessService.getAuthorizedBusiness(businessId)).thenReturn(business);
        when(supplierService.getSuppliersByBusiness(businessId)).thenReturn(List.of());
        when(productService.getProductsByBusiness(businessId)).thenReturn(List.of(
                product(product1, businessId, "TMT Bar 10mm", true),
                product(product2, businessId, "TMT Bar 12mm", true)));

        AiExtractedQuotationResponse quotation = quotation(
                "Unknown Supplier",
                List.of(item("TMT Bar", ProductUnit.KG)));

        AiQuotationMatchResponse result = service.matchQuotationEntities(businessId, quotation);

        assertEquals(AiMatchStatus.UNMATCHED, result.getSupplierMatch().getStatus());
        assertNull(result.getSupplierMatch().getMatchedId());
        assertTrue(result.getSupplierMatch().isRequiresManualSelection());

        assertEquals(AiMatchStatus.AMBIGUOUS, result.getItems().get(0).getProductMatch().getStatus());
        assertNull(result.getItems().get(0).getProductMatch().getMatchedId());
        assertTrue(result.getItems().get(0).getProductMatch().isRequiresManualSelection());
        assertEquals(2, result.getItems().get(0).getProductMatch().getCandidates().size());

        assertTrue(result.isRequiresManualSelection());
        assertEquals(2, result.getWarnings().size());
    }

    @Test
    void preventsCrossBusinessMatchingAndIgnoresInactiveRecords() {
        UUID otherBusinessId = UUID.randomUUID();
        UUID otherSupplierId = UUID.randomUUID();
        UUID inactiveProductId = UUID.randomUUID();

        when(businessAccessService.getAuthorizedBusiness(businessId)).thenReturn(business);
        when(supplierService.getSuppliersByBusiness(businessId))
                .thenReturn(List.of(supplier(otherSupplierId, otherBusinessId, "Shree Ganesh Traders", true)));
        when(productService.getProductsByBusiness(businessId))
                .thenReturn(List.of(product(inactiveProductId, businessId, "OPC 53 Cement", false)));

        AiExtractedQuotationResponse quotation = quotation(
                "Shree Ganesh Traders",
                List.of(item("OPC 53 Cement", ProductUnit.BAG)));

        AiQuotationMatchResponse result = service.matchQuotationEntities(businessId, quotation);

        assertEquals(AiMatchStatus.UNMATCHED, result.getSupplierMatch().getStatus());
        assertNull(result.getSupplierMatch().getMatchedId());
        assertEquals(AiMatchStatus.UNMATCHED, result.getItems().get(0).getProductMatch().getStatus());
        assertNull(result.getItems().get(0).getProductMatch().getMatchedId());
        assertTrue(result.isRequiresManualSelection());
    }

    private SupplierResponse supplier(UUID id, UUID ownerBusinessId, String name, boolean active) {
        LocalDateTime now = LocalDateTime.now();
        return new SupplierResponse(
                id, name, ownerBusinessId, "Business", null, "9999999999",
                null, null, null, null, null, null, active, now, now);
    }

    private ProductResponse product(UUID id, UUID ownerBusinessId, String name, boolean active) {
        LocalDateTime now = LocalDateTime.now();
        return new ProductResponse(
                id, name, ownerBusinessId, "Business", "Cement", null,
                ProductUnit.BAG, null, active, now, now);
    }

    private AiExtractedQuotationItemResponse item(String productName, ProductUnit unit) {
        AiExtractedQuotationItemResponse item = new AiExtractedQuotationItemResponse();
        item.setProductName(productName);
        item.setQuantity(new BigDecimal("10"));
        item.setUnit(unit);
        item.setUnitPrice(new BigDecimal("400.00"));
        return item;
    }

    private AiExtractedQuotationResponse quotation(
            String supplierName,
            List<AiExtractedQuotationItemResponse> items) {
        AiExtractedQuotationResponse response = new AiExtractedQuotationResponse();
        response.setSupplierName(supplierName);
        response.setItems(items);
        response.setWarnings(List.of());
        return response;
    }
}
