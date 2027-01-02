package com.aadil.ecommerce.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderStatusTest {

    @Test
    void canChangeTo_allowsExactlyTheseFiveChanges() {
        List<String> allowed = new ArrayList<>();
        for (OrderStatus from : OrderStatus.values()) {
            for (OrderStatus to : OrderStatus.values()) {
                if (from.canChangeTo(to)) {
                    allowed.add(from + " -> " + to);
                }
            }
        }

        assertThat(allowed).containsExactlyInAnyOrder(
                "PENDING -> PAID",
                "PENDING -> CANCELLED",
                "PAID -> SHIPPED",
                "PAID -> CANCELLED",
                "SHIPPED -> DELIVERED");
    }
}