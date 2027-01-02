package com.aadil.ecommerce.controller;

import com.aadil.ecommerce.dto.OrderResponse;
import com.aadil.ecommerce.dto.UpdateOrderStatusRequest;
import com.aadil.ecommerce.entity.OrderStatus;
import com.aadil.ecommerce.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private final OrderService orderService;

    @GetMapping
    public PagedModel<OrderResponse> findAll(@RequestParam(required = false) OrderStatus status,
                                             @PageableDefault(size = 20) Pageable pageable) {
        return new PagedModel<>(orderService.findAllOrders(status, pageable));
    }

    @PutMapping("/{id}/status")
    public OrderResponse updateStatus(@PathVariable Long id,
                                      @Valid @RequestBody UpdateOrderStatusRequest request) {
        return orderService.updateStatus(id, request.status());
    }
}