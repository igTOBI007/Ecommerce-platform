package com.aadil.ecommerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aadil.ecommerce.dto.ProductRequest;
import com.aadil.ecommerce.dto.ProductResponse;
import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.exception.ConflictException;
import com.aadil.ecommerce.exception.ResourceNotFoundException;
import com.aadil.ecommerce.mapper.ProductMapper;
import com.aadil.ecommerce.repository.CategoryRepository;
import com.aadil.ecommerce.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Spy
    private ProductMapper productMapper = new ProductMapper();

    @InjectMocks
    private ProductService productService;

    private Category category(Long id, String name) {
        Category category = new Category();
        category.setId(id);
        category.setName(name);
        return category;
    }

    private Product product(Long id, String name, Category category) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(new BigDecimal("10.00"));
        product.setStockQuantity(5);
        product.setCategory(category);
        return product;
    }

    private ProductRequest request(Long categoryId) {
        return new ProductRequest("Pixel", "A phone", new BigDecimal("799.5"), 10, null, categoryId);
    }

    @Test
    void findById_returnsTheProduct() {
        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product(1L, "Pixel", category(3L, "Phones"))));

        ProductResponse response = productService.findById(1L);

        assertThat(response.name()).isEqualTo("Pixel");
        assertThat(response.categoryName()).isEqualTo("Phones");
    }

    @Test
    void findById_throwsNotFound_whenTheProductDoesNotExist() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void create_savesTheProductWithItsCategory() {
        when(categoryRepository.findById(3L)).thenReturn(Optional.of(category(3L, "Phones")));
        when(productRepository.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));

        ProductResponse response = productService.create(request(3L));

        assertThat(response.name()).isEqualTo("Pixel");
        assertThat(response.price()).isEqualTo(new BigDecimal("799.50"));
        assertThat(response.categoryName()).isEqualTo("Phones");
    }

    @Test
    void create_throwsNotFoundAndSavesNothing_whenTheCategoryDoesNotExist() {
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.create(request(99L)))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void update_changesTheFieldsAndTheCategory() {
        Product existing = product(1L, "Old", category(1L, "Old category"));
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(categoryRepository.findById(3L)).thenReturn(Optional.of(category(3L, "Phones")));
        when(productRepository.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));

        ProductResponse response = productService.update(1L, request(3L));

        assertThat(response.name()).isEqualTo("Pixel");
        assertThat(existing.getCategory().getName()).isEqualTo("Phones");
    }

    @Test
    void update_throwsNotFound_whenTheProductDoesNotExist() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.update(99L, request(3L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void update_throwsNotFound_whenTheCategoryDoesNotExist() {
        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product(1L, "Old", category(1L, "Old category"))));
        when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.update(1L, request(99L)))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void delete_removesTheProduct() {
        Product existing = product(1L, "Pixel", category(3L, "Phones"));
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));

        productService.delete(1L);

        verify(productRepository).delete(existing);
        verify(productRepository).flush();
    }

    @Test
    void delete_throwsConflict_whenCartsOrOrdersStillUseTheProduct() {
        Product existing = product(1L, "Pixel", category(3L, "Phones"));
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
        doThrow(new DataIntegrityViolationException("foreign key violation"))
                .when(productRepository).flush();

        assertThatThrownBy(() -> productService.delete(1L))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void delete_throwsNotFound_whenTheProductDoesNotExist() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}