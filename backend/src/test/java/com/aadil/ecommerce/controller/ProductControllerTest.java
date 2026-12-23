package com.aadil.ecommerce.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProductControllerTest {

    private static final String URL = "/api/products";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    private String userBearer;
    private String adminBearer;

    @BeforeEach
    void setUp() {
        Role userRole = savedRole(RoleName.ROLE_USER);
        Role adminRole = savedRole(RoleName.ROLE_ADMIN);

        User member = savedUser("member@example.com", userRole);
        User boss = savedUser("boss@example.com", userRole, adminRole);

        userBearer = "Bearer " + tokenService.generateToken(member);
        adminBearer = "Bearer " + tokenService.generateToken(boss);
    }

    private Role savedRole(RoleName roleName) {
        Role role = new Role();
        role.setName(roleName);
        return roleRepository.save(role);
    }

    private User savedUser(String email, Role... roles) {
        User user = new User();
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPassword("not-a-real-hash");
        for (Role role : roles) {
            user.getRoles().add(role);
        }
        return userRepository.save(user);
    }

    private Category savedCategory(String name) {
        Category category = new Category();
        category.setName(name);
        return categoryRepository.save(category);
    }

    private Product savedProduct(String name, String price, Category category) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStockQuantity(10);
        product.setCategory(category);
        return productRepository.save(product);
    }

    private String productBody(String name, String price, Long categoryId) {
        return """
                {"name": "%s", "description": "Test product", "price": %s, "stockQuantity": 10, "categoryId": %s}
                """.formatted(name, price, categoryId);
    }

    @Test
    void get_isPublic() throws Exception {
        Category phones = savedCategory("Phones");
        Product pixel = savedProduct("Pixel", "799.00", phones);

        mockMvc.perform(get(URL + "/" + pixel.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Pixel"))
                .andExpect(jsonPath("$.categoryName").value("Phones"));
    }

    @Test
    void get_returns404_whenTheProductDoesNotExist() throws Exception {
        mockMvc.perform(get(URL + "/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_returns401_withoutAToken() throws Exception {
        Category phones = savedCategory("Phones");

        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Pixel", "799.5", phones.getId())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void create_returns403_forARegularUser() throws Exception {
        Category phones = savedCategory("Phones");

        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, userBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Pixel", "799.5", phones.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_returns201WithALocationHeader_forAnAdmin() throws Exception {
        Category phones = savedCategory("Phones");

        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Pixel", "799.5", phones.getId())))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.name").value("Pixel"))
                .andExpect(jsonPath("$.price").value(799.5))
                .andExpect(jsonPath("$.categoryName").value("Phones"));
    }

    @Test
    void create_returns404_whenTheCategoryDoesNotExist() throws Exception {
        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Pixel", "799.5", 999999L)))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_returns400_forAZeroPrice() throws Exception {
        Category phones = savedCategory("Phones");

        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Pixel", "0", phones.getId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_changesTheProduct_forAnAdmin() throws Exception {
        Category phones = savedCategory("Phones");
        Product pixel = savedProduct("Pixel", "799.00", phones);

        mockMvc.perform(put(URL + "/" + pixel.getId())
                        .header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Pixel Pro", "899.00", phones.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Pixel Pro"))
                .andExpect(jsonPath("$.price").value(899.0));
    }

    @Test
    void update_returns403_forARegularUser() throws Exception {
        Category phones = savedCategory("Phones");
        Product pixel = savedProduct("Pixel", "799.00", phones);

        mockMvc.perform(put(URL + "/" + pixel.getId())
                        .header(HttpHeaders.AUTHORIZATION, userBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("Hacked", "1.00", phones.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void delete_returns204AndRemovesTheProduct_forAnAdmin() throws Exception {
        Category phones = savedCategory("Phones");
        Product pixel = savedProduct("Pixel", "799.00", phones);

        mockMvc.perform(delete(URL + "/" + pixel.getId())
                        .header(HttpHeaders.AUTHORIZATION, adminBearer))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(URL + "/" + pixel.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_returns403_forARegularUser() throws Exception {
        Category phones = savedCategory("Phones");
        Product pixel = savedProduct("Pixel", "799.00", phones);

        mockMvc.perform(delete(URL + "/" + pixel.getId())
                        .header(HttpHeaders.AUTHORIZATION, userBearer))
                .andExpect(status().isForbidden());
    }

    @Test
    void list_isPublicAndPaged() throws Exception {
        Category phones = savedCategory("Phones");
        savedProduct("Cheap", "100.00", phones);
        savedProduct("Mid", "200.00", phones);
        savedProduct("Premium", "300.00", phones);

        mockMvc.perform(get(URL).param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));
    }

    @Test
    void list_searchesByNameIgnoringCase() throws Exception {
        Category phones = savedCategory("Phones");
        savedProduct("Pixel 9", "799.00", phones);
        savedProduct("pixel case", "19.00", phones);
        savedProduct("Galaxy", "699.00", phones);

        mockMvc.perform(get(URL).param("search", "PIX"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void list_searchTreatsPercentAsALiteralCharacter() throws Exception {
        Category clothes = savedCategory("Clothes");
        savedProduct("Cotton 100% shirt", "25.00", clothes);
        savedProduct("Cotton shirt", "20.00", clothes);

        mockMvc.perform(get(URL).param("search", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Cotton 100% shirt"));
    }

    @Test
    void list_filtersByCategory() throws Exception {
        Category phones = savedCategory("Phones");
        Category books = savedCategory("Books");
        savedProduct("Pixel", "799.00", phones);
        savedProduct("Galaxy", "699.00", phones);
        savedProduct("Novel", "9.99", books);

        mockMvc.perform(get(URL).param("categoryId", phones.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void list_filtersByPriceRange() throws Exception {
        Category phones = savedCategory("Phones");
        savedProduct("Cheap", "100.00", phones);
        savedProduct("Mid", "200.00", phones);
        savedProduct("Premium", "300.00", phones);

        mockMvc.perform(get(URL).param("minPrice", "150").param("maxPrice", "250"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Mid"));
    }

    @Test
    void list_sortsByPriceDescending() throws Exception {
        Category phones = savedCategory("Phones");
        savedProduct("Cheap", "100.00", phones);
        savedProduct("Premium", "300.00", phones);
        savedProduct("Mid", "200.00", phones);

        mockMvc.perform(get(URL).param("sort", "price,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Premium"))
                .andExpect(jsonPath("$.content[1].name").value("Mid"))
                .andExpect(jsonPath("$.content[2].name").value("Cheap"));
    }

    @Test
    void list_returns400_forAnUnknownSortField() throws Exception {
        mockMvc.perform(get(URL).param("sort", "password,asc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void list_returns400_whenTheMinimumPriceIsAboveTheMaximum() throws Exception {
        mockMvc.perform(get(URL).param("minPrice", "900").param("maxPrice", "100"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void list_capsThePageSizeAtOneHundred() throws Exception {
        mockMvc.perform(get(URL).param("size", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(100));
    }
}