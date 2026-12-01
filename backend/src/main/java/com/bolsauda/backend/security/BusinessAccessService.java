package com.bolsauda.backend.security;

import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.BusinessRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class BusinessAccessService {

    private final BusinessRepository businessRepository;

    public BusinessAccessService(BusinessRepository businessRepository) {
        this.businessRepository = businessRepository;
    }

    public Business getAuthorizedBusiness(UUID businessId) {
        if (businessId == null) {
            throw new IllegalArgumentException("Business ID is required");
        }

        UUID authenticatedUserId = getAuthenticatedUserId();
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + businessId));

        if (business.getOwner() == null || !authenticatedUserId.equals(business.getOwner().getId())) {
            throw new AccessDeniedException("You do not have access to this business");
        }

        return business;
    }

    private UUID getAuthenticatedUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UUID userId)) {
            throw new AccessDeniedException("Authentication is required");
        }
        return userId;
    }
}
