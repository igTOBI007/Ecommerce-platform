package com.aadil.ecommerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    private static final String EMAIL = "member@example.com";

    @Mock
    private CartRepository cartRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Spy
    private CartMapper cartMapper = new CartMapper();

    @InjectMocks
    private CartService cartService;

    private User user;
    private Cart cart;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail(EMAIL);

        cart = new Cart();
        cart.setUser(user);

        lenient().when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        lenient().when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        lenient().when(cartRepository.save(any(Cart.class))).thenAnswer(call -> call.getArgument(0));
    }

    private Product product(Long id, String name, String price, int stock) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStockQuantity(stock);
        return product;
    }

    private CartItem lineFor(Product product, int quantity) {
        CartItem item = new CartItem();
        item.setProduct(product);
        item.setQuantity(quantity);
        cart.addItem(item);
        return item;
    }

    @Test
    void getCart_createsACartForAUserWithoutOne() {
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.empty());

        CartResponse response = cartService.getCart(EMAIL);

        assertThat(response.items()).isEmpty();
        verify(cartRepository).save(any(Cart.class));
    }

    @Test
    void getCart_returnsTheExistingCart() {
        lineFor(product(5L, "Pixel", "799.50", 10), 2);

        CartResponse response = cartService.getCart(EMAIL);

        assertThat(response.totalQuantity()).isEqualTo(2);
        verify(cartRepository, never()).save(any(Cart.class));
    }

    @Test
    void getCart_throwsWhenTheUserDoesNotExist() {
        when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.getCart("ghost@example.com"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void addItem_addsANewLine() {
        Product pixel = product(5L, "Pixel", "799.50", 10);
        when(productRepository.findById(5L)).thenReturn(Optional.of(pixel));

        CartResponse response = cartService.addItem(EMAIL, new AddCartItemRequest(5L, 2));

        assertThat(response.items()).hasSize(1);
        assertThat(response.totalQuantity()).isEqualTo(2);
    }

    @Test
    void addItem_mergesTheQuantityIntoAnExistingLine() {
        Product pixel = product(5L, "Pixel", "799.50", 10);
        lineFor(pixel, 3);
        when(productRepository.findById(5L)).thenReturn(Optional.of(pixel));

        CartResponse response = cartService.addItem(EMAIL, new AddCartItemRequest(5L, 2));

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).quantity()).isEqualTo(5);
    }

    @Test
    void addItem_throwsConflict_whenStockCannotCoverTheQuantity() {
        Product pixel = product(5L, "Pixel", "799.50", 1);
        when(productRepository.findById(5L)).thenReturn(Optional.of(pixel));

        assertThatThrownBy(() -> cartService.addItem(EMAIL, new AddCartItemRequest(5L, 2)))
                .isInstanceOf(ConflictException.class);

        assertThat(cart.getItems()).isEmpty();
    }

    @Test
    void addItem_throwsConflict_whenTheMergedQuantityExceedsStock() {
        Product pixel = product(5L, "Pixel", "799.50", 4);
        lineFor(pixel, 3);
        when(productRepository.findById(5L)).thenReturn(Optional.of(pixel));

        assertThatThrownBy(() -> cartService.addItem(EMAIL, new AddCartItemRequest(5L, 2)))
                .isInstanceOf(ConflictException.class);

        assertThat(cart.getItems().get(0).getQuantity()).isEqualTo(3);
    }

    @Test
    void addItem_throwsBadRequest_whenALineWouldExceedTheLimit() {
        Product pixel = product(5L, "Pixel", "799.50", 500);
        lineFor(pixel, 60);
        when(productRepository.findById(5L)).thenReturn(Optional.of(pixel));

        assertThatThrownBy(() -> cartService.addItem(EMAIL, new AddCartItemRequest(5L, 50)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void addItem_throwsNotFound_whenTheProductDoesNotExist() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addItem(EMAIL, new AddCartItemRequest(99L, 1)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateItem_changesTheQuantity() {
        lineFor(product(5L, "Pixel", "799.50", 10), 1);

        CartResponse response = cartService.updateItem(EMAIL, 5L, new UpdateCartItemRequest(4));

        assertThat(response.totalQuantity()).isEqualTo(4);
    }

    @Test
    void updateItem_throwsNotFound_whenTheProductIsNotInTheCart() {
        assertThatThrownBy(() -> cartService.updateItem(EMAIL, 5L, new UpdateCartItemRequest(2)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateItem_throwsConflict_whenStockCannotCoverTheNewQuantity() {
        lineFor(product(5L, "Pixel", "799.50", 3), 1);

        assertThatThrownBy(() -> cartService.updateItem(EMAIL, 5L, new UpdateCartItemRequest(5)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void removeItem_removesTheLine() {
        lineFor(product(5L, "Pixel", "799.50", 10), 1);

        CartResponse response = cartService.removeItem(EMAIL, 5L);

        assertThat(response.items()).isEmpty();
    }

    @Test
    void removeItem_throwsNotFound_whenTheProductIsNotInTheCart() {
        assertThatThrownBy(() -> cartService.removeItem(EMAIL, 5L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void clear_removesEveryLine() {
        lineFor(product(5L, "Pixel", "799.50", 10), 1);
        lineFor(product(6L, "Case", "19.99", 50), 2);

        CartResponse response = cartService.clear(EMAIL);

        assertThat(response.items()).isEmpty();
        assertThat(response.totalQuantity()).isZero();
    }
}