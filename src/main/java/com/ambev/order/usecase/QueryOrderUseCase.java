package com.ambev.order.usecase;

import com.ambev.order.domain.OrderStatus;
import com.ambev.order.web.domain.response.OrderResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface QueryOrderUseCase {
    OrderResponse findById(UUID id);
    Page<OrderResponse> findAll(OrderStatus status, Pageable pageable);
}
