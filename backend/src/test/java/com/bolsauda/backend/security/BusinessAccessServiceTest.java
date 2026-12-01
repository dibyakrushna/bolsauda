package com.bolsauda.backend.security;

import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.User;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.BusinessRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BusinessAccessServiceTest {

    @Mock
    private BusinessRepository businessRepository;

    private BusinessAccessService businessAccessService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        businessAccessService = new BusinessAccessService(businessRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsAuthorizedBusinessForOwner() {
        UUID userId = UUID.randomUUID();
        UUID businessId = UUID.randomUUID();
        authenticateAs(userId);

        Business business = business(businessId, userId);
        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business));

        Business result = businessAccessService.getAuthorizedBusiness(businessId);

        assertThat(result).isSameAs(business);
    }

    @Test
    void rejectsWhenBusinessDoesNotExist() {
        UUID userId = UUID.randomUUID();
        UUID businessId = UUID.randomUUID();
        authenticateAs(userId);

        when(businessRepository.findById(businessId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> businessAccessService.getAuthorizedBusiness(businessId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsWhenBusinessBelongsToAnotherUser() {
        UUID authenticatedUserId = UUID.randomUUID();
        UUID otherOwnerId = UUID.randomUUID();
        UUID businessId = UUID.randomUUID();
        authenticateAs(authenticatedUserId);

        when(businessRepository.findById(businessId)).thenReturn(Optional.of(business(businessId, otherOwnerId)));

        assertThatThrownBy(() -> businessAccessService.getAuthorizedBusiness(businessId))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void rejectsWhenUnauthenticated() {
        UUID businessId = UUID.randomUUID();

        assertThatThrownBy(() -> businessAccessService.getAuthorizedBusiness(businessId))
                .isInstanceOf(AccessDeniedException.class);
    }

    private void authenticateAs(UUID userId) {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(userId, null, Collections.emptyList());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private Business business(UUID businessId, UUID ownerId) {
        User owner = new User();
        owner.setId(ownerId);
        Business business = new Business();
        business.setId(businessId);
        business.setBusinessName("Asha Hardware");
        business.setOwner(owner);
        return business;
    }
}
