package com.aadil.ecommerce.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.aadil.ecommerce.dto.ProductRequest;
import com.aadil.ecommerce.dto.ProductResponse;
import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Product;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ProductMapperTest {

    private final ProductMapper mapper = new ProductMapper();

    private Category category(Long id, String name) {
        Category category = new Category();
        category.setId(id);
        category.setName(name);
        return category;
    }

    @Test
    void toResponse_copiesTheFieldsAndTheCategory() {
        Product product = new Product();
        product.setId(5L);
        product.setName("Pixel");
        product.setDescription("A phone");
        product.setPrice(new BigDecimal("799.00"));
        product.setStockQuantity(10);
        product.setImageUrl("https://example.com/pixel.png");
        product.setCategory(category(3L, "Phones"));
        product.setCreatedAt(Instant.parse("2026-12-01T10:00:00Z"));

        ProductResponse response = mapper.toResponse(product);

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.name()).isEqualTo("Pixel");
        assertThat(response.price()).isEqualByComparingTo("799.00");
        assertThat(response.stockQuantity()).isEqualTo(10);
        assertThat(response.categoryId()).isEqualTo(3L);
        assertThat(response.categoryName()).isEqualTo("Phones");
        assertThat(response.createdAt()).isEqualTo(Instant.parse("2026-12-01T10:00:00Z"));
    }

    @Test
    void toEntity_trimsTextAndStoresThePriceWithTwoDecimals() {
        ProductRequest request = new ProductRequest(
                "  Pixel ", "  A phone ", new BigDecimal("799.5"), 10, " https://example.com/p.png ", 3L);

        Product product = mapper.toEntity(request, category(3L, "Phones"));

        assertThat(product.getName()).isEqualTo("Pixel");
        assertThat(product.getDescription()).isEqualTo("A phone");
        assertThat(product.getPrice()).isEqualTo(new BigDecimal("799.50"));
        assertThat(product.getImageUrl()).isEqualTo("https://example.com/p.png");
        assertThat(product.getCategory().getName()).isEqualTo("Phones");
    }

    @Test
    void toEntity_turnsBlankOptionalFieldsIntoNull() {
        ProductRequest request = new ProductRequest(
                "Pixel", "   ", new BigDecimal("799.00"), 10, "", 3L);

        Product product = mapper.toEntity(request, category(3L, "Phones"));

        assertThat(product.getDescription()).isNull();
        assertThat(product.getImageUrl()).isNull();
    }

    @Test
    void updateEntity_replacesEveryFieldIncludingTheCategory() {
        Product existing = new Product();
        existing.setName("Old");
        existing.setPrice(new BigDecimal("1.00"));
        existing.setStockQuantity(1);
        existing.setCategory(category(1L, "Old category"));

        ProductRequest request = new ProductRequest(
                "New", "Fresh", new BigDecimal("20.00"), 7, null, 2L);

        mapper.updateEntity(existing, request, category(2L, "New category"));

        assertThat(existing.getName()).isEqualTo("New");
        assertThat(existing.getDescription()).isEqualTo("Fresh");
        assertThat(existing.getPrice()).isEqualByComparingTo("20.00");
        assertThat(existing.getStockQuantity()).isEqualTo(7);
        assertThat(existing.getCategory().getName()).isEqualTo("New category");
    }
}