package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.BusinessCreateRequest;
import com.bolsauda.backend.dto.request.BusinessUpdateRequest;
import com.bolsauda.backend.dto.response.BusinessResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.exception.InactiveOwnerException;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.BusinessRepository;
import com.bolsauda.backend.repository.UserRepository;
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
class BusinessServiceImplTest {
    @Mock private BusinessRepository businessRepository;
    @Mock private UserRepository userRepository;
    private BusinessServiceImpl businessService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        BusinessAccessService businessAccessService = new BusinessAccessService(businessRepository);
        businessService = new BusinessServiceImpl(businessRepository, userRepository, businessAccessService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsBusinessForAuthenticatedOwner() {
        UUID ownerId = UUID.randomUUID();
        UUID businessId = UUID.randomUUID();
        User owner = owner(ownerId, true);
        authenticateAs(ownerId);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(businessRepository.save(any(Business.class))).thenAnswer(i -> persisted(i.getArgument(0), businessId));

        BusinessResponse response = businessService.createBusiness(createRequest());

        ArgumentCaptor<Business> captor = ArgumentCaptor.forClass(Business.class);
        verify(businessRepository).save(captor.capture());
        assertThat(response.getId()).isEqualTo(businessId);
        assertThat(response.getOwnerId()).isEqualTo(ownerId);
        assertThat(captor.getValue().getOwner()).isSameAs(owner);
    }

    @Test
    void rejectsMissingOwner() {
        UUID ownerId = UUID.randomUUID();
        authenticateAs(ownerId);
        when(userRepository.findById(ownerId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> businessService.createBusiness(createRequest()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Owner not found: " + ownerId);
    }

    @Test
    void rejectsInactiveOwner() {
        UUID ownerId = UUID.randomUUID();
        authenticateAs(ownerId);
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner(ownerId, false)));
        assertThatThrownBy(() -> businessService.createBusiness(createRequest()))
                .isInstanceOf(InactiveOwnerException.class);
    }

    @Test
    void retrievesOwnedBusinessById() {
        UUID ownerId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        authenticateAs(ownerId);
        Business business = business(id, owner(ownerId, true));
        when(businessRepository.findById(id)).thenReturn(Optional.of(business));
        assertThat(businessService.getBusinessById(id).getId()).isEqualTo(id);
    }

    @Test
    void rejectsViewingAnotherUsersBusiness() {
        UUID authenticatedUserId = UUID.randomUUID();
        UUID otherOwnerId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        authenticateAs(authenticatedUserId);
        when(businessRepository.findById(id)).thenReturn(Optional.of(business(id, owner(otherOwnerId, true))));
        assertThatThrownBy(() -> businessService.getBusinessById(id))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void retrievesBusinessesForAuthenticatedOwner() {
        UUID ownerId = UUID.randomUUID();
        User owner = owner(ownerId, true);
        authenticateAs(ownerId);
        when(userRepository.existsById(ownerId)).thenReturn(true);
        when(businessRepository.findByOwnerId(ownerId)).thenReturn(List.of(business(UUID.randomUUID(), owner)));
        assertThat(businessService.getMyBusinesses()).hasSize(1);
    }

    @Test
    void updatesOwnedBusinessWithoutChangingOwner() {
        UUID ownerId = UUID.randomUUID();
        User owner = owner(ownerId, true);
        UUID businessId = UUID.randomUUID();
        Business business = business(businessId, owner);
        authenticateAs(ownerId);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));
        when(businessRepository.save(business)).thenReturn(business);
        BusinessUpdateRequest request = new BusinessUpdateRequest();
        request.setBusinessName("Updated Store");
        request.setBusinessType("Hardware");
        BusinessResponse response = businessService.updateBusiness(businessId, request);
        assertThat(response.getBusinessName()).isEqualTo("Updated Store");
        assertThat(business.getOwner()).isSameAs(owner);
    }

    @Test
    void deactivatesOwnedBusinessWithoutDeletingIt() {
        UUID ownerId = UUID.randomUUID();
        Business business = business(UUID.randomUUID(), owner(ownerId, true));
        authenticateAs(ownerId);
        when(businessRepository.findById(business.getId())).thenReturn(Optional.of(business));
        when(businessRepository.save(business)).thenReturn(business);
        assertThat(businessService.deactivateBusiness(business.getId()).getActive()).isFalse();
        verify(businessRepository).save(business);
    }

    private void authenticateAs(UUID userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, Collections.emptyList()));
    }

    private BusinessCreateRequest createRequest() {
        BusinessCreateRequest r = new BusinessCreateRequest();
        r.setBusinessName("Asha Hardware");
        r.setBusinessType("Hardware");
        return r;
    }

    private User owner(UUID id, boolean active) { User u = new User(); u.setId(id); u.setFullName("Asha Patel"); u.setActive(active); return u; }
    private Business persisted(Business business, UUID id) { business.setId(id); business.setCreatedAt(LocalDateTime.now()); business.setUpdatedAt(LocalDateTime.now()); return business; }
    private Business business(UUID id, User owner) { Business b = new Business(); b.setId(id); b.setBusinessName("Asha Hardware"); b.setBusinessType("Hardware"); b.setOwner(owner); b.setActive(true); b.setCreatedAt(LocalDateTime.now()); b.setUpdatedAt(LocalDateTime.now()); return b; }
}
