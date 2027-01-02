package com.aadil.ecommerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aadil.ecommerce.dto.AddCartItemRequest;
import com.aadil.ecommerce.dto.CheckoutRequest;
import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.entity.User;
import com.aadil.ecommerce.exception.ConflictException;
import com.aadil.ecommerce.repository.CartRepository;
import com.aadil.ecommerce.repository.CategoryRepository;
import com.aadil.ecommerce.repository.ProductRepository;
import com.aadil.ecommerce.repository.UserRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

// Not @Transactional: checkout must run in its own transaction, or we could not see its rollback.
@SpringBootTest
@ActiveProfiles("test")
class CheckoutRollbackTest {

    private static final String EMAIL = "rollback@example.com";

    @Autowired
    private OrderService orderService;

    @Autowired
    private CartService cartService;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    private User user;
    private Category category;
    private Product available;
    private Product almostGone;

    @BeforeEach
    void saveData() {
        user = new User();
        user.setFullName("Rollback Tester");
        user.setEmail(EMAIL);
        user.setPassword("not-a-real-hash");
        user = userRepository.save(user);

        category = new Category();
        category.setName("Rollback test");
        category = categoryRepository.save(category);

        available = saveProduct("Available", 10);
        almostGone = saveProduct("Almost gone", 5);
    }

    @AfterEach
    void cleanUp() {
        cartRepository.findByUserId(user.getId())
                .ifPresent(cart -> cartRepository.deleteById(cart.getId()));
        productRepository.deleteById(available.getId());
        productRepository.deleteById(almostGone.getId());
        categoryRepository.deleteById(category.getId());
        userRepository.deleteById(user.getId());
    }

    @Test
    void checkout_undoesEverythingWhenOneProductRunsOut() {
        cartService.addItem(EMAIL, new AddCartItemRequest(available.getId(), 2));
        cartService.addItem(EMAIL, new AddCartItemRequest(almostGone.getId(), 3));
        almostGone.setStockQuantity(1);
        productRepository.save(almostGone);

        assertThatThrownBy(() -> orderService.checkout(EMAIL, new CheckoutRequest("12 MG Road")))
                .isInstanceOf(ConflictException.class);

        assertThat(stockOf(available)).isEqualTo(10);
        assertThat(stockOf(almostGone)).isEqualTo(1);
        assertThat(cartService.getCart(EMAIL).items()).hasSize(2);
        assertThat(orderService.findMyOrders(EMAIL, PageRequest.of(0, 10))).isEmpty();
    }

    private Product saveProduct(String name, int stock) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal("100.00"));
        product.setStockQuantity(stock);
        product.setCategory(category);
        return productRepository.save(product);
    }

    private Integer stockOf(Product product) {
        return productRepository.findById(product.getId()).orElseThrow().getStockQuantity();
    }
}