package com.bolsauda.backend.service.impl;

import com.bolsauda.backend.dto.request.AiApproveCreateRequest;
import com.bolsauda.backend.dto.request.AiApproveCreateRequest.ApproveCreateItemRequest;
import com.bolsauda.backend.dto.request.AiApproveCreateRequest.BuyerBusinessApproval;
import com.bolsauda.backend.dto.request.AiApproveCreateRequest.SupplierApproval;
import com.bolsauda.backend.dto.request.AiRecordAction;
import com.bolsauda.backend.dto.request.AiRecordCheckRequest;
import com.bolsauda.backend.dto.request.AiRecordCheckRequest.AiRecordCheckItemRequest;
import com.bolsauda.backend.dto.request.BusinessCreateRequest;
import com.bolsauda.backend.dto.request.ProductCreateRequest;
import com.bolsauda.backend.dto.request.QuotationCreateRequest;
import com.bolsauda.backend.dto.request.QuotationItemRequest;
import com.bolsauda.backend.dto.request.SupplierCreateRequest;
import com.bolsauda.backend.dto.response.AiApproveCreateResponse;
import com.bolsauda.backend.dto.response.AiMatchCandidateResponse;
import com.bolsauda.backend.dto.response.AiRecordCheckResponse;
import com.bolsauda.backend.dto.response.AiRecordCheckResponse.AiRecordEntityCheck;
import com.bolsauda.backend.dto.response.AiRecordCheckResponse.AiRecordItemCheck;
import com.bolsauda.backend.dto.response.AiRecordStatus;
import com.bolsauda.backend.dto.response.BusinessResponse;
import com.bolsauda.backend.dto.response.ProductResponse;
import com.bolsauda.backend.dto.response.QuotationResponse;
import com.bolsauda.backend.dto.response.SupplierResponse;
import com.bolsauda.backend.entity.Business;
import com.bolsauda.backend.exception.DuplicateResourceException;
import com.bolsauda.backend.repository.ProductRepository;
import com.bolsauda.backend.repository.SupplierRepository;
import com.bolsauda.backend.security.BusinessAccessService;
import com.bolsauda.backend.service.AiApprovalWorkflowService;
import com.bolsauda.backend.service.BusinessService;
import com.bolsauda.backend.service.ProductService;
import com.bolsauda.backend.service.QuotationService;
import com.bolsauda.backend.service.SupplierService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates pre-approval duplicate/existence inspection and atomic creation of approved
 * buyer business, supplier, product, and quotation records within a single database transaction.
 */
@Service
public class AiApprovalWorkflowServiceImpl implements AiApprovalWorkflowService {

    private static final double SIMILARITY_CANDIDATE_THRESHOLD = 0.70;
    private static final int MAX_CANDIDATES = 5;

    private final BusinessAccessService businessAccessService;
    private final BusinessService businessService;
    private final SupplierService supplierService;
    private final ProductService productService;
    private final QuotationService quotationService;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;

