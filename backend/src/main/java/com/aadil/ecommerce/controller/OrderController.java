package com.aadil.ecommerce.controller;

import com.aadil.ecommerce.dto.CheckoutRequest;
import com.aadil.ecommerce.dto.OrderResponse;
import com.aadil.ecommerce.service.OrderService;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<OrderResponse> checkout(@AuthenticationPrincipal Jwt jwt,
                                                  @Valid @RequestBody CheckoutRequest request) {
        OrderResponse created = orderService.checkout(jwt.getSubject(), request);
        return ResponseEntity.created(URI.create("/api/orders/" + created.id())).body(created);
    }

    @GetMapping
    public PagedModel<OrderResponse> findMine(@AuthenticationPrincipal Jwt jwt,
                                              @PageableDefault(size = 10) Pageable pageable) {
        return new PagedModel<>(orderService.findMyOrders(jwt.getSubject(), pageable));
    }

    @GetMapping("/{id}")
    public OrderResponse findOne(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return orderService.findMyOrder(jwt.getSubject(), id);
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return orderService.cancelMyOrder(jwt.getSubject(), id);
    }
}