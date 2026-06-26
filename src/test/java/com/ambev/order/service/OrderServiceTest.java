package com.ambev.order.service;

import com.ambev.order.domain.OrderStatus;
import com.ambev.order.web.domain.request.CreateOrderRequest;
import com.ambev.order.web.domain.request.OrderItemRequest;
import com.ambev.order.exception.DuplicateOrderException;
import com.ambev.order.exception.OrderNotFoundException;
import com.ambev.order.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class OrderServiceTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @BeforeEach
    void cleanDb() {
        orderRepository.deleteAll();
    }

    @Test
    void shouldCreateOrderAndCalculateTotalValue() {
        var response = orderService.execute(buildRequest("EXT-001"));

        assertThat(response.externalOrderId()).isEqualTo("EXT-001");
        assertThat(response.status()).isEqualTo(OrderStatus.CALCULATED);
        assertThat(response.totalValue()).isEqualByComparingTo(new BigDecimal("35.00"));
        assertThat(response.items()).hasSize(2);
    }

    @Test
    void shouldRejectDuplicateOrder() {
        orderService.execute(buildRequest("EXT-DUP-001"));

        assertThatThrownBy(() -> orderService.execute(buildRequest("EXT-DUP-001")))
            .isInstanceOf(DuplicateOrderException.class);
    }

    @Test
    void shouldReturnOrderById() {
        var created = orderService.execute(buildRequest("EXT-GET-001"));

        var found = orderService.findById(created.id());

        assertThat(found.id()).isEqualTo(created.id());
        assertThat(found.externalOrderId()).isEqualTo("EXT-GET-001");
    }

    @Test
    void shouldThrowNotFoundForUnknownId() {
        assertThatThrownBy(() -> orderService.findById(UUID.randomUUID()))
            .isInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void shouldCalculateSubtotalPerItem() {
        var response = orderService.execute(buildRequest("EXT-ITEM-001"));

        assertThat(response.items().get(0).subtotal()).isEqualByComparingTo("20.00");
        assertThat(response.items().get(1).subtotal()).isEqualByComparingTo("15.00");
    }

    private CreateOrderRequest buildRequest(String externalId) {
        return new CreateOrderRequest(externalId, List.of(
            new OrderItemRequest("PROD-001", "Brahma 350ml", 2, new BigDecimal("10.00")),
            new OrderItemRequest("PROD-002", "Skol 600ml",   3, new BigDecimal("5.00"))
        ));
    }
}
