package com.aadil.ecommerce.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.aadil.ecommerce.dto.CategoryRequest;
import com.aadil.ecommerce.dto.CategoryResponse;
import com.aadil.ecommerce.entity.Category;
import org.junit.jupiter.api.Test;

class CategoryMapperTest {

    private final CategoryMapper mapper = new CategoryMapper();

    @Test
    void toResponse_copiesTheFields() {
        Category category = new Category();
        category.setId(7L);
        category.setName("Books");
        category.setDescription("Paper and digital");

        CategoryResponse response = mapper.toResponse(category);

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.name()).isEqualTo("Books");
        assertThat(response.description()).isEqualTo("Paper and digital");
    }

    @Test
    void toEntity_trimsTheNameAndTheDescription() {
        Category category = mapper.toEntity(new CategoryRequest("  Books  ", "  Paper  "));

        assertThat(category.getName()).isEqualTo("Books");
        assertThat(category.getDescription()).isEqualTo("Paper");
    }

    @Test
    void toEntity_turnsABlankDescriptionIntoNull() {
        Category category = mapper.toEntity(new CategoryRequest("Books", "   "));

        assertThat(category.getDescription()).isNull();
    }

    @Test
    void updateEntity_replacesTheNameAndTheDescription() {
        Category existing = new Category();
        existing.setName("Old name");
        existing.setDescription("Old description");

        mapper.updateEntity(existing, new CategoryRequest("New name", "New description"));

        assertThat(existing.getName()).isEqualTo("New name");
        assertThat(existing.getDescription()).isEqualTo("New description");
    }
}