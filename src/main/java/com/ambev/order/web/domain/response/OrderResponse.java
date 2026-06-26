package com.ambev.order.web.domain.response;

import com.ambev.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
    UUID id,
    String externalOrderId,
    OrderStatus status,
    BigDecimal totalValue,
    List<OrderItemResponse> items,
    Instant createdAt,
    Instant updatedAt
) {}
