package com.aadil.ecommerce.service;

import com.aadil.ecommerce.dto.CheckoutRequest;
import com.aadil.ecommerce.dto.OrderResponse;
import com.aadil.ecommerce.entity.Cart;
import com.aadil.ecommerce.entity.CartItem;
import com.aadil.ecommerce.entity.Order;
import com.aadil.ecommerce.entity.OrderItem;
import com.aadil.ecommerce.entity.OrderStatus;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.entity.User;
import com.aadil.ecommerce.exception.BadRequestException;
import com.aadil.ecommerce.exception.ConflictException;
import com.aadil.ecommerce.exception.ResourceNotFoundException;
import com.aadil.ecommerce.mapper.OrderMapper;
import com.aadil.ecommerce.repository.CartRepository;
import com.aadil.ecommerce.repository.OrderRepository;
import com.aadil.ecommerce.repository.ProductRepository;
import com.aadil.ecommerce.repository.UserRepository;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OrderMapper orderMapper;

    @Transactional
    public OrderResponse checkout(String email, CheckoutRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "No user found with email " + email));

        Cart cart = cartRepository.findByUserId(user.getId())
                .filter(found -> !found.getItems().isEmpty())
                .orElseThrow(() -> new BadRequestException("The cart is empty"));

        Order order = new Order();
        order.setUser(user);
        order.setShippingAddress(request.shippingAddress().trim());

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (CartItem cartItem : inProductIdOrder(cart)) {
            OrderItem orderItem = sell(cartItem);
            order.addItem(orderItem);
            totalAmount = totalAmount.add(
                    orderItem.getUnitPrice().multiply(BigDecimal.valueOf(orderItem.getQuantity())));
        }
        order.setTotalAmount(totalAmount);

        Order saved = orderRepository.save(order);
        cart.getItems().clear();

        return orderMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> findMyOrders(String email, Pageable pageable) {
        return orderRepository.findByUserEmail(email, newestFirst(pageable))
                .map(orderMapper::toResponse);
    }

    // Someone else's order gives the same 404 as a missing one, so ids reveal nothing.
    @Transactional(readOnly = true)
    public OrderResponse findMyOrder(String email, Long orderId) {
        return orderRepository.findByIdAndUserEmail(orderId, email)
                .map(orderMapper::toResponse)
                .orElseThrow(() -> orderNotFound(orderId));
    }

    // Customers may cancel only unpaid orders, because a paid order would need a refund.
    @Transactional
    public OrderResponse cancelMyOrder(String email, Long orderId) {
        Order order = orderRepository.findByIdAndUserEmail(orderId, email)
                .orElseThrow(() -> orderNotFound(orderId));

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ConflictException("Only a pending order can be cancelled");
        }
        return changeStatus(order, OrderStatus.CANCELLED);
    }

    @Transactional
    public OrderResponse updateStatus(Long orderId, OrderStatus next) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> orderNotFound(orderId));

        return changeStatus(order, next);
    }

    // Every customer's orders, optionally only those with one status. For admins only.
    @Transactional(readOnly = true)
    public Page<OrderResponse> findAllOrders(OrderStatus status, Pageable pageable) {
        Pageable newestFirst = newestFirst(pageable);
        Page<Order> orders = status == null
                ? orderRepository.findAll(newestFirst)
                : orderRepository.findByStatus(status, newestFirst);

        return orders.map(orderMapper::toResponse);
    }

    private Pageable newestFirst(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), NEWEST_FIRST);
    }

    private OrderResponse changeStatus(Order order, OrderStatus next) {
        OrderStatus current = order.getStatus();
        if (!current.canChangeTo(next)) {
            throw new ConflictException("An order cannot change from " + current + " to " + next);
        }

        int updatedRows = orderRepository.changeStatus(order.getId(), current, next);
        if (updatedRows == 0) {
            throw new ConflictException("The order was changed by another request");
        }

        if (next == OrderStatus.CANCELLED) {
            returnStock(order);
        }

        order.setStatus(next);
        return orderMapper.toResponse(order);
    }

    private void returnStock(Order order) {
        order.getItems().stream()
                .sorted(Comparator.comparing((OrderItem item) -> item.getProduct().getId()))
                .forEach(item -> productRepository.increaseStock(
                        item.getProduct().getId(), item.getQuantity()));
    }

    private ResourceNotFoundException orderNotFound(Long orderId) {
        return new ResourceNotFoundException("Order " + orderId + " was not found");
    }

    // Every checkout updates products in the same order, so two checkouts cannot deadlock.
    private List<CartItem> inProductIdOrder(Cart cart) {
        return cart.getItems().stream()
                .sorted(Comparator.comparing((CartItem item) -> item.getProduct().getId()))
                .toList();
    }

    private OrderItem sell(CartItem cartItem) {
        Product product = cartItem.getProduct();
        int quantity = cartItem.getQuantity();

        int updatedRows = productRepository.decreaseStock(product.getId(), quantity);
        if (updatedRows == 0) {
            throw new ConflictException("Not enough stock for '" + product.getName() + "'");
        }

        OrderItem orderItem = new OrderItem();
        orderItem.setProduct(product);
        orderItem.setQuantity(quantity);
        orderItem.setUnitPrice(product.getPrice());
        return orderItem;
    }
}