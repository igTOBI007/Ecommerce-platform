package com.aadil.ecommerce.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.entity.Role;
import com.aadil.ecommerce.entity.RoleName;
import com.aadil.ecommerce.entity.User;
import com.aadil.ecommerce.repository.CategoryRepository;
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
class CartControllerTest {

    private static final long UNKNOWN_PRODUCT_ID = 999_999L;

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
    void getCartWithoutTokenReturns401() throws Exception {
        send(get("/api/cart"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void newUserGetsAnEmptyCart() throws Exception {
        readCart(aliceToken)
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalQuantity").value(0))
                .andExpect(jsonPath("$.totalAmount").value(0.0));
    }

    @Test
    void addItemReturnsTheCartWithTotals() throws Exception {
        addItem(aliceToken, mouseId, 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].productName").value("Wireless Mouse"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(799.5))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].lineTotal").value(1599.0))
                .andExpect(jsonPath("$.totalQuantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(1599.0));
    }

    @Test
    void addingTheSameProductTwiceMergesTheQuantities() throws Exception {
        addItem(aliceToken, mouseId, 2).andExpect(status().isOk());
        addItem(aliceToken, mouseId, 3).andExpect(status().isOk());

        readCart(aliceToken)
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(5))
                .andExpect(jsonPath("$.totalAmount").value(3997.5));
    }

    @Test
    void addItemReturns409WhenStockCannotCoverIt() throws Exception {
        addItem(aliceToken, keyboardId, 6)
                .andExpect(status().isConflict());
    }

    @Test
    void addItemReturns404ForAnUnknownProduct() throws Exception {
        addItem(aliceToken, UNKNOWN_PRODUCT_ID, 1)
                .andExpect(status().isNotFound());
    }

    @Test
    void addItemReturns400ForQuantityZero() throws Exception {
        addItem(aliceToken, mouseId, 0)
                .andExpect(status().isBadRequest());
    }

    @Test
    void addItemWithoutTokenReturns401() throws Exception {
        send(post("/api/cart/items")
                .contentType(MediaType.APPLICATION_JSON)
                .content(addItemJson(mouseId, 1)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updateItemChangesTheQuantity() throws Exception {
        addItem(aliceToken, mouseId, 2).andExpect(status().isOk());

        updateItem(aliceToken, mouseId, 4).andExpect(status().isOk());

        readCart(aliceToken)
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(4))
                .andExpect(jsonPath("$.totalAmount").value(3198.0));
    }

    @Test
    void updateItemReturns404WhenTheProductIsNotInTheCart() throws Exception {
        updateItem(aliceToken, mouseId, 1)
                .andExpect(status().isNotFound());
    }

    @Test
    void removeItemDeletesOnlyThatLine() throws Exception {
        addItem(aliceToken, mouseId, 1).andExpect(status().isOk());
        addItem(aliceToken, keyboardId, 1).andExpect(status().isOk());

        send(delete("/api/cart/items/{productId}", mouseId)
                .header(HttpHeaders.AUTHORIZATION, bearer(aliceToken)))
                .andExpect(status().isOk());

        readCart(aliceToken)
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].productName").value("Mechanical Keyboard"))
                .andExpect(jsonPath("$.totalAmount").value(2499.0));
    }

    @Test
    void clearCartRemovesEveryLine() throws Exception {
        addItem(aliceToken, mouseId, 1).andExpect(status().isOk());
        addItem(aliceToken, keyboardId, 1).andExpect(status().isOk());

        send(delete("/api/cart")
                .header(HttpHeaders.AUTHORIZATION, bearer(aliceToken)))
                .andExpect(status().isOk());

        readCart(aliceToken)
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalAmount").value(0.0));
    }

    @Test
    void eachUserHasASeparateCart() throws Exception {
        addItem(aliceToken, mouseId, 2).andExpect(status().isOk());

        readCart(bobToken)
                .andExpect(jsonPath("$.items.length()").value(0));

        readCart(aliceToken)
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalQuantity").value(2));
    }

    // In production every request gets its own Hibernate session. Here the whole test shares
    // one, so we write pending SQL and empty the session before each request to match that.
    private ResultActions send(RequestBuilder request) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(request);
    }

    private ResultActions readCart(String token) throws Exception {
        return send(get("/api/cart")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());
    }

    private ResultActions addItem(String token, Long productId, int quantity) throws Exception {
        return send(post("/api/cart/items")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(addItemJson(productId, quantity)));
    }

    private ResultActions updateItem(String token, Long productId, int quantity) throws Exception {
        return send(put("/api/cart/items/{productId}", productId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "quantity": %d }
                        """.formatted(quantity)));
    }

    private String addItemJson(Long productId, int quantity) {
        return """
                { "productId": %d, "quantity": %d }
                """.formatted(productId, quantity);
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