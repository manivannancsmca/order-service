package com.order_service.api.config;

import feign.Logger;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.order_service.api.exception.ProductServiceException;

@Configuration
@Slf4j
public class FeignConfig {

    @Bean
    Logger.Level feignLoggerLevel() {
        return Logger.Level.FULL; // logs request, response headers, body
    }

    @Bean
    public ErrorDecoder errorDecoder() {
        return (methodKey, response) -> {
            String productId = extractProductIdFromUrl(response.request().url());
            
            String body = "";
            try {
                if (response.body() != null) {
                    body = new String(response.body().asInputStream().readAllBytes());
                    log.error("Error response body: {}", body);
                }
            } catch (IOException e) {
                log.error("Failed to read response body", e);
            }

            return switch (response.status()) {
                case 404 -> new ProductServiceException(
                    "Product not found with ID: " + productId);
                case 503 -> new ProductServiceException(
                    "Product service is currently unavailable. Please try again later.");
                case 500 -> new ProductServiceException(
                    "Product service internal error. Please try again.");
                default  -> new ProductServiceException(
                    "Product service error: " + response.status());
            };
        };
    }

    // Extracts ID from URL like: http://product-service/api/products/42
    private String extractProductIdFromUrl(String url) {
        try {
            String[] parts = url.split("/");
            return parts[parts.length - 1];  // last segment = product ID
        } catch (Exception e) {
            return "unknown";
        }
    }
}
