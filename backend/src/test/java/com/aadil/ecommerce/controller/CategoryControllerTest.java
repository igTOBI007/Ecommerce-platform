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
class CategoryControllerTest {

    private static final String URL = "/api/categories";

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

    private String categoryBody(String name) {
        return """
                {"name": "%s", "description": "Test description"}
                """.formatted(name);
    }

    @Test
    void list_isPublicAndSortedByName() throws Exception {
        savedCategory("Toys");
        savedCategory("Books");

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Books"))
                .andExpect(jsonPath("$[1].name").value("Toys"));
    }

    @Test
    void get_isPublic() throws Exception {
        Category books = savedCategory("Books");

        mockMvc.perform(get(URL + "/" + books.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Books"));
    }

    @Test
    void get_returns404_whenTheCategoryDoesNotExist() throws Exception {
        mockMvc.perform(get(URL + "/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_returns401_withoutAToken() throws Exception {
        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoryBody("Books")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void create_returns403_forARegularUser() throws Exception {
        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, userBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoryBody("Books")))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_returns201WithALocationHeader_forAnAdmin() throws Exception {
        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoryBody("Books")))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.name").value("Books"));
    }

    @Test
    void create_returns409_forADuplicateNameIgnoringCase() throws Exception {
        savedCategory("Books");

        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoryBody("books")))
                .andExpect(status().isConflict());
    }

    @Test
    void create_returns400_forABlankName() throws Exception {
        mockMvc.perform(post(URL)
                        .header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoryBody("   ")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_changesTheCategory_forAnAdmin() throws Exception {
        Category books = savedCategory("Books");

        mockMvc.perform(put(URL + "/" + books.getId())
                        .header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoryBody("Books and Media")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Books and Media"));
    }

    @Test
    void update_returns403_forARegularUser() throws Exception {
        Category books = savedCategory("Books");

        mockMvc.perform(put(URL + "/" + books.getId())
                        .header(HttpHeaders.AUTHORIZATION, userBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoryBody("Hacked")))
                .andExpect(status().isForbidden());
    }

    @Test
    void update_returns409_whenTheNameBelongsToAnotherCategory() throws Exception {
        savedCategory("Books");
        Category toys = savedCategory("Toys");

        mockMvc.perform(put(URL + "/" + toys.getId())
                        .header(HttpHeaders.AUTHORIZATION, adminBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(categoryBody("books")))
                .andExpect(status().isConflict());
    }

    @Test
    void delete_returns204AndRemovesTheCategory_forAnAdmin() throws Exception {
        Category books = savedCategory("Books");

        mockMvc.perform(delete(URL + "/" + books.getId())
                        .header(HttpHeaders.AUTHORIZATION, adminBearer))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(URL + "/" + books.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_returns409_whenProductsStillUseTheCategory() throws Exception {
        Category phones = savedCategory("Phones");

        Product product = new Product();
        product.setName("Pixel");
        product.setPrice(new BigDecimal("799.00"));
        product.setStockQuantity(5);
        product.setCategory(phones);
        productRepository.save(product);

        mockMvc.perform(delete(URL + "/" + phones.getId())
                        .header(HttpHeaders.AUTHORIZATION, adminBearer))
                .andExpect(status().isConflict());
    }

    @Test
    void delete_returns404_whenTheCategoryDoesNotExist() throws Exception {
        mockMvc.perform(delete(URL + "/999999")
                        .header(HttpHeaders.AUTHORIZATION, adminBearer))
                .andExpect(status().isNotFound());
    }
}