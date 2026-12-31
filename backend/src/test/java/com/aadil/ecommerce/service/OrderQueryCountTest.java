package com.aadil.ecommerce.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.aadil.ecommerce.dto.OrderResponse;
import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Order;
import com.aadil.ecommerce.entity.OrderItem;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.entity.User;
import com.aadil.ecommerce.repository.CategoryRepository;
import com.aadil.ecommerce.repository.OrderRepository;
import com.aadil.ecommerce.repository.ProductRepository;
import com.aadil.ecommerce.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrderQueryCountTest {

    private static final String EMAIL = "alice@example.com";
    private static final int ORDERS = 10;

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void findMyOrders_doesNotRunExtraQueriesPerOrder() {
        saveOrdersWithDifferentProducts();
        entityManager.flush();
        entityManager.clear();

        Statistics statistics = entityManager.getEntityManagerFactory()
                .unwrap(SessionFactory.class)
                .getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        Page<OrderResponse> orders = orderService.findMyOrders(EMAIL, PageRequest.of(0, ORDERS));

        long queries = statistics.getPrepareStatementCount();
        statistics.setStatisticsEnabled(false);

        assertThat(orders.getContent()).hasSize(ORDERS);
        assertThat(queries).isLessThanOrEqualTo(4);
    }

    private void saveOrdersWithDifferentProducts() {
        User user = new User();
        user.setFullName("Alice");
        user.setEmail(EMAIL);
        user.setPassword("not-a-real-hash");
        userRepository.save(user);

        Category category = new Category();
        category.setName("Phones");
        categoryRepository.save(category);

        for (int i = 1; i <= ORDERS; i++) {
            Product product = new Product();
            product.setName("Phone " + i);
            product.setPrice(new BigDecimal("100.00"));
            product.setStockQuantity(10);
            product.setCategory(category);
            productRepository.save(product);

            OrderItem item = new OrderItem();
            item.setProduct(product);
            item.setQuantity(1);
            item.setUnitPrice(product.getPrice());

            Order order = new Order();
            order.setUser(user);
            order.setShippingAddress("12 MG Road, Bengaluru");
            order.setTotalAmount(product.getPrice());
            order.addItem(item);
            orderRepository.save(order);
        }
    }
}