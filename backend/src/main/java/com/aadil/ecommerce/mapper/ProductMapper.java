package com.aadil.ecommerce.mapper;

import com.aadil.ecommerce.dto.ProductRequest;
import com.aadil.ecommerce.dto.ProductResponse;
import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Product;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    public ProductResponse toResponse(Product product) {
        Category category = product.getCategory();

        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getStockQuantity(),
                product.getImageUrl(),
                category.getId(),
                category.getName(),
                product.getCreatedAt());
    }

    public Product toEntity(ProductRequest request, Category category) {
        Product product = new Product();
        updateEntity(product, request, category);
        return product;
    }

    public void updateEntity(Product product, ProductRequest request, Category category) {
        product.setName(request.name().trim());
        product.setDescription(normalize(request.description()));
        product.setPrice(request.price().setScale(2, RoundingMode.HALF_UP));
        product.setStockQuantity(request.stockQuantity());
        product.setImageUrl(normalize(request.imageUrl()));
        product.setCategory(category);
    }

    private String normalize(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }
}