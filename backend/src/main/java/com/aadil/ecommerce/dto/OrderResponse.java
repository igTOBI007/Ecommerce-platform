package com.aadil.ecommerce.dto;

import com.aadil.ecommerce.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        OrderStatus status,
        BigDecimal totalAmount,
        String shippingAddress,
        Instant createdAt,
        List<OrderItemResponse> items) {
}