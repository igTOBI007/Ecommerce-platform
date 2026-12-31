package com.aadil.ecommerce.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Order;
import com.aadil.ecommerce.entity.OrderItem;
import com.aadil.ecommerce.entity.OrderStatus;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.entity.User;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class OrderRepositoryTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private TestEntityManager entityManager;

    private User savedUser(String email) {
        User user = new User();
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPassword("not-a-real-hash");
        return entityManager.persist(user);
    }

    private Product savedProduct(String name, String price) {
        Category category = new Category();
        category.setName("Category for " + name);
        entityManager.persist(category);

        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStockQuantity(10);
        product.setCategory(category);
        return entityManager.persist(product);
    }

    private Order newOrder(User user, String total) {
        Order order = new Order();
        order.setUser(user);
        order.setTotalAmount(new BigDecimal(total));
        order.setShippingAddress("12 Test Street, Bengaluru");
        return order;
    }

    private OrderItem newItem(Product product, int quantity, String unitPrice) {
        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setQuantity(quantity);
        item.setUnitPrice(new BigDecimal(unitPrice));
        return item;
    }

    @Test
    void findByUserIdOrderByCreatedAtDesc_returnsOnlyThatUsersOrdersNewestFirst()
            throws InterruptedException {
        User aadil = savedUser("aadil@example.com");
        User other = savedUser("other@example.com");

        Order first = orderRepository.save(newOrder(aadil, "100.00"));
        Thread.sleep(10);
        Order second = orderRepository.save(newOrder(aadil, "200.00"));
        orderRepository.save(newOrder(other, "300.00"));

        List<Order> result = orderRepository.findByUserIdOrderByCreatedAtDesc(aadil.getId());

        assertThat(result)
                .extracting(Order::getId)
                .containsExactly(second.getId(), first.getId());
    }

    @Test
    void save_startsAsPending_andSavesItsItemsThroughTheOrder() {
        User user = savedUser("pending@example.com");
        Product product = savedProduct("Pixel", "799.00");

        Order order = newOrder(user, "1598.00");
        order.addItem(newItem(product, 2, "799.00"));
        Order saved = orderRepository.save(order);

        entityManager.flush();
        entityManager.clear();

        Order found = orderRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(found.getItems()).hasSize(1);
    }

    @Test
    void orderItem_keepsItsOwnPrice_whenTheProductPriceChangesLater() {
        User user = savedUser("snapshot@example.com");
        Product product = savedProduct("Pixel", "100.00");

        Order order = newOrder(user, "100.00");
        order.addItem(newItem(product, 1, "100.00"));
        Order saved = orderRepository.save(order);
        entityManager.flush();

        product.setPrice(new BigDecimal("150.00"));
        entityManager.flush();
        entityManager.clear();

        Order found = orderRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getItems().get(0).getUnitPrice()).isEqualByComparingTo("100.00");
    }

    @Test
    void changeStatus_changesTheOrderWhenTheCurrentStatusMatches() {
        Order order = orderRepository.save(newOrder(savedUser("status@example.com"), "100.00"));

        int updatedRows = orderRepository.changeStatus(
                order.getId(), OrderStatus.PENDING, OrderStatus.PAID);

        assertThat(updatedRows).isEqualTo(1);
        assertThat(statusInDatabase(order)).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void changeStatus_changesNothingWhenAnotherRequestWasFaster() {
        Order order = orderRepository.save(newOrder(savedUser("status@example.com"), "100.00"));
        orderRepository.changeStatus(order.getId(), OrderStatus.PENDING, OrderStatus.CANCELLED);

        int updatedRows = orderRepository.changeStatus(
                order.getId(), OrderStatus.PENDING, OrderStatus.PAID);

        assertThat(updatedRows).isZero();
        assertThat(statusInDatabase(order)).isEqualTo(OrderStatus.CANCELLED);
    }

    // The update skips Hibernate's session, so clear it before reading the real value.
    private OrderStatus statusInDatabase(Order order) {
        entityManager.clear();
        return orderRepository.findById(order.getId()).orElseThrow().getStatus();
    }
}