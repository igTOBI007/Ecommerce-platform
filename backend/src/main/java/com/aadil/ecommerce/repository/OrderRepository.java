package com.aadil.ecommerce.repository;

import com.aadil.ecommerce.entity.Order;
import com.aadil.ecommerce.entity.OrderStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByUserIdOrderByCreatedAtDesc(Long userId);

    Page<Order> findByUserEmail(String email, Pageable pageable);

    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    Optional<Order> findByIdAndUserEmail(Long id, String email);

    // Changes the status only if it is still the expected one, so two requests cannot both succeed.
    // Returns 1 when the status was changed and 0 when another request changed it first.
    @Modifying
    @Query("update Order o set o.status = :next where o.id = :id and o.status = :current")
    int changeStatus(@Param("id") Long id,
                     @Param("current") OrderStatus current,
                     @Param("next") OrderStatus next);
}