    public AiApprovalWorkflowServiceImpl(
            BusinessAccessService businessAccessService,
            BusinessService businessService,
            SupplierService supplierService,
            ProductService productService,
            QuotationService quotationService,
            SupplierRepository supplierRepository,
            ProductRepository productRepository) {
        this.businessAccessService = businessAccessService;
        this.businessService = businessService;
        this.supplierService = supplierService;
        this.productService = productService;
        this.quotationService = quotationService;
        this.supplierRepository = supplierRepository;
        this.productRepository = productRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AiRecordCheckResponse checkRecords(AiRecordCheckRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Record check request is required");
        }

        List<String> warnings = new ArrayList<>();
        AiRecordEntityCheck businessCheck = evaluateBusiness(request, warnings);

        UUID existingBusinessId = businessCheck.getStatus() == AiRecordStatus.EXISTING
                ? businessCheck.getMatchedId()
                : null;

        List<SupplierResponse> activeSuppliers = existingBusinessId != null
                ? supplierService.getSuppliersByBusiness(existingBusinessId).stream()
                        .filter(s -> Boolean.TRUE.equals(s.getActive()))
                        .toList()
                : List.of();

        List<ProductResponse> activeProducts = existingBusinessId != null
                ? productService.getProductsByBusiness(existingBusinessId).stream()
                        .filter(p -> Boolean.TRUE.equals(p.getActive()))
                        .toList()
                : List.of();

        AiRecordEntityCheck supplierCheck = evaluateSupplier(request, activeSuppliers, warnings);

        List<AiRecordItemCheck> itemChecks = new ArrayList<>();
        List<AiRecordCheckItemRequest> items = request.getItems() != null ? request.getItems() : List.of();
        for (int i = 0; i < items.size(); i++) {
            AiRecordEntityCheck productCheck = evaluateProduct(i, items.get(i), activeProducts, warnings);
            itemChecks.add(new AiRecordItemCheck(i, productCheck));
        }

        boolean canApproveAndCreate = isApprovableStatus(businessCheck.getStatus())
                && isApprovableStatus(supplierCheck.getStatus())
                && !itemChecks.isEmpty()
                && itemChecks.stream().allMatch(item -> isApprovableStatus(item.getProductCheck().getStatus()));

        return new AiRecordCheckResponse(
                businessCheck,
                supplierCheck,
                itemChecks,
                canApproveAndCreate,
                warnings);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiApproveCreateResponse approveAndCreateRecords(AiApproveCreateRequest request) {
        if (request == null || !Boolean.TRUE.equals(request.getApproved())) {
            throw new IllegalArgumentException("Explicit user approval is required before creating records");
        }

        BuyerBusinessApproval businessReq = request.getBusiness();
        SupplierApproval supplierReq = request.getSupplier();

        // 1. Resolve or create buyer business strictly under authenticated owner
        UUID businessId;
        String businessName;
        boolean businessCreated = false;

        if (businessReq.getAction() == AiRecordAction.REUSE) {
            if (businessReq.getExistingBusinessId() == null) {
                throw new IllegalArgumentException("Existing buyer business ID is required to reuse business");
            }
            Business authorized = businessAccessService.getAuthorizedBusiness(businessReq.getExistingBusinessId());
            if (!Boolean.TRUE.equals(authorized.getActive())) {
                throw new IllegalArgumentException("Selected buyer business is inactive");
            }
            businessId = authorized.getId();
            businessName = authorized.getBusinessName();
        } else {
            if (!Boolean.TRUE.equals(businessReq.getConfirmedCreate())) {
                throw new IllegalArgumentException(
                        "Explicit confirmation is required to create a new buyer business");
            }
            String newBizName = trimToNull(businessReq.getBusinessName());
            String newBizType = trimToNull(businessReq.getBusinessType());
            if (newBizName == null || newBizType == null) {
                throw new IllegalArgumentException(
                        "Buyer business name and business type are required to create a business");
            }
            String enterprise = trimToNull(supplierReq.getEnterpriseName());
            if (enterprise != null && normalize(newBizName).equals(normalize(enterprise))) {
                throw new IllegalArgumentException(
                        "Buyer business name matches the supplier's enterprise name; confirm you selected your own buyer business");
            }
            boolean dupBiz = businessService.getMyBusinesses().stream()
                    .filter(b -> Boolean.TRUE.equals(b.getActive()))
                    .anyMatch(b -> normalize(b.getBusinessName()).equals(normalize(newBizName)));
            if (dupBiz) {
                throw new DuplicateResourceException(
                        "A buyer business named '" + newBizName + "' already exists; select it instead");
            }

            BusinessCreateRequest bizCreate = new BusinessCreateRequest();
            bizCreate.setBusinessName(newBizName);
            bizCreate.setBusinessType(newBizType);
            bizCreate.setPhoneNumber(trimToNull(businessReq.getPhoneNumber()));
            bizCreate.setCity(trimToNull(businessReq.getCity()));
            bizCreate.setState(trimToNull(businessReq.getState()));

            BusinessResponse createdBiz = businessService.createBusiness(bizCreate);
            businessId = createdBiz.getId();
            businessName = createdBiz.getBusinessName();
            businessCreated = true;
        }

        // 2. Reuse or create supplier belonging strictly to resolved buyer business
        UUID supplierId;
        String supplierName;
        boolean supplierCreated = false;

        List<SupplierResponse> businessSuppliers = supplierService.getSuppliersByBusiness(businessId).stream()
                .filter(s -> Boolean.TRUE.equals(s.getActive()))
                .toList();

        if (supplierReq.getAction() == AiRecordAction.REUSE) {
            if (supplierReq.getExistingSupplierId() == null) {
                throw new IllegalArgumentException("Existing supplier ID is required when reusing a supplier");
            }
            SupplierResponse existing = supplierService.getSupplierById(
                    supplierReq.getExistingSupplierId(), businessId);
            supplierId = existing.getId();
            supplierName = existing.getSupplierName();
        } else {
            String newSupName = trimToNull(supplierReq.getSupplierName());
            String rawPhone = trimToNull(supplierReq.getPhoneNumber());
            if (newSupName == null) {
                throw new IllegalArgumentException("Supplier name is required to create a supplier");
            }
            if (rawPhone == null) {
                throw new IllegalArgumentException(
                        "Supplier phone number is required to create a new supplier (cannot invent missing phone)");
            }
            String normalizedPhone = normalizePhone(rawPhone);
            if (supplierRepository.existsByBusinessIdAndPhoneNumber(businessId, normalizedPhone)) {
                throw new DuplicateResourceException(
                        "A supplier with this phone number already exists in the selected business");
            }

            List<AiMatchCandidateResponse> dupCandidates = findSupplierCandidates(
                    newSupName, supplierReq.getEnterpriseName(), businessSuppliers);
            if (!dupCandidates.isEmpty() && !supplierReq.isAllowDuplicateOverride()) {
                throw new DuplicateResourceException(
                        "Possible duplicate supplier '" + dupCandidates.get(0).getName()
                                + "' already exists; select it or explicitly confirm creating a separate record");
            }

            SupplierCreateRequest supCreate = new SupplierCreateRequest();
            supCreate.setBusinessId(businessId);
            supCreate.setSupplierName(newSupName);
            supCreate.setContactPerson(trimToNull(supplierReq.getProprietorName()));
            supCreate.setPhoneNumber(rawPhone);
            supCreate.setCity(trimToNull(supplierReq.getCity()));
            supCreate.setNotes(buildSupplierNotes(supplierReq));

            SupplierResponse createdSup = supplierService.createSupplier(supCreate);
            supplierId = createdSup.getId();
            supplierName = createdSup.getSupplierName();
            supplierCreated = true;
        }

        // 3. Reuse or create each product under resolved buyer business
        List<ProductResponse> businessProducts = new ArrayList<>(
                productService.getProductsByBusiness(businessId).stream()
                        .filter(p -> Boolean.TRUE.equals(p.getActive()))
                        .toList());

        List<UUID> createdProductIds = new ArrayList<>();
        List<UUID> reusedProductIds = new ArrayList<>();
        List<QuotationItemRequest> quotationItems = new ArrayList<>();
        Set<UUID> usedProductIds = new HashSet<>();

        for (int i = 0; i < request.getItems().size(); i++) {
            ApproveCreateItemRequest itemReq = request.getItems().get(i);
            UUID productId;

            if (itemReq.getAction() == AiRecordAction.REUSE) {
                if (itemReq.getExistingProductId() == null) {
                    throw new IllegalArgumentException(
                            "Item " + (i + 1) + ": existingProductId is required to reuse product");
                }
                ProductResponse existingProduct = productService.getProductById(
                        itemReq.getExistingProductId(), businessId);
                productId = existingProduct.getId();
                reusedProductIds.add(productId);
            } else {
                String newProdName = trimToNull(itemReq.getProductName());
                if (newProdName == null || itemReq.getUnit() == null) {
                    throw new IllegalArgumentException(
                            "Item " + (i + 1) + ": productName and unit are required to create a product");
                }
                String normalizedSku = normalizeSku(itemReq.getSku());
                if (normalizedSku != null && productRepository.existsByBusinessIdAndSku(businessId, normalizedSku)) {
                    throw new DuplicateResourceException(
                            "A product with SKU '" + normalizedSku + "' already exists in this business");
                }

                boolean exactNameExists = businessProducts.stream()
                        .anyMatch(p -> normalize(p.getProductName()).equals(normalize(newProdName)));
                if (exactNameExists) {
                    throw new DuplicateResourceException(
                            "Product '" + newProdName + "' already exists in this business; reuse it instead");
                }

                List<AiMatchCandidateResponse> prodCandidates = findProductCandidates(
                        newProdName, itemReq.getCategory(), normalizedSku, businessProducts);
                if (!prodCandidates.isEmpty() && !itemReq.isAllowDuplicateOverride()) {
                    throw new DuplicateResourceException(
                            "Possible duplicate product '" + prodCandidates.get(0).getName()
                                    + "' already exists; select it or confirm creating a distinct product");
                }

                ProductCreateRequest prodCreate = new ProductCreateRequest();
                prodCreate.setBusinessId(businessId);
                prodCreate.setProductName(newProdName);
                prodCreate.setUnit(itemReq.getUnit());
                prodCreate.setCategory(trimToNull(itemReq.getCategory()));
                prodCreate.setSku(normalizedSku);
                prodCreate.setDescription(buildProductDescription(itemReq));

                ProductResponse createdProd = productService.createProduct(prodCreate);
                productId = createdProd.getId();
                createdProductIds.add(productId);
                businessProducts.add(createdProd);
            }

            if (!usedProductIds.add(productId)) {
                throw new IllegalArgumentException("Duplicate products are not allowed in a single quotation");
            }

            QuotationItemRequest qItem = new QuotationItemRequest();
            qItem.setProductId(productId);
            qItem.setQuantity(itemReq.getQuantity());
            qItem.setUnit(itemReq.getUnit());
            qItem.setUnitPrice(itemReq.getUnitPrice());
            qItem.setNotes(buildQuotationItemNotes(itemReq));
            quotationItems.add(qItem);
        }

        // 4. Create the quotation preserving null for unknown charges and metadata in notes
        QuotationCreateRequest createRequest = new QuotationCreateRequest();
        createRequest.setBusinessId(businessId);
        createRequest.setSupplierId(supplierId);
        createRequest.setQuotationNumber(trimToNull(request.getQuotationNumber()));
        createRequest.setQuotationDate(
                request.getQuotationDate() != null ? request.getQuotationDate() : LocalDate.now());
        createRequest.setExpectedDeliveryDate(request.getExpectedDeliveryDate());
        createRequest.setTransportCharge(request.getTransportCharge());
        createRequest.setOtherCharges(
                combineCharges(
                        request.getOtherCharges(),
                        request.getLoadingCharge(),
                        request.getUnloadingCharge(),
                        request.getLoadingUnloadingCharge()));
        createRequest.setDiscountAmount(request.getDiscountAmount());
        createRequest.setNotes(buildQuotationNotes(request));
        createRequest.setItems(quotationItems);

        QuotationResponse savedQuotation = quotationService.createQuotation(createRequest);

        return new AiApproveCreateResponse(
                savedQuotation,
                businessId,
                businessName,
                businessCreated,
                supplierId,
                supplierName,
                supplierCreated,
                createdProductIds,
                reusedProductIds);
    }

    // ── Check Helpers ────────────────────────────────────────────────────────

    private AiRecordEntityCheck evaluateBusiness(AiRecordCheckRequest req, List<String> warnings) {
        List<BusinessResponse> ownedBusinesses = businessService.getMyBusinesses().stream()
                .filter(b -> Boolean.TRUE.equals(b.getActive()))
                .toList();

        if (req.getBusinessId() != null) {
            Business authorized = businessAccessService.getAuthorizedBusiness(req.getBusinessId());
            return new AiRecordEntityCheck(
                    AiRecordStatus.EXISTING,
                    authorized.getId(),
                    authorized.getBusinessName(),
                    "Existing buyer business selected and verified.",
                    List.of(),
                    List.of(new AiMatchCandidateResponse(authorized.getId(), authorized.getBusinessName(), 1.0)));
        }

        String bizName = trimToNull(req.getBuyerBusinessName());
        if (bizName == null) {
            warnings.add("Select an existing buyer business or enter a new buyer business to create.");
            return new AiRecordEntityCheck(
                    AiRecordStatus.MISSING_INFO,
                    null,
                    null,
                    "Buyer business not selected.",
                    List.of("Buyer business"),
                    ownedBusinesses.stream()
                            .limit(MAX_CANDIDATES)
                            .map(b -> new AiMatchCandidateResponse(b.getId(), b.getBusinessName(), 1.0))
                            .toList());
        }

        String enterprise = trimToNull(req.getEnterpriseName());
        if (enterprise != null && normalize(bizName).equals(normalize(enterprise))) {
            warnings.add("Buyer business name matches the supplier's enterprise name ('" + enterprise
                    + "'); verify you are not confusing the supplier company with your buyer business.");
        }

        List<BusinessResponse> exact = ownedBusinesses.stream()
                .filter(b -> normalize(b.getBusinessName()).equals(normalize(bizName)))
                .toList();
        if (exact.size() == 1) {
            BusinessResponse winner = exact.get(0);
            return new AiRecordEntityCheck(
                    AiRecordStatus.EXISTING,
                    winner.getId(),
                    winner.getBusinessName(),
                    "Existing buyer business matched — will be reused.",
                    List.of(),
                    List.of(new AiMatchCandidateResponse(winner.getId(), winner.getBusinessName(), 1.0)));
        }

        List<AiMatchCandidateResponse> candidates = ownedBusinesses.stream()
                .map(b -> new AiMatchCandidateResponse(b.getId(), b.getBusinessName(), similarity(bizName, b.getBusinessName())))
                .filter(c -> c.getScore() >= SIMILARITY_CANDIDATE_THRESHOLD || exact.size() > 1)
                .sorted(Comparator.comparingDouble(AiMatchCandidateResponse::getScore).reversed())
                .limit(MAX_CANDIDATES)
                .toList();

        if (!candidates.isEmpty()) {
            warnings.add("Possible duplicate buyer business found for '" + bizName + "'.");
            return new AiRecordEntityCheck(
                    AiRecordStatus.POSSIBLE_DUPLICATE,
                    null,
                    null,
                    "Similar buyer business exists; select it or confirm creating a separate business.",
                    List.of(),
                    candidates);
        }

        if (trimToNull(req.getBuyerBusinessType()) == null) {
            return new AiRecordEntityCheck(
                    AiRecordStatus.MISSING_INFO,
                    null,
                    null,
                    "Business type is required to create new buyer business '" + bizName + "'.",
                    List.of("Buyer business type"),
                    List.of());
        }

        return new AiRecordEntityCheck(
                AiRecordStatus.NEW,
                null,
                bizName,
                "New buyer business — will be created only if you explicitly confirm.",
                List.of(),
                List.of());
    }

    private AiRecordEntityCheck evaluateSupplier(
            AiRecordCheckRequest req,
            List<SupplierResponse> activeSuppliers,
            List<String> warnings) {

        if (req.getSelectedSupplierId() != null && req.getBusinessId() != null) {
            SupplierResponse selected = supplierService.getSupplierById(
                    req.getSelectedSupplierId(), req.getBusinessId());
            return new AiRecordEntityCheck(
                    AiRecordStatus.EXISTING,
                    selected.getId(),
                    selected.getSupplierName(),
                    "Existing supplier selected — will be reused.",
                    List.of(),
                    List.of(new AiMatchCandidateResponse(selected.getId(), selected.getSupplierName(), 1.0)));
        }

        String rawName = trimToNull(req.getSupplierName());
        String rawPhone = trimToNull(req.getSupplierPhone());
        String normalizedPhone = tryNormalizePhone(rawPhone);

        if (normalizedPhone != null && !activeSuppliers.isEmpty()) {
            List<SupplierResponse> phoneMatches = activeSuppliers.stream()
                    .filter(s -> normalizedPhone.equals(s.getPhoneNumber()))
                    .toList();
            if (phoneMatches.size() == 1) {
                SupplierResponse match = phoneMatches.get(0);
                boolean nameClose = rawName == null
                        || similarity(rawName, match.getSupplierName()) >= 0.72;
                if (nameClose) {
                    return new AiRecordEntityCheck(
                            AiRecordStatus.EXISTING,
                            match.getId(),
                            match.getSupplierName(),
                            "Existing supplier matched by phone number — will be reused.",
                            List.of(),
                            List.of(new AiMatchCandidateResponse(match.getId(), match.getSupplierName(), 1.0)));
                }
                warnings.add("Phone number matches existing supplier '" + match.getSupplierName() + "'.");
                return new AiRecordEntityCheck(
                        AiRecordStatus.POSSIBLE_DUPLICATE,
                        null,
                        null,
                        "Phone number matches existing supplier '" + match.getSupplierName()
                                + "'. Select existing supplier to avoid duplicates.",
                        List.of(),
                        List.of(new AiMatchCandidateResponse(match.getId(), match.getSupplierName(), 0.99)));
            }
        }

        if (rawName != null && !activeSuppliers.isEmpty()) {
            List<SupplierResponse> exactName = activeSuppliers.stream()
                    .filter(s -> normalize(s.getSupplierName()).equals(normalize(rawName)))
                    .toList();
            if (exactName.size() == 1) {
                SupplierResponse match = exactName.get(0);
                return new AiRecordEntityCheck(
                        AiRecordStatus.EXISTING,
                        match.getId(),
                        match.getSupplierName(),
                        "Existing supplier matched by name — will be reused.",
                        List.of(),
                        List.of(new AiMatchCandidateResponse(match.getId(), match.getSupplierName(), 1.0)));
            }

            List<AiMatchCandidateResponse> candidates = findSupplierCandidates(
                    rawName, req.getEnterpriseName(), activeSuppliers);
            if (!candidates.isEmpty()) {
                warnings.add("Supplier '" + rawName + "' closely matches existing supplier(s); confirm selection.");
                return new AiRecordEntityCheck(
                        AiRecordStatus.POSSIBLE_DUPLICATE,
                        null,
                        null,
                        "Possible duplicate supplier found — choose an existing supplier or confirm creating a new one.",
                        List.of(),
                        candidates);
            }
        }

        List<String> missing = new ArrayList<>();
        if (rawName == null) {
            missing.add("Supplier name");
        }
        if (normalizedPhone == null) {
            missing.add("Supplier phone number");
        }

        if (!missing.isEmpty()) {
            return new AiRecordEntityCheck(
                    AiRecordStatus.MISSING_INFO,
                    null,
                    null,
                    "Fill missing details to create a new supplier, or select an existing supplier.",
                    missing,
                    activeSuppliers.stream()
                            .limit(MAX_CANDIDATES)
                            .map(s -> new AiMatchCandidateResponse(s.getId(), s.getSupplierName(), 0.5))
                            .toList());
        }

        return new AiRecordEntityCheck(
                AiRecordStatus.NEW,
                null,
                rawName,
                "New supplier — will be created under this buyer business after approval.",
                List.of(),
                List.of());
    }

    private AiRecordEntityCheck evaluateProduct(
            int index,
            AiRecordCheckItemRequest item,
            List<ProductResponse> activeProducts,
            List<String> warnings) {

        if (item.getSelectedProductId() != null && activeProducts.stream()
                .anyMatch(p -> p.getId().equals(item.getSelectedProductId()))) {
            ProductResponse selected = activeProducts.stream()
                    .filter(p -> p.getId().equals(item.getSelectedProductId()))
                    .findFirst()
                    .orElseThrow();
            return new AiRecordEntityCheck(
                    AiRecordStatus.EXISTING,
                    selected.getId(),
                    selected.getProductName(),
                    "Existing catalog product selected — will be reused.",
                    List.of(),
                    List.of(new AiMatchCandidateResponse(selected.getId(), selected.getProductName(), 1.0)));
        }

        String rawName = trimToNull(item.getProductName());
        String sku = normalizeSku(item.getSku());

        if (sku != null && !activeProducts.isEmpty()) {
            List<ProductResponse> skuMatches = activeProducts.stream()
                    .filter(p -> sku.equals(p.getSku()))
                    .toList();
            if (skuMatches.size() == 1) {
                ProductResponse match = skuMatches.get(0);
                boolean exactNameMatch = rawName == null
                        || normalize(rawName).equals(normalize(match.getProductName()));
                if (exactNameMatch) {
                    return new AiRecordEntityCheck(
                            AiRecordStatus.EXISTING,
                            match.getId(),
                            match.getProductName(),
                            "Existing product matched by SKU '" + sku + "' — will be reused.",
                            List.of(),
                            List.of(new AiMatchCandidateResponse(match.getId(), match.getProductName(), 1.0)));
                }
                warnings.add("Row " + (index + 1) + ": SKU '" + sku + "' already belongs to '" + match.getProductName() + "'.");
                return new AiRecordEntityCheck(
                        AiRecordStatus.POSSIBLE_DUPLICATE,
                        null,
                        null,
                        "SKU '" + sku + "' already exists on product '" + match.getProductName() + "'.",
                        List.of(),
                        List.of(new AiMatchCandidateResponse(match.getId(), match.getProductName(), 0.99)));
            }
        }

        if (rawName != null && !activeProducts.isEmpty()) {
            List<ProductResponse> exactName = activeProducts.stream()
                    .filter(p -> normalize(p.getProductName()).equals(normalize(rawName)))
                    .toList();
            if (exactName.size() == 1) {
                ProductResponse match = exactName.get(0);
                return new AiRecordEntityCheck(
                        AiRecordStatus.EXISTING,
                        match.getId(),
                        match.getProductName(),
                        "Existing product matched — will be reused.",
                        List.of(),
                        List.of(new AiMatchCandidateResponse(match.getId(), match.getProductName(), 1.0)));
            }

            List<AiMatchCandidateResponse> candidates = findProductCandidates(
                    rawName, item.getCategory(), sku, activeProducts);
            if (!candidates.isEmpty()) {
                warnings.add("Row " + (index + 1) + ": '" + rawName + "' matches candidate product(s) in catalog.");
                return new AiRecordEntityCheck(
                        AiRecordStatus.POSSIBLE_DUPLICATE,
                        null,
                        null,
                        "Possible matching product(s) found — select an existing product or confirm creating a new one.",
                        List.of(),
                        candidates);
            }
        }

        List<String> missing = new ArrayList<>();
        if (rawName == null) {
            missing.add("Product name");
        }
        if (item.getUnit() == null) {
            missing.add("Unit");
        }

        if (!missing.isEmpty()) {
            return new AiRecordEntityCheck(
                    AiRecordStatus.MISSING_INFO,
                    null,
                    null,
                    "Missing required product fields.",
                    missing,
                    List.of());
        }

        return new AiRecordEntityCheck(
                AiRecordStatus.NEW,
                null,
                rawName,
                "New product — will be created under this buyer business after approval.",
                List.of(),
                List.of());
    }

    // ── Matching, Notes & Normalization Helpers ──────────────────────────────

    private boolean isApprovableStatus(AiRecordStatus status) {
        return status == AiRecordStatus.EXISTING || status == AiRecordStatus.NEW;
    }

    private List<AiMatchCandidateResponse> findSupplierCandidates(
            String supplierName,
            String enterpriseName,
            List<SupplierResponse> suppliers) {
        List<AiMatchCandidateResponse> results = new ArrayList<>();
        for (SupplierResponse s : suppliers) {
            double score = similarity(supplierName, s.getSupplierName());
            if (enterpriseName != null && !enterpriseName.isBlank()) {
                score = Math.max(score, similarity(enterpriseName, s.getSupplierName()));
            }
            if (score >= SIMILARITY_CANDIDATE_THRESHOLD) {
                results.add(new AiMatchCandidateResponse(s.getId(), s.getSupplierName(), score));
            }
        }
        return results.stream()
                .sorted(Comparator.comparingDouble(AiMatchCandidateResponse::getScore).reversed())
                .limit(MAX_CANDIDATES)
                .toList();
    }

    private List<AiMatchCandidateResponse> findProductCandidates(
            String productName,
            String category,
            String normalizedSku,
            List<ProductResponse> products) {
        String coreQuery = stripParenthetical(productName);
        List<AiMatchCandidateResponse> results = new ArrayList<>();
        for (ProductResponse p : products) {
            double score = Math.max(
                    similarity(productName, p.getProductName()),
                    similarity(coreQuery, p.getProductName()));
            if (normalizedSku != null && p.getSku() != null && normalizedSku.equals(p.getSku())) {
                score = Math.max(score, 0.99);
            }
            if (category != null && !category.isBlank() && p.getCategory() != null
                    && normalize(category).equals(normalize(p.getCategory()))) {
                score = Math.min(1.0, score + 0.12);
            }
            if (score >= SIMILARITY_CANDIDATE_THRESHOLD) {
                results.add(new AiMatchCandidateResponse(p.getId(), p.getProductName(), score));
            }
        }
        return results.stream()
                .sorted(Comparator.comparingDouble(AiMatchCandidateResponse::getScore).reversed())
                .limit(MAX_CANDIDATES)
                .toList();
    }

    private double similarity(String a, String b) {
        String na = normalize(a);
        String nb = normalize(b);
        if (na.isEmpty() || nb.isEmpty()) {
            return 0.0;
        }
        if (na.equals(nb)) {
            return 1.0;
        }

        String ca = compactAlnum(stripParenthetical(a));
        String cb = compactAlnum(stripParenthetical(b));
        if (!ca.isEmpty() && ca.equals(cb)) {
            return 0.95;
        }

        Set<String> tokensA = tokenize(a);
        Set<String> tokensB = tokenize(b);
        if (!tokensA.isEmpty() && !tokensB.isEmpty()) {
            long intersection = tokensA.stream().filter(tokensB::contains).count();
            if (intersection > 0) {
                double jaccard = (double) intersection / (tokensA.size() + tokensB.size() - intersection);
                double subsetCoverage = Math.max(
                        (double) intersection / tokensA.size(),
                        (double) intersection / tokensB.size());
                if (subsetCoverage >= 0.85) {
                    return Math.max(jaccard, 0.78);
                }
                if (jaccard >= SIMILARITY_CANDIDATE_THRESHOLD) {
                    return jaccard;
                }
            }
        }

        int distance = levenshtein(na, nb);
        int maxLen = Math.max(na.length(), nb.length());
        return 1.0 - ((double) distance / maxLen);
    }

    private Set<String> tokenize(String raw) {
        String[] parts = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim().split("\\s+");
        Set<String> tokens = new HashSet<>();
        for (String p : parts) {
            if (!p.isBlank()) {
                tokens.add(p);
            }
        }
        return tokens;
    }

    private int levenshtein(String left, String right) {
        int[] prev = new int[right.length() + 1];
        for (int j = 0; j <= right.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= left.length(); i++) {
            int[] curr = new int[right.length() + 1];
            curr[0] = i;
            for (int j = 1; j <= right.length(); j++) {
                int cost = left.charAt(i - 1) == right.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            prev = curr;
        }
        return prev[right.length()];
    }

    private BigDecimal combineCharges(BigDecimal... charges) {
        BigDecimal total = null;
        for (BigDecimal charge : charges) {
            if (charge != null) {
                total = total == null ? charge : total.add(charge);
            }
        }
        return total;
    }

    private String buildSupplierNotes(SupplierApproval req) {
        List<String> parts = new ArrayList<>();
        String enterprise = trimToNull(req.getEnterpriseName());
        if (enterprise != null && !normalize(enterprise).equals(normalize(req.getSupplierName()))) {
            parts.add("Enterprise: " + enterprise);
        }
        String customNotes = trimToNull(req.getNotes());
        if (customNotes != null) {
            parts.add(customNotes);
        }
        return parts.isEmpty() ? null : String.join(" | ", parts);
    }

    private String buildProductDescription(ApproveCreateItemRequest item) {
        List<String> parts = new ArrayList<>();
        if (trimToNull(item.getBrand()) != null) {
            parts.add("Brand: " + item.getBrand().trim());
        }
        if (trimToNull(item.getQualitySpecification()) != null) {
            parts.add("Spec: " + item.getQualitySpecification().trim());
        }
        return parts.isEmpty() ? null : truncate(String.join(" | ", parts), 1000);
    }

    private String buildQuotationItemNotes(ApproveCreateItemRequest item) {
        List<String> parts = new ArrayList<>();
        if (trimToNull(item.getBrand()) != null) {
            parts.add("Brand: " + item.getBrand().trim());
        }
        if (trimToNull(item.getQualitySpecification()) != null) {
            parts.add("Quality/Spec: " + item.getQualitySpecification().trim());
        }
        if (trimToNull(item.getNotes()) != null) {
            parts.add(item.getNotes().trim());
        }
        return parts.isEmpty() ? null : truncate(String.join(" | ", parts), 500);
    }

    private String buildQuotationNotes(AiApproveCreateRequest request) {
        List<String> parts = new ArrayList<>();
        if (trimToNull(request.getNotes()) != null) {
            parts.add(request.getNotes().trim());
        }
        if (trimToNull(request.getSupplier().getEnterpriseName()) != null) {
            parts.add("Enterprise: " + request.getSupplier().getEnterpriseName().trim());
        }
        if (request.getLoadingCharge() != null) {
            parts.add("Loading: " + request.getLoadingCharge().toPlainString());
        }
        if (request.getUnloadingCharge() != null) {
            parts.add("Unloading: " + request.getUnloadingCharge().toPlainString());
        }
        if (request.getGstPercent() != null) {
            parts.add("GST: " + request.getGstPercent().stripTrailingZeros().toPlainString() + "%");
        }
        if (request.getTaxAmount() != null) {
            parts.add("Tax Amount: " + request.getTaxAmount().toPlainString());
        }
        if (trimToNull(request.getPaymentTerms()) != null) {
            parts.add("Payment terms: " + request.getPaymentTerms().trim());
        }
        if (trimToNull(request.getValidityText()) != null) {
            parts.add("Validity: " + request.getValidityText().trim());
        }
        return parts.isEmpty() ? null : truncate(String.join(" | ", parts), 1000);
    }

    private String truncate(String text, int maxLen) {
        return text.length() <= maxLen ? text : text.substring(0, maxLen);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String normalize(String text) {
        return text == null ? "" : String.join(" ", text.trim().toLowerCase(Locale.ROOT).split("\\s+"));
    }

    private String stripParenthetical(String value) {
        return value == null ? "" : value.replaceAll("\\([^)]*\\)", " ").trim();
    }

    private String compactAlnum(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private String normalizeSku(String raw) {
        return raw == null || raw.isBlank() ? null : raw.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizePhone(String phone) {
        String digits = phone == null ? "" : phone.replaceAll("\\D", "");
        if (digits.isBlank()) {
            throw new IllegalArgumentException("Phone number must contain digits");
        }
        return digits.length() == 12 && digits.startsWith("91") ? digits.substring(2) : digits;
    }

    private String tryNormalizePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String digits = phone.replaceAll("\\D", "");
        if (digits.isBlank()) {
            return null;
        }
        return digits.length() == 12 && digits.startsWith("91") ? digits.substring(2) : digits;
    }
}
