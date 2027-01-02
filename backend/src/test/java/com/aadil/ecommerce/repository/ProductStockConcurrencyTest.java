package com.aadil.ecommerce.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.aadil.ecommerce.entity.Category;
import com.aadil.ecommerce.entity.Product;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class ProductStockConcurrencyTest {

    private static final int STOCK = 5;
    private static final int BUYERS = 20;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private Category category;
    private Product product;

    @BeforeEach
    void saveProduct() {
        category = new Category();
        category.setName("Concurrency test");
        category = categoryRepository.save(category);

        product = new Product();
        product.setName("Last units");
        product.setPrice(new BigDecimal("100.00"));
        product.setStockQuantity(STOCK);
        product.setCategory(category);
        product = productRepository.save(product);
    }

    @AfterEach
    void cleanUp() {
        productRepository.deleteById(product.getId());
        categoryRepository.deleteById(category.getId());
    }

    @Test
    void decreaseStock_neverSellsMoreThanTheStock() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> attempts = new ArrayList<>();

        try (ExecutorService buyers = Executors.newFixedThreadPool(BUYERS)) {
            for (int i = 0; i < BUYERS; i++) {
                attempts.add(buyers.submit(() -> {
                    start.await();
                    return buyOneUnit();
                }));
            }
            start.countDown();
        }

        int unitsSold = 0;
        for (Future<Integer> attempt : attempts) {
            unitsSold += attempt.get();
        }

        int stockLeft = productRepository.findById(product.getId()).orElseThrow().getStockQuantity();
        assertThat(unitsSold).isEqualTo(STOCK);
        assertThat(stockLeft).isZero();
    }

    private int buyOneUnit() {
        return transactionTemplate.execute(status -> productRepository.decreaseStock(product.getId(), 1));
    }
}