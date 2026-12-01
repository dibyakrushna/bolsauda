package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.SupplierCreateRequest;
import com.bolsauda.backend.dto.request.SupplierUpdateRequest;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Supplier;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.exception.DuplicateResourceException;
import com.bolsauda.backend.exception.InactiveBusinessException;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.BusinessRepository;
import com.bolsauda.backend.repository.SupplierRepository;
import com.bolsauda.backend.security.BusinessAccessService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupplierServiceImplTest {
    @Mock private SupplierRepository supplierRepository;
    @Mock private BusinessRepository businessRepository;
    private SupplierServiceImpl service;
    private UUID authenticatedUserId;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        authenticatedUserId = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(authenticatedUserId, null, Collections.emptyList()));
        service = new SupplierServiceImpl(supplierRepository, new BusinessAccessService(businessRepository));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test void createsSupplierForActiveBusinessWithNormalizedPhone() {
        UUID businessId = UUID.randomUUID(); Business business = business(businessId, true); UUID supplierId = UUID.randomUUID();
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.existsByBusinessIdAndPhoneNumber(businessId, "9876543210")).thenReturn(false);
        when(supplierRepository.save(any(Supplier.class))).thenAnswer(i -> persisted(i.getArgument(0), supplierId));
        assertThat(service.createSupplier(createRequest(businessId, "+91 98765-43210")).getId()).isEqualTo(supplierId);
        ArgumentCaptor<Supplier> c = ArgumentCaptor.forClass(Supplier.class); verify(supplierRepository).save(c.capture());
        assertThat(c.getValue().getPhoneNumber()).isEqualTo("9876543210");
    }

    @Test void rejectsMissingBusiness() {
        UUID businessId = UUID.randomUUID(); when(businessRepository.findById(businessId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createSupplier(createRequest(businessId, "9876543210"))).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test void rejectsInactiveBusiness() {
        UUID businessId = UUID.randomUUID(); when(businessRepository.findById(businessId)).thenReturn(Optional.of(business(businessId, false)));
        assertThatThrownBy(() -> service.createSupplier(createRequest(businessId, "9876543210"))).isInstanceOf(InactiveBusinessException.class);
    }

    @Test void rejectsUnauthorizedBusinessAccess() {
        UUID businessId = UUID.randomUUID();
        Business otherUsersBusiness = business(businessId, true, UUID.randomUUID());
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(otherUsersBusiness));
        assertThatThrownBy(() -> service.getSuppliersByBusiness(businessId)).isInstanceOf(AccessDeniedException.class);
    }

    @Test void rejectsDuplicatePhoneWithinBusiness() {
        UUID businessId = UUID.randomUUID(); when(businessRepository.findById(businessId)).thenReturn(Optional.of(business(businessId, true)));
        when(supplierRepository.existsByBusinessIdAndPhoneNumber(businessId, "9876543210")).thenReturn(true);
        assertThatThrownBy(() -> service.createSupplier(createRequest(businessId, "9876543210"))).isInstanceOf(DuplicateResourceException.class);
    }

    @Test void allowsSamePhoneInDifferentBusiness() {
        UUID secondBusiness = UUID.randomUUID();
        when(businessRepository.findById(secondBusiness)).thenReturn(Optional.of(business(secondBusiness, true)));
        when(supplierRepository.existsByBusinessIdAndPhoneNumber(secondBusiness, "9876543210")).thenReturn(false);
        when(supplierRepository.save(any(Supplier.class))).thenAnswer(i -> persisted(i.getArgument(0), UUID.randomUUID()));
        service.createSupplier(createRequest(secondBusiness, "9876543210"));
        verify(supplierRepository).existsByBusinessIdAndPhoneNumber(secondBusiness, "9876543210");
    }

    @Test void retrievesSupplierOnlyWithinCorrectBusiness() {
        UUID businessId = UUID.randomUUID(); UUID supplierId = UUID.randomUUID();
        Business business = business(businessId, true);
        Supplier supplier = supplier(supplierId, business);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplierId, businessId)).thenReturn(Optional.of(supplier));
        assertThat(service.getSupplierById(supplierId, businessId).getBusinessId()).isEqualTo(businessId);
    }

    @Test void doesNotExposeSupplierFromAnotherBusiness() {
        UUID supplierId = UUID.randomUUID(); UUID requestedBusinessId = UUID.randomUUID();
        when(businessRepository.findById(requestedBusinessId)).thenReturn(Optional.of(business(requestedBusinessId, true)));
        when(supplierRepository.findByIdAndBusinessId(supplierId, requestedBusinessId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getSupplierById(supplierId, requestedBusinessId)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test void updatesSupplierWithoutChangingBusiness() {
        UUID businessId = UUID.randomUUID(); Business business = business(businessId, true); Supplier supplier = supplier(UUID.randomUUID(), business);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplier.getId(), businessId)).thenReturn(Optional.of(supplier));
        when(supplierRepository.save(supplier)).thenReturn(supplier);
        SupplierUpdateRequest request = updateRequest("New Supplier", "9876543210");
        service.updateSupplier(supplier.getId(), businessId, request);
        assertThat(supplier.getSupplierName()).isEqualTo("New Supplier"); assertThat(supplier.getBusiness()).isSameAs(business);
    }

    @Test void deactivatesSupplierWithoutDeletingIt() {
        UUID businessId = UUID.randomUUID(); Business business = business(businessId, true); Supplier supplier = supplier(UUID.randomUUID(), business);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.findByIdAndBusinessId(supplier.getId(), businessId)).thenReturn(Optional.of(supplier));
        when(supplierRepository.save(supplier)).thenReturn(supplier);
        assertThat(service.deactivateSupplier(supplier.getId(), businessId).getActive()).isFalse(); verify(supplierRepository).save(supplier);
    }

    @Test void searchesOnlyWithinBusiness() {
        UUID businessId = UUID.randomUUID(); Business business = business(businessId, true);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(supplierRepository.searchByBusinessIdAndKeyword(businessId, "asha")).thenReturn(List.of(supplier(UUID.randomUUID(), business)));
        assertThat(service.searchSuppliers(businessId, "Asha")).hasSize(1); verify(supplierRepository).searchByBusinessIdAndKeyword(businessId, "asha");
    }

    private SupplierCreateRequest createRequest(UUID businessId, String phone) { SupplierCreateRequest r = new SupplierCreateRequest(); r.setSupplierName("Asha Traders"); r.setBusinessId(businessId); r.setPhoneNumber(phone); return r; }
    private SupplierUpdateRequest updateRequest(String name, String phone) { SupplierUpdateRequest r = new SupplierUpdateRequest(); r.setSupplierName(name); r.setPhoneNumber(phone); return r; }
    private Business business(UUID id, boolean active) { return business(id, active, authenticatedUserId); }
    private Business business(UUID id, boolean active, UUID ownerId) {
        User owner = new User(); owner.setId(ownerId);
        Business b = new Business(); b.setId(id); b.setBusinessName("Asha Hardware"); b.setActive(active); b.setOwner(owner);
        return b;
    }
    private Supplier supplier(UUID id, Business business) { Supplier s = new Supplier(); s.setId(id); s.setBusiness(business); s.setSupplierName("Asha Traders"); s.setPhoneNumber("9876543210"); s.setActive(true); s.setCreatedAt(LocalDateTime.now()); s.setUpdatedAt(LocalDateTime.now()); return s; }
    private Supplier persisted(Supplier supplier, UUID id) { supplier.setId(id); supplier.setCreatedAt(LocalDateTime.now()); supplier.setUpdatedAt(LocalDateTime.now()); return supplier; }
}
