package com.order_service.api.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.order_service.api.enums.OrderStatus;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderResponseDTO {
    private Long orderId;
    private Long productId;
    private String productName;
    private Integer quantity;
    private BigDecimal totalAmount;
    private OrderStatus status;
    private String failureReason;
    private String sagaStep;
    private LocalDateTime createdAt;
}
