package com.order_service.api.service;

import java.util.List;

import com.order_service.api.dto.OrderRequestDTO;
import com.order_service.api.dto.OrderResponseDTO;

public interface OrderService {

    public OrderResponseDTO placeOrder(OrderRequestDTO request);

    public OrderResponseDTO getOrderById(Long id);

    public List<OrderResponseDTO> getAllOrders();
}
