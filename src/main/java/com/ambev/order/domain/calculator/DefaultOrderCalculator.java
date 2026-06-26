package com.ambev.order.domain.calculator;

import com.ambev.order.domain.Order;
import com.ambev.order.domain.OrderItem;
import com.ambev.order.domain.OrderStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class DefaultOrderCalculator implements OrderCalculator {

    @Override
    public void calculate(Order order) {
        var total = order.getItems().stream()
            .peek(this::calculateItemSubtotal)
            .map(OrderItem::getSubtotal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        order.setTotalValue(total);
        order.setStatus(OrderStatus.CALCULATED);
    }

    private void calculateItemSubtotal(OrderItem item) {
        item.setSubtotal(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
    }
}
