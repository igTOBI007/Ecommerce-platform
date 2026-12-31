package com.aadil.ecommerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aadil.ecommerce.dto.CheckoutRequest;
import com.aadil.ecommerce.dto.OrderResponse;
import com.aadil.ecommerce.entity.Cart;
import com.aadil.ecommerce.entity.CartItem;
import com.aadil.ecommerce.entity.Order;
import com.aadil.ecommerce.entity.OrderStatus;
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
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final String EMAIL = "alice@example.com";
    private static final CheckoutRequest REQUEST = new CheckoutRequest("  12 MG Road, Bengaluru  ");

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Spy
    private OrderMapper orderMapper = new OrderMapper();

    @InjectMocks
    private OrderService orderService;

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
        lenient().when(productRepository.decreaseStock(anyLong(), anyInt())).thenReturn(1);
        lenient().when(orderRepository.save(any(Order.class))).thenAnswer(call -> call.getArgument(0));
    }

    private void putInCart(Long productId, String name, String price, int quantity) {
        Product product = new Product();
        product.setId(productId);
        product.setName(name);
        product.setPrice(new BigDecimal(price));

        CartItem item = new CartItem();
        item.setProduct(product);
        item.setQuantity(quantity);
        cart.addItem(item);
    }

    @Test
    void checkout_createsAPendingOrderWithPricesAndTotal() {
        putInCart(1L, "Pixel", "799.50", 2);
        putInCart(2L, "Case", "19.99", 3);

        OrderResponse response = orderService.checkout(EMAIL, REQUEST);

        assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.shippingAddress()).isEqualTo("12 MG Road, Bengaluru");
        assertThat(response.totalAmount()).isEqualByComparingTo("1658.97");
        assertThat(response.items()).hasSize(2);
        assertThat(response.items().get(0).unitPrice()).isEqualByComparingTo("799.50");
    }

    @Test
    void checkout_savesTheOrderForTheLoggedInUser() {
        putInCart(1L, "Pixel", "799.50", 1);

        orderService.checkout(EMAIL, REQUEST);

        ArgumentCaptor<Order> saved = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(saved.capture());
        assertThat(saved.getValue().getUser()).isSameAs(user);
    }

    @Test
    void checkout_reducesStockInProductIdOrder() {
        putInCart(9L, "Case", "19.99", 3);
        putInCart(4L, "Pixel", "799.50", 2);

        orderService.checkout(EMAIL, REQUEST);

        InOrder calls = inOrder(productRepository);
        calls.verify(productRepository).decreaseStock(4L, 2);
        calls.verify(productRepository).decreaseStock(9L, 3);
    }

    @Test
    void checkout_emptiesTheCart() {
        putInCart(1L, "Pixel", "799.50", 1);

        orderService.checkout(EMAIL, REQUEST);

        assertThat(cart.getItems()).isEmpty();
    }

    @Test
    void checkout_rejectsAnEmptyCart() {
        assertThatThrownBy(() -> orderService.checkout(EMAIL, REQUEST))
                .isInstanceOf(BadRequestException.class);

        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkout_rejectsAUserWhoNeverHadACart() {
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.checkout(EMAIL, REQUEST))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void checkout_failsAndSavesNothingWhenStockIsTooLow() {
        putInCart(1L, "Pixel", "799.50", 2);
        when(productRepository.decreaseStock(1L, 2)).thenReturn(0);

        assertThatThrownBy(() -> orderService.checkout(EMAIL, REQUEST))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Pixel");

        verify(orderRepository, never()).save(any());
        assertThat(cart.getItems()).hasSize(1);
    }
}