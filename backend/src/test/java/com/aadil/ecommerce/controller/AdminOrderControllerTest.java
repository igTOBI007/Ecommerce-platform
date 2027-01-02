package com.aadil.ecommerce.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Order;
import com.aadil.ecommerce.entity.OrderItem;
import com.aadil.ecommerce.entity.OrderStatus;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.entity.Role;
import com.aadil.ecommerce.entity.RoleName;
import com.aadil.ecommerce.entity.User;
import com.aadil.ecommerce.repository.CategoryRepository;
import com.aadil.ecommerce.repository.OrderRepository;
import com.aadil.ecommerce.repository.ProductRepository;
import com.aadil.ecommerce.repository.RoleRepository;
import com.aadil.ecommerce.repository.UserRepository;
import com.aadil.ecommerce.service.TokenService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminOrderControllerTest {

    private static final int STOCK = 10;
    private static final int ORDERED = 2;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private TokenService tokenService;

    @PersistenceContext
    private EntityManager entityManager;

    private User customer;
    private Product product;
    private String customerToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        customer = saveUser("Alice", "alice@example.com", saveRole(RoleName.ROLE_USER));
        User admin = saveUser("Admin", "admin@example.com", saveRole(RoleName.ROLE_ADMIN));
        customerToken = tokenService.generateToken(customer);
        adminToken = tokenService.generateToken(admin);

        Category category = new Category();
        category.setName("Electronics");
        categoryRepository.save(category);

        product = new Product();
        product.setName("Wireless Mouse");
        product.setPrice(new BigDecimal("799.50"));
        product.setStockQuantity(STOCK);
        product.setCategory(category);
        productRepository.save(product);
    }

    @Test
    void listWithoutTokenReturns401() throws Exception {
        send(get("/api/admin/orders")).andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotListAllOrders() throws Exception {
        send(get("/api/admin/orders").header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotChangeAStatus() throws Exception {
        Long orderId = saveOrder(OrderStatus.PENDING);

        changeStatus(customerToken, orderId, "PAID").andExpect(status().isForbidden());

        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.PENDING);
    }

    @Test
    void adminSeesEveryOrderNewestFirst() throws Exception {
        Long first = saveOrder(OrderStatus.PENDING);
        Long second = saveOrder(OrderStatus.PAID);

        list("")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(second))
                .andExpect(jsonPath("$.content[1].id").value(first));
    }

    @Test
    void adminCanFilterByStatus() throws Exception {
        saveOrder(OrderStatus.PENDING);
        Long paid = saveOrder(OrderStatus.PAID);

        list("?status=PAID")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(paid));
    }

    @Test
    void unknownStatusFilterReturns400() throws Exception {
        list("?status=BANANA").andExpect(status().isBadRequest());
    }

    @Test
    void adminMovesAnOrderFromPendingToDelivered() throws Exception {
        Long orderId = saveOrder(OrderStatus.PENDING);

        for (String next : new String[] {"PAID", "SHIPPED", "DELIVERED"}) {
            changeStatus(adminToken, orderId, next)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(next));
        }

        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.DELIVERED);
    }

    @Test
    void skippingAStepReturns409() throws Exception {
        Long orderId = saveOrder(OrderStatus.PENDING);

        changeStatus(adminToken, orderId, "SHIPPED").andExpect(status().isConflict());
    }

    @Test
    void cancellingAPaidOrderReturnsTheStock() throws Exception {
        Long orderId = saveOrder(OrderStatus.PAID);

        changeStatus(adminToken, orderId, "CANCELLED").andExpect(status().isOk());

        entityManager.flush();
        entityManager.clear();
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStockQuantity())
                .isEqualTo(STOCK + ORDERED);
    }

    @Test
    void unknownStatusReturns400() throws Exception {
        Long orderId = saveOrder(OrderStatus.PENDING);

        changeStatus(adminToken, orderId, "BANANA").andExpect(status().isBadRequest());
    }

    @Test
    void unknownOrderReturns404() throws Exception {
        changeStatus(adminToken, 999_999L, "PAID").andExpect(status().isNotFound());
    }

    // In production every request gets its own Hibernate session. Here the whole test shares
    // one, so we write pending SQL and empty the session before each request to match that.
    private ResultActions send(RequestBuilder request) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(request);
    }

    private ResultActions list(String query) throws Exception {
        return send(get("/api/admin/orders" + query)
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)));
    }

    private ResultActions changeStatus(String token, Long orderId, String next) throws Exception {
        return send(put("/api/admin/orders/{id}/status", orderId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "status": "%s" }
                        """.formatted(next)));
    }

    private OrderStatus statusOf(Long orderId) {
        entityManager.flush();
        entityManager.clear();
        return orderRepository.findById(orderId).orElseThrow().getStatus();
    }

    private Long saveOrder(OrderStatus status) {
        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setQuantity(ORDERED);
        item.setUnitPrice(product.getPrice());

        Order order = new Order();
        order.setUser(customer);
        order.setStatus(status);
        order.setShippingAddress("12 MG Road, Bengaluru 560001");
        order.setTotalAmount(new BigDecimal("1599.00"));
        order.addItem(item);
        return orderRepository.save(order).getId();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private Role saveRole(RoleName name) {
        Role role = new Role();
        role.setName(name);
        return roleRepository.save(role);
    }

    private User saveUser(String fullName, String email, Role role) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPassword("not-a-real-hash");
        user.setRoles(new HashSet<>(Set.of(role)));
        return userRepository.save(user);
    }
}