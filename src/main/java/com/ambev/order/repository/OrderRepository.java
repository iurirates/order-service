package com.ambev.order.repository;

import com.ambev.order.domain.Order;
import com.ambev.order.domain.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderRepository extends JpaRepository<Order, UUID> {

    boolean existsByExternalOrderId(String externalOrderId);

    Optional<Order> findByExternalOrderId(String externalOrderId);

    Page<Order> findByStatus(OrderStatus status, Pageable pageable);
}
