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
import com.bolsauda.backend.service.BusinessService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class BusinessServiceImpl implements BusinessService {
    private final BusinessRepository businessRepository;
    private final UserRepository userRepository;
    private final BusinessAccessService businessAccessService;

    public BusinessServiceImpl(
            BusinessRepository businessRepository,
            UserRepository userRepository,
            BusinessAccessService businessAccessService) {
        this.businessRepository = businessRepository;
        this.userRepository = userRepository;
        this.businessAccessService = businessAccessService;
    }

    @Override
    @Transactional
    public BusinessResponse createBusiness(BusinessCreateRequest request) {
        UUID ownerId = getAuthenticatedUserId();
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner not found: " + ownerId));
        if (!Boolean.TRUE.equals(owner.getActive())) {
            throw new InactiveOwnerException("An inactive user cannot own a new business");
        }
        Business business = new Business();
        business.setOwner(owner);
        applyRequest(business, request);
        business.setActive(true);
        return toResponse(businessRepository.save(business));
    }

    @Override
    public BusinessResponse getBusinessById(UUID businessId) {
        return toResponse(businessAccessService.getAuthorizedBusiness(businessId));
    }

    @Override
    public List<BusinessResponse> getMyBusinesses() {
        UUID ownerId = getAuthenticatedUserId();
        if (!userRepository.existsById(ownerId)) {
            throw new ResourceNotFoundException("Owner not found: " + ownerId);
        }
        return businessRepository.findByOwnerId(ownerId).stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public BusinessResponse updateBusiness(UUID businessId, BusinessUpdateRequest request) {
        Business business = businessAccessService.getAuthorizedBusiness(businessId);
        applyRequest(business, request);
        return toResponse(businessRepository.save(business));
    }

    @Override
    @Transactional
    public BusinessResponse deactivateBusiness(UUID businessId) {
        Business business = businessAccessService.getAuthorizedBusiness(businessId);
        business.setActive(false);
        return toResponse(businessRepository.save(business));
    }

    private UUID getAuthenticatedUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UUID userId)) {
            throw new AccessDeniedException("Authentication is required");
        }
        return userId;
    }

    private void applyRequest(Business business, BusinessCreateRequest request) {
        business.setBusinessName(request.getBusinessName().trim());
        business.setBusinessType(request.getBusinessType().trim());
        business.setPhoneNumber(optional(request.getPhoneNumber())); business.setEmail(email(request.getEmail()));
        business.setAddress(optional(request.getAddress())); business.setCity(optional(request.getCity()));
        business.setState(optional(request.getState())); business.setPincode(optional(request.getPincode()));
    }

    private void applyRequest(Business business, BusinessUpdateRequest request) {
        business.setBusinessName(request.getBusinessName().trim());
        business.setBusinessType(request.getBusinessType().trim());
        business.setPhoneNumber(optional(request.getPhoneNumber())); business.setEmail(email(request.getEmail()));
        business.setAddress(optional(request.getAddress())); business.setCity(optional(request.getCity()));
        business.setState(optional(request.getState())); business.setPincode(optional(request.getPincode()));
    }

    private String optional(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private String email(String value) { String result = optional(value); return result == null ? null : result.toLowerCase(Locale.ROOT); }

    private BusinessResponse toResponse(Business business) {
        User owner = business.getOwner();
        return new BusinessResponse(business.getId(), business.getBusinessName(), business.getBusinessType(), owner.getId(),
                owner.getFullName(), business.getPhoneNumber(), business.getEmail(), business.getAddress(), business.getCity(),
                business.getState(), business.getPincode(), business.getActive(), business.getCreatedAt(), business.getUpdatedAt());
    }
}
