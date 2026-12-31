package com.aadil.ecommerce.service;

import com.aadil.ecommerce.dto.CheckoutRequest;
import com.aadil.ecommerce.dto.OrderResponse;
import com.aadil.ecommerce.entity.Cart;
import com.aadil.ecommerce.entity.CartItem;
import com.aadil.ecommerce.entity.Order;
import com.aadil.ecommerce.entity.OrderItem;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.entity.User;
import com.aadil.ecommerce.exception.BadRequestException;
import com.aadil.ecommerce.exception.ConflictException;
import com.aadil.ecommerce.mapper.OrderMapper;
import com.aadil.ecommerce.repository.CartRepository;
import com.aadil.ecommerce.repository.OrderRepository;
import com.aadil.ecommerce.repository.ProductRepository;
import com.aadil.ecommerce.repository.UserRepository;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderService {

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