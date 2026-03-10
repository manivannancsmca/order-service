package com.order_service.api.enums;

public enum OrderStatus {
    PENDING,
    CONFIRMED,   // Success scenario
    FAILED,      // Failure scenario
    COMPENSATED  // After rollback
}
