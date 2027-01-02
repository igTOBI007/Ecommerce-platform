package com.aadil.ecommerce.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Order;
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
class OrderControllerTest {

    private static final String ADDRESS = "12 MG Road, Bengaluru 560001";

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

    private String aliceToken;
    private String bobToken;
    private Long mouseId;
    private Long keyboardId;

    @BeforeEach
    void setUp() {
        Role userRole = new Role();
        userRole.setName(RoleName.ROLE_USER);
        userRole = roleRepository.save(userRole);

        aliceToken = tokenService.generateToken(saveUser("Alice", "alice@example.com", userRole));
        bobToken = tokenService.generateToken(saveUser("Bob", "bob@example.com", userRole));

        Category category = new Category();
        category.setName("Electronics");
        category = categoryRepository.save(category);

        mouseId = saveProduct("Wireless Mouse", "799.50", 10, category).getId();
        keyboardId = saveProduct("Mechanical Keyboard", "2499.00", 5, category).getId();
    }

    @Test
    void checkoutWithoutTokenReturns401() throws Exception {
        send(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(addressJson(ADDRESS)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void checkoutReturns201WithTheOrderAndItsLocation() throws Exception {
        addToCart(aliceToken, mouseId, 2);
        addToCart(aliceToken, keyboardId, 1);

        ResultActions result = checkout(aliceToken, ADDRESS);

        result.andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/orders/" + latestOrderId()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(4098.0))
                .andExpect(jsonPath("$.shippingAddress").value(ADDRESS))
                .andExpect(jsonPath("$.items.length()").value(2));
    }

    @Test
    void checkoutReducesTheStockAndEmptiesTheCart() throws Exception {
        addToCart(aliceToken, mouseId, 2);

        checkout(aliceToken, ADDRESS).andExpect(status().isCreated());

        assertThat(stockOf(mouseId)).isEqualTo(8);
        send(get("/api/cart").header(HttpHeaders.AUTHORIZATION, bearer(aliceToken)))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void checkoutWithAnEmptyCartReturns400() throws Exception {
        checkout(aliceToken, ADDRESS).andExpect(status().isBadRequest());
    }

    @Test
    void checkoutWithABlankAddressReturns400() throws Exception {
        addToCart(aliceToken, mouseId, 1);

        checkout(aliceToken, "   ").andExpect(status().isBadRequest());
    }

    @Test
    void checkoutReturns409WhenTheStockDroppedAfterAddingToTheCart() throws Exception {
        addToCart(aliceToken, keyboardId, 4);
        productRepository.findById(keyboardId).orElseThrow().setStockQuantity(3);

        checkout(aliceToken, ADDRESS).andExpect(status().isConflict());
    }

    @Test
    void orderKeepsThePricePaidWhenTheProductPriceChanges() throws Exception {
        Long orderId = placeOrder(aliceToken, mouseId, 2);
        productRepository.findById(mouseId).orElseThrow().setPrice(new BigDecimal("999.00"));

        getOrder(aliceToken, orderId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].unitPrice").value(799.5))
                .andExpect(jsonPath("$.totalAmount").value(1599.0));
    }

    @Test
    void myOrdersListsOnlyMyOrdersNewestFirst() throws Exception {
        Long first = placeOrder(aliceToken, mouseId, 1);
        Long second = placeOrder(aliceToken, keyboardId, 1);
        placeOrder(bobToken, mouseId, 1);

        send(get("/api/orders").header(HttpHeaders.AUTHORIZATION, bearer(aliceToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(second))
                .andExpect(jsonPath("$.content[1].id").value(first));
    }

    @Test
    void someoneElsesOrderReturns404() throws Exception {
        Long orderId = placeOrder(aliceToken, mouseId, 1);

        getOrder(bobToken, orderId).andExpect(status().isNotFound());
    }

    @Test
    void cancelReturnsTheStock() throws Exception {
        Long orderId = placeOrder(aliceToken, mouseId, 3);

        cancel(aliceToken, orderId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(stockOf(mouseId)).isEqualTo(10);
    }

    @Test
    void cancelReturns409ForAPaidOrder() throws Exception {
        Long orderId = placeOrder(aliceToken, mouseId, 1);
        orderRepository.findById(orderId).orElseThrow().setStatus(OrderStatus.PAID);

        cancel(aliceToken, orderId).andExpect(status().isConflict());
    }

    @Test
    void cancelReturns404ForSomeoneElsesOrder() throws Exception {
        Long orderId = placeOrder(aliceToken, mouseId, 1);

        cancel(bobToken, orderId).andExpect(status().isNotFound());

        assertThat(stockOf(mouseId)).isEqualTo(9);
    }

    // In production every request gets its own Hibernate session. Here the whole test shares
    // one, so we write pending SQL and empty the session before each request to match that.
    private ResultActions send(RequestBuilder request) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(request);
    }

    private void addToCart(String token, Long productId, int quantity) throws Exception {
        send(post("/api/cart/items")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "productId": %d, "quantity": %d }
                        """.formatted(productId, quantity)))
                .andExpect(status().isOk());
    }

    private ResultActions checkout(String token, String address) throws Exception {
        return send(post("/api/orders")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(addressJson(address)));
    }

    private Long placeOrder(String token, Long productId, int quantity) throws Exception {
        addToCart(token, productId, quantity);
        checkout(token, ADDRESS).andExpect(status().isCreated());
        return latestOrderId();
    }

    private ResultActions getOrder(String token, Long orderId) throws Exception {
        return send(get("/api/orders/{id}", orderId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions cancel(String token, Long orderId) throws Exception {
        return send(post("/api/orders/{id}/cancel", orderId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private Long latestOrderId() {
        return orderRepository.findAll().stream()
                .map(Order::getId)
                .max(Long::compareTo)
                .orElseThrow();
    }

    private Integer stockOf(Long productId) {
        entityManager.flush();
        entityManager.clear();
        return productRepository.findById(productId).orElseThrow().getStockQuantity();
    }

    private String addressJson(String address) {
        return """
                { "shippingAddress": "%s" }
                """.formatted(address);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private User saveUser(String fullName, String email, Role role) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPassword("not-a-real-hash");
        user.setRoles(new HashSet<>(Set.of(role)));
        return userRepository.save(user);
    }

    private Product saveProduct(String name, String price, int stock, Category category) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStockQuantity(stock);
        product.setCategory(category);
        return productRepository.save(product);
    }
}