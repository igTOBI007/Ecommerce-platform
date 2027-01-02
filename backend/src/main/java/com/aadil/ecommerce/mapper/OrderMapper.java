package com.aadil.ecommerce.mapper;

import com.aadil.ecommerce.dto.OrderItemResponse;
import com.aadil.ecommerce.dto.OrderResponse;
import com.aadil.ecommerce.entity.Order;
import com.aadil.ecommerce.entity.OrderItem;
import com.aadil.ecommerce.entity.Product;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class OrderMapper {

    public OrderResponse toResponse(Order order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(this::toItemResponse)
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getShippingAddress(),
                order.getCreatedAt(),
                items);
    }

    private OrderItemResponse toItemResponse(OrderItem item) {
        Product product = item.getProduct();

        // the price paid at checkout, not the product's current price.
        BigDecimal unitPrice = item.getUnitPrice();

        return new OrderItemResponse(
                product.getId(),
                product.getName(),
                item.getQuantity(),
                unitPrice,
                unitPrice.multiply(BigDecimal.valueOf(item.getQuantity())));
    }
}