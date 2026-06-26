package com.ambev.order.web;

import com.ambev.order.domain.OrderStatus;
import com.ambev.order.web.domain.request.CreateOrderRequest;
import com.ambev.order.web.domain.response.OrderResponse;
import com.ambev.order.usecase.CreateOrderUseCase;
import com.ambev.order.usecase.QueryOrderUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class OrderController implements OrderApi {

    private final CreateOrderUseCase createOrderUseCase;
    private final QueryOrderUseCase queryOrderUseCase;

    @Override
    public ResponseEntity<OrderResponse> create(CreateOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(createOrderUseCase.execute(request));
    }

    @Override
    public ResponseEntity<Page<OrderResponse>> list(OrderStatus status, Pageable pageable) {
        return ResponseEntity.ok(queryOrderUseCase.findAll(status, pageable));
    }

    @Override
    public ResponseEntity<OrderResponse> getById(UUID id) {
        return ResponseEntity.ok(queryOrderUseCase.findById(id));
    }
}
