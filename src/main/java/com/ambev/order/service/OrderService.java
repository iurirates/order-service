package com.ambev.order.service;

import com.ambev.order.domain.OrderStatus;
import com.ambev.order.domain.calculator.OrderCalculator;
import com.ambev.order.web.domain.request.CreateOrderRequest;
import com.ambev.order.web.domain.response.OrderResponse;
import com.ambev.order.exception.DuplicateOrderException;
import com.ambev.order.exception.OrderNotFoundException;
import com.ambev.order.mapper.OrderMapper;
import com.ambev.order.repository.OrderRepository;
import com.ambev.order.usecase.CreateOrderUseCase;
import com.ambev.order.usecase.QueryOrderUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService implements CreateOrderUseCase, QueryOrderUseCase {

    private final OrderRepository orderRepository;
    private final OrderCalculator orderCalculator;
    private final OrderMapper orderMapper;

    @Override
    @Transactional
    public OrderResponse execute(CreateOrderRequest request) {
        if (orderRepository.existsByExternalOrderId(request.externalOrderId())) {
            throw new DuplicateOrderException(request.externalOrderId());
        }

        var order = orderMapper.toEntity(request);
        request.items().stream()
                .map(orderMapper::toItemEntity)
                .forEach(order::addItem);
        orderCalculator.calculate(order);

        var saved = orderRepository.save(order);
        log.info("Order created: id={} externalId={} total={}", saved.getId(), saved.getExternalOrderId(), saved.getTotalValue());
        return orderMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse findById(UUID id) {
        return orderRepository.findById(id)
            .map(orderMapper::toResponse)
            .orElseThrow(() -> new OrderNotFoundException(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> findAll(OrderStatus status, Pageable pageable) {
        var page = (status != null)
            ? orderRepository.findByStatus(status, pageable)
            : orderRepository.findAll(pageable);
        return page.map(orderMapper::toResponse);
    }
}
