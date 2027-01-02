package com.aadil.ecommerce.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Product;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class ProductRepositoryTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TestEntityManager entityManager;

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

    @Test
    void findByCategoryId_returnsOnlyProductsOfThatCategory() {
        Category phones = savedCategory("Phones");
        Category books = savedCategory("Books");
        savedProduct("Pixel", "799.00", phones);
        savedProduct("Galaxy", "699.00", phones);
        savedProduct("Novel", "9.99", books);

        List<Product> result = productRepository.findByCategoryId(phones.getId());

        assertThat(result)
                .extracting(Product::getName)
                .containsExactlyInAnyOrder("Pixel", "Galaxy");
    }

    @Test
    void findByNameContainingIgnoreCase_matchesRegardlessOfCase() {
        Category phones = savedCategory("Phones");
        savedProduct("Pixel 9 Pro", "999.00", phones);
        savedProduct("Galaxy S", "699.00", phones);

        List<Product> result = productRepository.findByNameContainingIgnoreCase("pixel");

        assertThat(result)
                .extracting(Product::getName)
                .containsExactly("Pixel 9 Pro");
    }

    @Test
    void save_storesThePriceExactlyAndSetsTheCreationTime() {
        Category phones = savedCategory("Phones");
        Product saved = savedProduct("Pixel", "19.99", phones);

        entityManager.flush();
        entityManager.clear();

        Product found = productRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getPrice()).isEqualByComparingTo("19.99");
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void decreaseStock_reducesOnlyTheGivenProduct() {
        Category phones = savedCategory("Phones");
        Product pixel = savedProduct("Pixel", "799.00", phones);
        Product galaxy = savedProduct("Galaxy", "699.00", phones);

        int updatedRows = productRepository.decreaseStock(pixel.getId(), 3);

        assertThat(updatedRows).isEqualTo(1);
        assertThat(stockInDatabase(pixel)).isEqualTo(7);
        assertThat(stockInDatabase(galaxy)).isEqualTo(10);
    }

    @Test
    void decreaseStock_canSellTheLastUnit() {
        Product pixel = savedProduct("Pixel", "799.00", savedCategory("Phones"));

        int updatedRows = productRepository.decreaseStock(pixel.getId(), 10);

        assertThat(updatedRows).isEqualTo(1);
        assertThat(stockInDatabase(pixel)).isZero();
    }

    @Test
    void decreaseStock_changesNothingWhenStockIsTooLow() {
        Product pixel = savedProduct("Pixel", "799.00", savedCategory("Phones"));

        int updatedRows = productRepository.decreaseStock(pixel.getId(), 11);

        assertThat(updatedRows).isZero();
        assertThat(stockInDatabase(pixel)).isEqualTo(10);
    }

    // The update skips Hibernate's session, so clear it before reading the real value.
    private Integer stockInDatabase(Product product) {
        entityManager.clear();
        return productRepository.findById(product.getId()).orElseThrow().getStockQuantity();
    }
}