package com.order_service.api.feign;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import com.order_service.api.dto.ApiResponse;
import com.order_service.api.dto.ProductDTO;
import com.order_service.api.dto.StockUpdateRequest;

@Component
@Slf4j
public class ProductServiceClientFallback implements ProductServiceClient {

    @Override
    public ApiResponse<ProductDTO> getProductById(Long id) {
        log.error("[FEIGN FALLBACK] getProductById failed for id={}", id);
        return new ApiResponse<>(false, "Product service is down. Unable to fetch product #" + id, null);
    }

    @Override
    public ApiResponse<ProductDTO> reserveStock(StockUpdateRequest request) {
        log.error("[FEIGN FALLBACK] reserveStock failed for productId={}",
                  request.getProductId());
        return new ApiResponse<>(false, "Product Service unavailable - stock reservation failed", null);
    }

    @Override
    public ApiResponse<Void> restoreStock(StockUpdateRequest request) {
        log.error("[FEIGN FALLBACK] restoreStock failed for productId={}",
                  request.getProductId());
        return new ApiResponse<>(false, "Product Service unavailable - stock restore failed", null);
    }
}
