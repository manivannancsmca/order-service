package com.order_service.api.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import com.order_service.api.dto.ApiResponse;
import com.order_service.api.dto.ProductDTO;
import com.order_service.api.dto.StockUpdateRequest;

// 'name' = logical name, 'url' = direct URL (without Eureka)
// @FeignClient(name = "product-service", url = "${product-service.url}",
//              fallback = ProductServiceClientFallback.class)
@FeignClient(
    name = "product-service",
    fallback = ProductServiceClientFallback.class
)
public interface ProductServiceClient {

    // Fetch product details
    @GetMapping("/api/products/{id}")
    ApiResponse<ProductDTO> getProductById(@PathVariable("id") Long id);

    // SAGA Step: Reserve stock
    @PostMapping("/api/products/reserve-stock")
    ApiResponse<ProductDTO> reserveStock(@RequestBody StockUpdateRequest request);

    // SAGA Compensation: Restore stock
    @PostMapping("/api/products/restore-stock")
    ApiResponse<Void> restoreStock(@RequestBody StockUpdateRequest request);
}
