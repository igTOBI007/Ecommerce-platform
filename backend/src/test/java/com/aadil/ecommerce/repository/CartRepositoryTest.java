package com.aadil.ecommerce.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.aadil.ecommerce.entity.Cart;
import com.aadil.ecommerce.entity.CartItem;
import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.entity.User;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class CartRepositoryTest {

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private TestEntityManager entityManager;

    private User savedUser(String email) {
        User user = new User();
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPassword("not-a-real-hash");
        return entityManager.persist(user);
    }

    private Product savedProduct(String name) {
        Category category = new Category();
        category.setName("Category for " + name);
        entityManager.persist(category);

        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal("100.00"));
        product.setStockQuantity(10);
        product.setCategory(category);
        return entityManager.persist(product);
    }

    private Cart newCart(User user) {
        Cart cart = new Cart();
        cart.setUser(user);
        return cart;
    }

    private CartItem newItem(Product product, int quantity) {
        CartItem item = new CartItem();
        item.setProduct(product);
        item.setQuantity(quantity);
        return item;
    }

    @Test
    void findByUserId_returnsTheCartOfThatUser() {
        User user = savedUser("cart@example.com");
        cartRepository.save(newCart(user));

        assertThat(cartRepository.findByUserId(user.getId())).isPresent();
    }

    @Test
    void findByUserId_returnsEmpty_forAUserWithoutACart() {
        User user = savedUser("nocart@example.com");

        assertThat(cartRepository.findByUserId(user.getId())).isEmpty();
    }

    @Test
    void save_rejectsASecondCartForTheSameUser() {
        User user = savedUser("single@example.com");
        cartRepository.saveAndFlush(newCart(user));

        assertThatThrownBy(() -> cartRepository.saveAndFlush(newCart(user)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_savesItemsThroughTheCart() {
        User user = savedUser("items@example.com");
        Product product = savedProduct("Pixel");

        Cart cart = newCart(user);
        cart.addItem(newItem(product, 2));
        Cart saved = cartRepository.save(cart);

        entityManager.flush();
        entityManager.clear();

        Cart found = cartRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getItems()).hasSize(1);
        assertThat(found.getItems().get(0).getQuantity()).isEqualTo(2);
    }

    @Test
    void save_rejectsTheSameProductTwiceInOneCart() {
        User user = savedUser("twice@example.com");
        Product product = savedProduct("Pixel");

        Cart cart = newCart(user);
        cart.addItem(newItem(product, 1));
        cart.addItem(newItem(product, 3));

        assertThatThrownBy(() -> cartRepository.saveAndFlush(cart))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void removeItem_deletesTheItemRow() {
        User user = savedUser("remove@example.com");
        Product product = savedProduct("Pixel");

        CartItem item = newItem(product, 1);
        Cart cart = newCart(user);
        cart.addItem(item);
        Cart saved = cartRepository.save(cart);
        entityManager.flush();

        saved.removeItem(item);
        entityManager.flush();
        entityManager.clear();

        Cart found = cartRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getItems()).isEmpty();
    }
}