package com.aadil.ecommerce.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.aadil.ecommerce.dto.OrderItemResponse;
import com.aadil.ecommerce.dto.OrderResponse;
import com.aadil.ecommerce.entity.Order;
import com.aadil.ecommerce.entity.OrderItem;
import com.aadil.ecommerce.entity.OrderStatus;
import com.aadil.ecommerce.entity.Product;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class OrderMapperTest {

    private final OrderMapper mapper = new OrderMapper();

    private Product product(Long id, String name, String currentPrice) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(new BigDecimal(currentPrice));
        return product;
    }

    private OrderItem item(Product product, int quantity, String unitPrice) {
        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setQuantity(quantity);
        item.setUnitPrice(new BigDecimal(unitPrice));
        return item;
    }

    @Test
    void toResponse_copiesTheOrderDetails() {
        Instant createdAt = Instant.parse("2026-12-31T10:00:00Z");
        Order order = new Order();
        order.setId(5L);
        order.setStatus(OrderStatus.PAID);
        order.setTotalAmount(new BigDecimal("1658.97"));
        order.setShippingAddress("12 MG Road, Bengaluru 560001");
        order.setCreatedAt(createdAt);

        OrderResponse response = mapper.toResponse(order);

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.status()).isEqualTo(OrderStatus.PAID);
        assertThat(response.totalAmount()).isEqualByComparingTo("1658.97");
        assertThat(response.shippingAddress()).isEqualTo("12 MG Road, Bengaluru 560001");
        assertThat(response.createdAt()).isEqualTo(createdAt);
        assertThat(response.items()).isEmpty();
    }

    @Test
    void toResponse_mapsEveryLineWithItsLineTotal() {
        Order order = new Order();
        order.addItem(item(product(1L, "Pixel", "799.50"), 2, "799.50"));
        order.addItem(item(product(2L, "Case", "19.99"), 3, "19.99"));

        OrderResponse response = mapper.toResponse(order);

        assertThat(response.items()).hasSize(2);

        OrderItemResponse first = response.items().get(0);
        assertThat(first.productId()).isEqualTo(1L);
        assertThat(first.productName()).isEqualTo("Pixel");
        assertThat(first.quantity()).isEqualTo(2);
        assertThat(first.lineTotal()).isEqualByComparingTo("1599.00");

        assertThat(response.items().get(1).lineTotal()).isEqualByComparingTo("59.97");
    }

    @Test
    void toResponse_usesThePricePaidNotTheCurrentPrice() {
        Order order = new Order();
        order.addItem(item(product(1L, "Pixel", "999.00"), 2, "799.50"));

        OrderItemResponse line = mapper.toResponse(order).items().get(0);

        assertThat(line.unitPrice()).isEqualByComparingTo("799.50");
        assertThat(line.lineTotal()).isEqualByComparingTo("1599.00");
    }
}