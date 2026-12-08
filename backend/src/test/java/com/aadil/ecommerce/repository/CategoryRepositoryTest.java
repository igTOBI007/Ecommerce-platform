package com.aadil.ecommerce.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.aadil.ecommerce.entity.Category;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class CategoryRepositoryTest {

    @Autowired
    private CategoryRepository categoryRepository;

    private Category newCategory(String name) {
        Category category = new Category();
        category.setName(name);
        category.setDescription("Test category");
        return category;
    }

    @Test
    void findByName_returnsTheCategory_whenItExists() {
        categoryRepository.save(newCategory("Electronics"));

        assertThat(categoryRepository.findByName("Electronics")).isPresent();
    }

    @Test
    void findByName_returnsEmpty_whenTheNameIsUnknown() {
        assertThat(categoryRepository.findByName("Unknown")).isEmpty();
    }

    @Test
    void existsByName_isTrueOnlyForSavedNames() {
        categoryRepository.save(newCategory("Books"));

        assertThat(categoryRepository.existsByName("Books")).isTrue();
        assertThat(categoryRepository.existsByName("Toys")).isFalse();
    }
}