package com.aadil.ecommerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.aadil.ecommerce.dto.ProductResponse;
import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.exception.BadRequestException;
import com.aadil.ecommerce.mapper.ProductMapper;
import com.aadil.ecommerce.repository.CategoryRepository;
import com.aadil.ecommerce.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class ProductServiceSearchTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Spy
    private ProductMapper productMapper = new ProductMapper();

    @InjectMocks
    private ProductService productService;

    private Product product(Long id, String name) {
        Category category = new Category();
        category.setId(3L);
        category.setName("Phones");

        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(new BigDecimal("10.00"));
        product.setStockQuantity(5);
        product.setCategory(category);
        return product;
    }

    private void repositoryReturns(Page<Product> page) {
        when(productRepository.findAll(ArgumentMatchers.<Specification<Product>>any(), any(Pageable.class)))
                .thenReturn(page);
    }

    @Test
    void search_returnsAPageOfMappedProducts() {
        Pageable pageable = PageRequest.of(0, 20);
        repositoryReturns(new PageImpl<>(List.of(product(1L, "Pixel")), pageable, 1));

        Page<ProductResponse> result = productService.search("pix", null, null, null, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(ProductResponse::name).containsExactly("Pixel");
    }

    @Test
    void search_acceptsAKnownSortField() {
        Pageable pageable = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "price"));
        repositoryReturns(new PageImpl<Product>(List.of(), pageable, 0));

        Page<ProductResponse> result = productService.search(null, null, null, null, pageable);

        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void search_rejectsAnUnknownSortField() {
        Pageable pageable = PageRequest.of(0, 20, Sort.by("password"));

        assertThatThrownBy(() -> productService.search(null, null, null, null, pageable))
                .isInstanceOf(BadRequestException.class);

        verify(productRepository, never())
                .findAll(ArgumentMatchers.<Specification<Product>>any(), any(Pageable.class));
    }

    @Test
    void search_rejectsAMinimumPriceAboveTheMaximum() {
        Pageable pageable = PageRequest.of(0, 20);

        assertThatThrownBy(() -> productService.search(
                null, null, new BigDecimal("900"), new BigDecimal("100"), pageable))
                .isInstanceOf(BadRequestException.class);

        verify(productRepository, never())
                .findAll(ArgumentMatchers.<Specification<Product>>any(), any(Pageable.class));
    }
}