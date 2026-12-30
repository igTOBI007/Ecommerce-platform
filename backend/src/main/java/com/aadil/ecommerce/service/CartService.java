package com.aadil.ecommerce.service;

import com.aadil.ecommerce.dto.AddCartItemRequest;
import com.aadil.ecommerce.dto.CartResponse;
import com.aadil.ecommerce.dto.UpdateCartItemRequest;
import com.aadil.ecommerce.entity.Cart;
import com.aadil.ecommerce.entity.CartItem;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.entity.User;
import com.aadil.ecommerce.exception.BadRequestException;
import com.aadil.ecommerce.exception.ConflictException;
import com.aadil.ecommerce.exception.ResourceNotFoundException;
import com.aadil.ecommerce.mapper.CartMapper;
import com.aadil.ecommerce.repository.CartRepository;
import com.aadil.ecommerce.repository.ProductRepository;
import com.aadil.ecommerce.repository.UserRepository;
import java.util.ArrayList;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CartService {

    private static final int MAX_QUANTITY_PER_LINE = 100;

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartMapper cartMapper;

    @Transactional
    public CartResponse getCart(String email) {
        return cartMapper.toResponse(getOrCreateCart(email));
    }

    @Transactional
    public CartResponse addItem(String email, AddCartItemRequest request) {
        Cart cart = getOrCreateCart(email);
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product " + request.productId() + " was not found"));

        Optional<CartItem> existing = findItem(cart, product.getId());
        int newQuantity = existing
                .map(item -> item.getQuantity() + request.quantity())
                .orElse(request.quantity());

        if (newQuantity > MAX_QUANTITY_PER_LINE) {
            throw new BadRequestException(
                    "A cart line can hold at most " + MAX_QUANTITY_PER_LINE + " units");
        }
        ensureStockCovers(product, newQuantity);

        if (existing.isPresent()) {
            existing.get().setQuantity(newQuantity);
        } else {
            CartItem item = new CartItem();
            item.setProduct(product);
            item.setQuantity(newQuantity);
            cart.addItem(item);
        }

        return cartMapper.toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartResponse updateItem(String email, Long productId, UpdateCartItemRequest request) {
        Cart cart = getOrCreateCart(email);
        CartItem item = findItem(cart, productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product " + productId + " is not in the cart"));

        ensureStockCovers(item.getProduct(), request.quantity());
        item.setQuantity(request.quantity());

        return cartMapper.toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartResponse removeItem(String email, Long productId) {
        Cart cart = getOrCreateCart(email);
        CartItem item = findItem(cart, productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product " + productId + " is not in the cart"));

        cart.removeItem(item);

        return cartMapper.toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartResponse clear(String email) {
        Cart cart = getOrCreateCart(email);

        new ArrayList<>(cart.getItems()).forEach(cart::removeItem);

        return cartMapper.toResponse(cartRepository.save(cart));
    }

    private Cart getOrCreateCart(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "No user found with email " + email));

        return cartRepository.findByUserId(user.getId()).orElseGet(() -> {
            Cart cart = new Cart();
            cart.setUser(user);
            return cartRepository.save(cart);
        });
    }

    private Optional<CartItem> findItem(Cart cart, Long productId) {
        return cart.getItems().stream()
                .filter(item -> item.getProduct().getId().equals(productId))
                .findFirst();
    }

    private void ensureStockCovers(Product product, int quantity) {
        if (quantity > product.getStockQuantity()) {
            throw new ConflictException("Only " + product.getStockQuantity()
                    + " units of '" + product.getName() + "' are in stock");
        }
    }
}