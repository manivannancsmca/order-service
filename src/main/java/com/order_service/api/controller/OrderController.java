package com.order_service.api.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.order_service.api.dto.ApiResponse;
import com.order_service.api.dto.OrderRequestDTO;
import com.order_service.api.dto.OrderResponseDTO;
import com.order_service.api.service.OrderService;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    // @PostMapping
    // public ResponseEntity<OrderResponseDTO> placeOrder(
    //         @Valid @RequestBody OrderRequestDTO request) {
    //     return ResponseEntity.ok(orderService.placeOrder(request));
    // }

    @PostMapping
    public ResponseEntity<ApiResponse<OrderResponseDTO>> createProduct(@Valid @RequestBody OrderRequestDTO request) {
        return ResponseEntity.ok(
            ApiResponse.success("Order placed", orderService.placeOrder(request)));
    }


    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<OrderResponseDTO>> getOrder(@PathVariable Long id) {
        return ResponseEntity.ok(
            ApiResponse.success("Order fetched", orderService.getOrderById(id)));
    }

    // @GetMapping
    // public ResponseEntity<List<OrderResponseDTO>> getAllOrders() {
    //     return ResponseEntity.ok(orderService.getAllOrders());
    // }

    @GetMapping
    public ResponseEntity<ApiResponse<List<OrderResponseDTO>>> getAllOrders() {
        return ResponseEntity.ok(
            ApiResponse.success("Orders fetched", orderService.getAllOrders()));
    }
}
