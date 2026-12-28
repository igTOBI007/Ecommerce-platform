package com.aadil.ecommerce.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.aadil.ecommerce.dto.CartItemResponse;
import com.aadil.ecommerce.dto.CartResponse;
import com.aadil.ecommerce.entity.Cart;
import com.aadil.ecommerce.entity.CartItem;
import com.aadil.ecommerce.entity.Product;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CartMapperTest {

    private final CartMapper mapper = new CartMapper();

    private Product product(Long id, String name, String price, int stock) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStockQuantity(stock);
        return product;
    }

    private CartItem item(Product product, int quantity) {
        CartItem item = new CartItem();
        item.setProduct(product);
        item.setQuantity(quantity);
        return item;
    }

    @Test
    void toResponse_returnsAnEmptyCartWithZeroTotals() {
        CartResponse response = mapper.toResponse(new Cart());

        assertThat(response.items()).isEmpty();
        assertThat(response.totalQuantity()).isZero();
        assertThat(response.totalAmount()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void toResponse_calculatesLineTotalsAndTheCartTotal() {
        Cart cart = new Cart();
        cart.addItem(item(product(1L, "Pixel", "799.50", 10), 2));
        cart.addItem(item(product(2L, "Case", "19.99", 50), 3));

        CartResponse response = mapper.toResponse(cart);

        assertThat(response.items()).hasSize(2);
        assertThat(response.items().get(0).lineTotal()).isEqualByComparingTo("1599.00");
        assertThat(response.items().get(1).lineTotal()).isEqualByComparingTo("59.97");
        assertThat(response.totalAmount()).isEqualByComparingTo("1658.97");
        assertThat(response.totalQuantity()).isEqualTo(5);
    }

    @Test
    void toResponse_copiesTheProductDetailsAndTheAvailableStock() {
        Cart cart = new Cart();
        cart.addItem(item(product(7L, "Pixel", "799.50", 4), 1));

        CartItemResponse line = mapper.toResponse(cart).items().get(0);

        assertThat(line.productId()).isEqualTo(7L);
        assertThat(line.productName()).isEqualTo("Pixel");
        assertThat(line.unitPrice()).isEqualByComparingTo("799.50");
        assertThat(line.quantity()).isEqualTo(1);
        assertThat(line.availableStock()).isEqualTo(4);
    }
}