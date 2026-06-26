package com.ambev.order.usecase;

import com.ambev.order.web.domain.request.CreateOrderRequest;
import com.ambev.order.web.domain.response.OrderResponse;

public interface CreateOrderUseCase {
    OrderResponse execute(CreateOrderRequest request);
}
