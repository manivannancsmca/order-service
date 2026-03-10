package com.order_service.api.service;

import com.order_service.api.dto.ApiResponse;
import com.order_service.api.dto.OrderRequestDTO;
import com.order_service.api.dto.OrderResponseDTO;
import com.order_service.api.dto.ProductDTO;
import com.order_service.api.dto.StockUpdateRequest;
import com.order_service.api.entity.Order;
import com.order_service.api.enums.OrderStatus;
import com.order_service.api.feign.ProductServiceClient;
import com.order_service.api.repository.OrderRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderServiceImpl implements OrderService
 {

    private final OrderRepository orderRepository;
    private final ProductServiceClient productServiceClient;

   /**
     * ════════════════════════════════════════════════════════════════
     *  SAGA CHOREOGRAPHY - Place Order
     *
     *  SUCCESS FLOW:
     *  1. Fetch product details  → OK
     *  2. Save order (PENDING)   → OK
     *  3. Reserve stock          → OK
     *  4. Update order status    → CONFIRMED ✅
     *
     *  FAILURE FLOW (e.g. insufficient stock):
     *  1. Fetch product details  → OK
     *  2. Save order (PENDING)   → OK
     *  3. Reserve stock          → FAILS ❌
     *  4. Compensate             → Restore stock (if partially done)
     *  5. Update order status    → FAILED / COMPENSATED
     * ════════════════════════════════════════════════════════════════
     */

   @Transactional 
   @Override
    public OrderResponseDTO placeOrder(OrderRequestDTO request) {
      log.info("═══════════════════════════════════════════════");
        log.info("SAGA START → placeOrder productId={}, qty={}",
                 request.getProductId(), request.getQuantity());
        log.info("═══════════════════════════════════════════════");

        // ── SAGA STEP 1: Fetch Product Details via Feign ────────────────────
        log.info("SAGA STEP 1 → Fetching product details via Feign...");
        ApiResponse<ProductDTO> productResponse =
                productServiceClient.getProductById(request.getProductId());

        if (!productResponse.isSuccess() || productResponse.getData() == null) {
            log.error("SAGA STEP 1 FAILED → Product not found: {}", request.getProductId());
            return buildFailedOrderResponse(request, null,
                    "Product not found: " + request.getProductId(), "STEP-1-FETCH-PRODUCT");
        }

        ProductDTO product = productResponse.getData();
        log.info("SAGA STEP 1 SUCCESS → Product: {}, Price: {}, Stock: {}",
                 product.getName(), product.getPrice(), product.getStock());

        // ── SAGA STEP 2: Create Order with PENDING status ────────────────────
        log.info("SAGA STEP 2 → Creating order with PENDING status...");
        BigDecimal totalAmount = product.getPrice()
                .multiply(BigDecimal.valueOf(request.getQuantity()));

        Order order = Order.builder()
                .productId(request.getProductId())
                .quantity(request.getQuantity())
                .totalAmount(totalAmount)
                .status(OrderStatus.PENDING)
                .build();
        order = orderRepository.save(order);
        log.info("SAGA STEP 2 SUCCESS → Order created with id={}, status=PENDING", order.getId());

        // ── SAGA STEP 3: Reserve Stock via Feign ─────────────────────────────
        log.info("SAGA STEP 3 → Reserving stock via Feign...");
        try {
            StockUpdateRequest stockRequest =
                    new StockUpdateRequest(request.getProductId(), request.getQuantity());
            ApiResponse<ProductDTO> reserveResponse =
                    productServiceClient.reserveStock(stockRequest);

            if (!reserveResponse.isSuccess()) {
                // ── FAILURE SCENARIO: Stock reservation failed ───────────────
                log.error("SAGA STEP 3 FAILED → Stock reservation failed: {}",
                          reserveResponse.getMessage());
                return handleSagaFailure(order, reserveResponse.getMessage(),
                                         null, request, product);
            }

            // ── SUCCESS SCENARIO ─────────────────────────────────────────────
            log.info("SAGA STEP 3 SUCCESS → Stock reserved. Remaining stock: {}",
                     reserveResponse.getData().getStock());

            // ── SAGA STEP 4: Confirm Order ───────────────────────────────────
            log.info("SAGA STEP 4 → Confirming order...");
            order.setStatus(OrderStatus.CONFIRMED);
            order = orderRepository.save(order);

            log.info("══════════════════════════════════════════════════════");
            log.info("SAGA COMPLETED SUCCESSFULLY ✅ → Order #{} CONFIRMED", order.getId());
            log.info("══════════════════════════════════════════════════════");

            return OrderResponseDTO.builder()
                    .orderId(order.getId())
                    .productId(product.getId())
                    .productName(product.getName())
                    .quantity(order.getQuantity())
                    .totalAmount(order.getTotalAmount())
                    .status(OrderStatus.CONFIRMED)
                    .sagaStep("COMPLETED - All SAGA steps succeeded")
                    .createdAt(order.getCreatedAt())
                    .build();

        } catch (Exception ex) {
            // ── FAILURE SCENARIO: Exception (e.g. service down) ──────────────
            log.error("SAGA STEP 3 EXCEPTION → {}", ex.getMessage());
            return handleSagaFailure(order, ex.getMessage(), null, request, product);
        }
    }

    /**
     * Handles SAGA failure — runs compensation if needed
     */
    private OrderResponseDTO handleSagaFailure(Order order, String reason,
            StockUpdateRequest stockRequest, OrderRequestDTO request, ProductDTO product) {

        log.warn("══════════════════════════════════════════");
        log.warn("SAGA FAILURE DETECTED → Starting compensation...");
        log.warn("══════════════════════════════════════════");

        order.setStatus(OrderStatus.FAILED);
        order.setFailureReason(reason);
        orderRepository.save(order);

        // If stock was already decremented before failure, compensate
        if (stockRequest != null) {
            log.warn("SAGA COMPENSATION → Restoring stock for productId={}",
                     request.getProductId());
            try {
                productServiceClient.restoreStock(
                    new StockUpdateRequest(request.getProductId(), request.getQuantity()));
                order.setStatus(OrderStatus.COMPENSATED);
                orderRepository.save(order);
                log.warn("SAGA COMPENSATION SUCCESS ✅ → Stock restored");
            } catch (Exception ex) {
                log.error("SAGA COMPENSATION FAILED ❌ → Manual intervention needed: {}",
                          ex.getMessage());
            }
        }

        log.warn("══════════════════════════════════════════════════");
        log.warn("SAGA FAILED ❌ → Order #{} Status: {}", order.getId(), order.getStatus());
        log.warn("══════════════════════════════════════════════════");

        return OrderResponseDTO.builder()
                .orderId(order.getId())
                .productId(request.getProductId())
                .productName(product != null ? product.getName() : "Unknown")
                .quantity(request.getQuantity())
                .status(order.getStatus())
                .failureReason(reason)
                .sagaStep("SAGA FAILED - Compensation triggered")
                .build();
    }

    private OrderResponseDTO buildFailedOrderResponse(OrderRequestDTO request,
            Order order, String reason, String step) {
        return OrderResponseDTO.builder()
                .orderId(order != null ? order.getId() : null)
                .productId(request.getProductId())
                .quantity(request.getQuantity())
                .status(OrderStatus.FAILED)
                .failureReason(reason)
                .sagaStep(step + " FAILED")
                .build();
    }
    
    @Override
    @Transactional(readOnly = true)
    public OrderResponseDTO getOrderById(Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found: " + id));
        return mapToDTO(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponseDTO> getAllOrders() {
        return orderRepository.findAll().stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    private OrderResponseDTO mapToDTO(Order o) {
        return OrderResponseDTO.builder()
                .orderId(o.getId())
                .productId(o.getProductId())
                .quantity(o.getQuantity())
                .totalAmount(o.getTotalAmount())
                .status(o.getStatus())
                .failureReason(o.getFailureReason())
                .createdAt(o.getCreatedAt())
                .build();
    }
    
}