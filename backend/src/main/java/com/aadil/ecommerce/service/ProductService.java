package com.aadil.ecommerce.service;

import com.aadil.ecommerce.dto.ProductRequest;
import com.aadil.ecommerce.dto.ProductResponse;
import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Product;
import com.aadil.ecommerce.exception.BadRequestException;
import com.aadil.ecommerce.exception.ConflictException;
import com.aadil.ecommerce.exception.ResourceNotFoundException;
import com.aadil.ecommerce.mapper.ProductMapper;
import com.aadil.ecommerce.repository.CategoryRepository;
import com.aadil.ecommerce.repository.ProductRepository;
import com.aadil.ecommerce.specification.ProductSpecifications;
import java.math.BigDecimal;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductService {

    private static final Set<String> SORTABLE_FIELDS =
            Set.of("name", "price", "createdAt", "stockQuantity");

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductMapper productMapper;

    @Transactional(readOnly = true)
    public Page<ProductResponse> search(
            String search, Long categoryId, BigDecimal minPrice, BigDecimal maxPrice,
            Pageable pageable) {

        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BadRequestException("minPrice cannot be greater than maxPrice");
        }
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new BadRequestException("Cannot sort by '" + order.getProperty()
                        + "'. Allowed fields: name, price, createdAt, stockQuantity");
            }
        }

        Specification<Product> specification =
                ProductSpecifications.withFilters(search, categoryId, minPrice, maxPrice);

        return productRepository.findAll(specification, pageable)
                .map(productMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return productMapper.toResponse(getProduct(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Category category = getCategory(request.categoryId());

        Product saved = productRepository.save(productMapper.toEntity(request, category));
        return productMapper.toResponse(saved);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = getProduct(id);
        Category category = getCategory(request.categoryId());

        productMapper.updateEntity(product, request, category);
        Product saved = productRepository.save(product);
        return productMapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        Product product = getProduct(id);

        try {
            productRepository.delete(product);
            productRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException(
                    "Product " + id + " is used by carts or orders and cannot be deleted");
        }
    }

    private Product getProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product " + id + " was not found"));
    }

    private Category getCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category " + id + " was not found"));
    }
}