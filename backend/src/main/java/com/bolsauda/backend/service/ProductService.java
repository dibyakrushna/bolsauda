package com.bolsauda.backend.service;

import com.bolsauda.backend.dto.request.ProductCreateRequest;
import com.bolsauda.backend.dto.request.ProductUpdateRequest;
import com.bolsauda.backend.dto.response.ProductResponse;

import java.util.List;
import java.util.UUID;

public interface ProductService {

    ProductResponse createProduct(ProductCreateRequest request);

    ProductResponse getProductById(UUID productId, UUID businessId);

    List<ProductResponse> getProductsByBusiness(UUID businessId);

    ProductResponse updateProduct(UUID productId, UUID businessId, ProductUpdateRequest request);

    ProductResponse deactivateProduct(UUID productId, UUID businessId);

    List<ProductResponse> searchProducts(UUID businessId, String keyword);
}
