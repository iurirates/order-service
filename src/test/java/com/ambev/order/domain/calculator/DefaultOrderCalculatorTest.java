package com.ambev.order.domain.calculator;

import com.ambev.order.domain.Order;
import com.ambev.order.domain.OrderItem;
import com.ambev.order.domain.OrderStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultOrderCalculatorTest {

    private final OrderCalculator calculator = new DefaultOrderCalculator();

    @Test
    void shouldCalculateTotalAssumeOfItemSubtotals() {
        var order = Order.builder().externalOrderId("UNIT-001").build();
        order.addItem(item("P1", 2, new BigDecimal("10.00")));
        order.addItem(item("P2", 3, new BigDecimal("5.00")));

        calculator.calculate(order);

        assertThat(order.getTotalValue()).isEqualByComparingTo("35.00");
    }

    @Test
    void shouldSetStatusToCalculated() {
        var order = Order.builder().externalOrderId("UNIT-002").build();
        order.addItem(item("P1", 1, new BigDecimal("9.99")));

        calculator.calculate(order);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CALCULATED);
    }

    @Test
    void shouldHandleSingleItem() {
        var order = Order.builder().externalOrderId("UNIT-003").build();
        order.addItem(item("P1", 10, new BigDecimal("3.50")));  // 35.00

        calculator.calculate(order);

        assertThat(order.getTotalValue()).isEqualByComparingTo("35.00");
    }

    @Test
    void shouldCalculateSubtotalPerItem() {
        var order = Order.builder().externalOrderId("UNIT-004").build();
        var item = item("P1", 4, new BigDecimal("7.25"));
        order.addItem(item);

        calculator.calculate(order);

        assertThat(item.getSubtotal()).isEqualByComparingTo("29.00");
    }

    @Test
    void shouldHandleHighPrecisionPrices() {
        var order = Order.builder().externalOrderId("UNIT-005").build();
        order.addItem(item("P1", 3, new BigDecimal("1.333")));

        calculator.calculate(order);

        assertThat(order.getTotalValue()).isEqualByComparingTo("3.999");
    }

    private OrderItem item(String productId, int qty, BigDecimal price) {
        return OrderItem.builder()
            .productId(productId)
            .productName("Test Product")
            .quantity(qty)
            .unitPrice(price)
            .subtotal(BigDecimal.ZERO)
            .build();
    }
}
