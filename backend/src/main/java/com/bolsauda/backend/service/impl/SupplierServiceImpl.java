package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.SupplierCreateRequest;
import com.bolsauda.backend.dto.request.SupplierUpdateRequest;
import com.bolsauda.backend.dto.response.SupplierResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.entity.Supplier;
import com.bolsauda.backend.exception.DuplicateResourceException;
import com.bolsauda.backend.exception.InactiveBusinessException;
import com.bolsauda.backend.exception.ResourceNotFoundException;
import com.bolsauda.backend.repository.SupplierRepository;
import com.bolsauda.backend.security.BusinessAccessService;
import com.bolsauda.backend.service.SupplierService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class SupplierServiceImpl implements SupplierService {
    private final SupplierRepository supplierRepository;
    private final BusinessAccessService businessAccessService;
    public SupplierServiceImpl(SupplierRepository supplierRepository, BusinessAccessService businessAccessService) {
        this.supplierRepository = supplierRepository;
        this.businessAccessService = businessAccessService;
    }

    @Override @Transactional
    public SupplierResponse createSupplier(SupplierCreateRequest request) {
        Business business = businessAccessService.getAuthorizedBusiness(request.getBusinessId());
        if (!Boolean.TRUE.equals(business.getActive())) throw new InactiveBusinessException("An inactive business cannot have new suppliers");
        String phone = normalizedPhone(request.getPhoneNumber());
        if (supplierRepository.existsByBusinessIdAndPhoneNumber(business.getId(), phone)) {
            throw new DuplicateResourceException("A supplier with this phone number already exists for this business");
        }
        Supplier supplier = new Supplier(); supplier.setBusiness(business); supplier.setActive(true); apply(supplier, request, phone);
        return toResponse(supplierRepository.save(supplier));
    }

    @Override public SupplierResponse getSupplierById(UUID supplierId, UUID businessId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        return toResponse(findSupplier(supplierId, businessId));
    }

    @Override public List<SupplierResponse> getSuppliersByBusiness(UUID businessId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        return supplierRepository.findByBusinessId(businessId).stream().map(this::toResponse).toList();
    }

    @Override @Transactional
    public SupplierResponse updateSupplier(UUID supplierId, UUID businessId, SupplierUpdateRequest request) {
        businessAccessService.getAuthorizedBusiness(businessId);
        Supplier supplier = findSupplier(supplierId, businessId);
        String phone = normalizedPhone(request.getPhoneNumber());
        if (!phone.equals(supplier.getPhoneNumber()) && supplierRepository.existsByBusinessIdAndPhoneNumber(businessId, phone)) {
            throw new DuplicateResourceException("A supplier with this phone number already exists for this business");
        }
        apply(supplier, request, phone);
        return toResponse(supplierRepository.save(supplier));
    }

    @Override @Transactional
    public SupplierResponse deactivateSupplier(UUID supplierId, UUID businessId) {
        businessAccessService.getAuthorizedBusiness(businessId);
        Supplier supplier = findSupplier(supplierId, businessId); supplier.setActive(false);
        return toResponse(supplierRepository.save(supplier));
    }

    @Override public List<SupplierResponse> searchSuppliers(UUID businessId, String keyword) {
        businessAccessService.getAuthorizedBusiness(businessId);
        String search = keyword == null ? "" : keyword.trim();
        return supplierRepository.searchByBusinessIdAndKeyword(businessId, normalizedSearch(search)).stream().map(this::toResponse).toList();
    }

    private Supplier findSupplier(UUID supplierId, UUID businessId) { return supplierRepository.findByIdAndBusinessId(supplierId, businessId).orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + supplierId)); }
    private String normalizedPhone(String phone) {
        String result = phone == null ? "" : phone.replaceAll("\\D", "");
        if (result.isBlank()) throw new IllegalArgumentException("Phone number must contain digits");
        return result.length() == 12 && result.startsWith("91") ? result.substring(2) : result;
    }
    private String normalizedSearch(String keyword) {
        String digits = keyword.replaceAll("\\D", "");
        return digits.isBlank() ? keyword.toLowerCase(Locale.ROOT) : normalizedPhone(digits);
    }
    private String optional(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private String email(String value) { String result = optional(value); return result == null ? null : result.toLowerCase(Locale.ROOT); }
    private void apply(Supplier s, SupplierCreateRequest r, String phone) { s.setSupplierName(r.getSupplierName().trim()); s.setContactPerson(optional(r.getContactPerson())); s.setPhoneNumber(phone); s.setAlternatePhone(optional(r.getAlternatePhone())); s.setEmail(email(r.getEmail())); s.setAddress(optional(r.getAddress())); s.setCity(optional(r.getCity())); s.setState(optional(r.getState())); s.setNotes(optional(r.getNotes())); }
    private void apply(Supplier s, SupplierUpdateRequest r, String phone) { s.setSupplierName(r.getSupplierName().trim()); s.setContactPerson(optional(r.getContactPerson())); s.setPhoneNumber(phone); s.setAlternatePhone(optional(r.getAlternatePhone())); s.setEmail(email(r.getEmail())); s.setAddress(optional(r.getAddress())); s.setCity(optional(r.getCity())); s.setState(optional(r.getState())); s.setNotes(optional(r.getNotes())); }
    private SupplierResponse toResponse(Supplier s) { Business b = s.getBusiness(); return new SupplierResponse(s.getId(), s.getSupplierName(), b.getId(), b.getBusinessName(), s.getContactPerson(), s.getPhoneNumber(), s.getAlternatePhone(), s.getEmail(), s.getAddress(), s.getCity(), s.getState(), s.getNotes(), s.getActive(), s.getCreatedAt(), s.getUpdatedAt()); }
}
